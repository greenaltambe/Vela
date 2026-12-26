package com.greenaltambe.vela.player

import com.greenaltambe.vela.core.network.FixedNetworkMonitor
import com.greenaltambe.vela.core.network.NetworkMonitor
import com.greenaltambe.vela.core.network.NetworkType
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.LOCAL_ACCOUNT
import com.greenaltambe.vela.data.ResumeRule
import com.greenaltambe.vela.data.WatchHistoryRepository
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.StreamSet
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.SleepTimerMode
import com.greenaltambe.vela.library.SleepTimerState
import com.greenaltambe.vela.privacy.INCOGNITO_TITLE
import com.greenaltambe.vela.privacy.IncognitoSwitch
import com.greenaltambe.vela.privacy.Privacy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The viewer's own choices for the video being played; null means "not chosen, follow the settings". */
/** What the OS media controls show for the current video (MPRIS on Linux). */
data class MediaInfo(
    val videoId: String, val title: String, val channelName: String, val artworkUrl: String?,
    /** Empty until known: some listings (Shorts rows) name no channel, and it is looked up. */
    val channelId: String = "", val channelAvatarUrl: String? = null,
)

data class PlaybackOverrides(val speed: Float? = null, val maxHeight: Int? = null)

sealed interface SessionState {
    data object Idle : SessionState

    /** Fetching streams; [refresh] when this is a re-resolve of a video that was already playing. */
    data class Resolving(val videoId: String, val refresh: Boolean) : SessionState

    /**
     * Playing or ready to. [heights] are the resolutions on offer (best first) and [maxHeight] the cap picked from
     * the quality menu (null = automatic: the per-network setting applies), for a quality menu.
     */
    data class Ready(
        val videoId: String,
        val plan: PlaybackPlan,
        val heights: List<Int>,
        val maxHeight: Int?,
        val client: String?,
    ) : SessionState

    data class Failed(
        val videoId: String,
        val message: String,
        val extractorError: ExtractorError? = null,
        val playbackError: PlaybackError? = null,
    ) : SessionState
}

/** The video the session is on, or null when it is idle. */
internal fun SessionState.videoIdOrNull(): String? = when (this) {
    SessionState.Idle -> null
    is SessionState.Resolving -> videoId
    is SessionState.Ready -> videoId
    is SessionState.Failed -> videoId
}

/**
 * Plays one video at a time: resolves its streams through [extractor] (the fallback chain), chooses a plan with
 * [StreamSelector], hands it to [controller], and keeps it playing.
 *
 * - **Expiry.** Stream URLs die. On [PlaybackErrorKind.StreamExpiredOrForbidden], or on any player error once
 *   [StreamSet.expiresAt] has passed, the streams are resolved again and playback resumes at the same position. That
 *   happens at most [maxReResolves] times in a row; the count resets once playback has moved on by a few seconds.
 *   Then the error is surfaced as [SessionState.Failed]. [play] and [selectQuality] also refresh first if the URLs
 *   have already expired.
 * - **History.** One [WatchHistoryRepository] row per session, created once the video has really played and then kept
 *   current: on pause, end, error, [stop], and every [historyInterval] while playing. A video loaded paused and never
 *   played writes nothing. A video that was left part way through resumes there ([ResumeRule]).
 * - **Speed.** Resolved per video and channel from settings, unless the user has picked one this session.
 *
 * Not thread-safe: call from the thread [scope] runs on (the main thread in the apps).
 */
class PlaybackSession(
    private val extractor: Extractor,
    private val controller: PlayerController,
    private val settings: SettingsResolver,
    private val history: WatchHistoryRepository,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
    private val accountId: () -> String = { LOCAL_ACCOUNT },
    private val network: NetworkMonitor = FixedNetworkMonitor(),
    private val constraints: () -> PlaybackConstraints = { PlaybackConstraints() },
    private val maxReResolves: Int = 2,
    /** Connection drops (Wi-Fi <-> mobile, brief offline) are re-resolved this many times in a row, with a growing pause. */
    private val maxNetworkRecoveries: Int = 3,
    private val networkBackoff: Duration = 2.seconds,
    /** Buffering this long after playback had started counts as a slow stream: re-resolved once per video, preferring another source (setting, default on). */
    private val stallAfter: Duration = 12.seconds,
    private val historyInterval: Duration = 15.seconds,
    /** URLs this close to expiring count as expired, so a refresh happens before the player is rejected. */
    expiryMargin: Duration = 30.seconds,
    /** Features that watch playback (SponsorBlock). */
    private val addons: List<PlaybackAddon> = emptyList(),
    /** Incognito: a viewing that is private at any moment writes no history, resumes nowhere and names no video to the system's media controls. */
    private val privacy: Privacy = Privacy(),
) : AddonHost {
    private val sessionScope = scope
    private val leases = StreamLeases(extractor, clock, expiryMargin)

    init { addons.forEach { runCatching { it.attach(this) } } }

    /** Latched: set when the current viewing was incognito at any moment, and only cleared by the next start. */
    private var viewingPrivate = false

    /** Follows the app-wide switch; a session that is always private (a desktop incognito tab) has nothing to follow. */
    private val unlisten: () -> Unit = privacy.switch?.takeIf { !privacy.always }?.listen(object : IncognitoSwitch.Listener {
        override fun beforeOn() = goPrivate()
        // Leaving never records afterwards what was watched meanwhile: the incognito video stops.
        override fun beforeOff() { if (videoId != null && viewingPrivate) stop() }
    }) ?: {}

    private fun goPrivate() {
        if (videoId == null) return
        persist() // still in the open: the last write of this viewing
        forAddons { it.onPrivate() }
        viewingPrivate = true
    }

    /** What the system's media controls are told: the title, channel and picture, and in incognito only a placeholder title. */
    private fun metadata() = if (viewingPrivate || privacy.isPrivate) PlaybackMetadata(title = INCOGNITO_TITLE)
        else PlaybackMetadata(title.ifEmpty { null }, channelNameShown.ifEmpty { null }, artworkUrl?.ifBlank { null })

    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    val state: StateFlow<SessionState> = _state

    /**
     * The connection type, for display. A change mid-playback is deliberately NOT acted on: quality is chosen when a
     * plan is made (start, refresh, quality menu), never switched under the viewer.
     */
    val networkType: StateFlow<NetworkType> get() = network.type

    private val _boost = MutableStateFlow(settings.resolve(com.greenaltambe.vela.core.settings.Settings.volumeBoost))

    /** The viewer's volume boost; applied to every video, kept in settings. */
    val boost: StateFlow<com.greenaltambe.vela.core.settings.VolumeBoost> = _boost

    /** Whether this device can boost at all (the player's controls hide the row when it cannot). */
    val canBoost: Boolean get() = controller.canBoost

    fun setBoost(b: com.greenaltambe.vela.core.settings.VolumeBoost) {
        _boost.value = b
        settings.set(com.greenaltambe.vela.core.settings.Settings.volumeBoost, b)
        controller.setBoost(b.db)
    }

    // After the boost is declared (properties start in order): hand the saved boost to the player.
    init { controller.setBoost(_boost.value.db) }

    private val _volume = MutableStateFlow(1f)

    /** Output volume 0..1 as the user set it, whether or not it is currently [muted]. */
    val volume: StateFlow<Float> = _volume
    private val _heldSpeed = MutableStateFlow<Float?>(null)
    /** The speed being held right now (screen hold or space bar), or null: the player shows "2× speed" while it is set. */
    val heldSpeed: StateFlow<Float?> = _heldSpeed
    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted

    private var addonMuted = false

    private fun applyVolume() = controller.setVolume(if (_muted.value || addonMuted) 0f else _volume.value)

    fun setVolume(volume: Float) {
        _volume.value = volume.coerceIn(0f, 1f)
        _muted.value = false
        applyVolume()
    }

    fun toggleMute() {
        _muted.value = !_muted.value
        applyVolume()
    }

    override val scope: CoroutineScope get() = this.sessionScope

    override fun setAddonMuted(muted: Boolean) {
        if (addonMuted == muted) return
        addonMuted = muted
        applyVolume()
    }

    private fun forAddons(block: (PlaybackAddon) -> Unit) = addons.forEach { runCatching { block(it) } }

    private val _sleepTimer = MutableStateFlow<SleepTimerState?>(null)

    /** The running sleep timer, or null. At the deadline (or the end of the video) playback is paused and this clears. */
    val sleepTimer: StateFlow<SleepTimerState?> = _sleepTimer
    private var sleepJob: Job? = null

    // ---- per-video state, reset by start() ----
    private var videoId: String? = null
    private var title = ""
    private var isShort = false
    private var channelNameShown = ""
    private var artworkUrl: String? = null
    private var channelAvatarUrl: String? = null
    private val _media = MutableStateFlow<MediaInfo?>(null)
    /** Title, channel and artwork of what is loaded, for the OS media controls; null when nothing is. */
    val media: StateFlow<MediaInfo?> = _media
    private fun publishMedia() { _media.value = videoId?.let { MediaInfo(it, title, channelNameShown, artworkUrl, channelId, channelAvatarUrl) } }
    private var channelId = ""
    private var streams: StreamSet? = null
    private val _captions = MutableStateFlow<List<com.greenaltambe.vela.extractor.CaptionTrack>>(emptyList())
    /** The subtitle tracks the current video offers (empty when it has none, or while it is resolving). */
    val captions: StateFlow<List<com.greenaltambe.vela.extractor.CaptionTrack>> = _captions
    private val _audioTracks = MutableStateFlow<List<AudioTrackChoice>>(emptyList())
    /** The audio tracks the video offers when it has more than one (languages / dubs); empty otherwise. */
    val audioTracks: StateFlow<List<AudioTrackChoice>> = _audioTracks
    private var audioKeyOverride: String? = null
    private val _audioKey = MutableStateFlow<String?>(null)
    /** The key of the audio track in use among [audioTracks], or null for the video's own (original) one. */
    val audioTrack: StateFlow<String?> = _audioKey
    /** Switches the soundtrack: the same picture re-planned with that language's audio, resuming where it was. [key] null: the original. */
    fun selectAudioTrack(key: String?) {
        if (localPlan != null) return
        val id = videoId ?: return
        audioKeyOverride = key; _audioKey.value = key
        val wasPlaying = controller.state.value.status != PlaybackStatus.PAUSED
        val position = controller.state.value.positionMs
        cancelWork()
        work = sessionScope.launch { if (needsRefresh() || streams == null) refresh(id, position, wasPlaying) else { persist(); loadPlan(position, wasPlaying) } }
    }
    private val _caption = MutableStateFlow<com.greenaltambe.vela.extractor.CaptionTrack?>(null)
    /** The subtitle track on, or null. Kept across quality changes and re-resolves of the same video. */
    val activeCaption: StateFlow<com.greenaltambe.vela.extractor.CaptionTrack?> = _caption
    /** Turns a subtitle track on (null: off). The player screen fetches and draws it; the choice survives quality changes of the same video. */
    fun selectCaption(track: com.greenaltambe.vela.extractor.CaptionTrack?) { _caption.value = track; if (track != null) preferredCaptionLanguage = track.languageCode }
    /** The language of the subtitle track the viewer last picked; a plain "captions on" picks it again (on any video that has it). */
    private var preferredCaptionLanguage: String? = null
    /**
     * The track a plain "captions on" turns on. Language order: the one last picked, the viewer's preferred language from settings
     * (the same one the audio uses), then English; within a language a hand-made track beats an auto-generated one. With none of those
     * on the video: the first hand-made track, else the first. Null when the video has no captions.
     */
    fun defaultCaption(): com.greenaltambe.vela.extractor.CaptionTrack? {
        val all = _captions.value
        val setLanguage = PlaybackPrefs.from(settings, channelId.ifEmpty { null }, videoId.orEmpty()).audioLanguage
        for (lang in listOfNotNull(preferredCaptionLanguage, setLanguage, "en")) {
            val base = lang.substringBefore('-').lowercase()
            val matching = all.filter { it.languageCode.substringBefore('-').lowercase() == base }
            (matching.firstOrNull { !it.autoGenerated } ?: matching.firstOrNull())?.let { return it }
        }
        return all.firstOrNull { !it.autoGenerated } ?: all.firstOrNull()
    }
    /** Captions on (in the remembered language) when off, off when on. */
    fun toggleCaptions() { if (_caption.value != null) _caption.value = null else defaultCaption()?.let(::selectCaption) }
    private var localPlan: PlaybackPlan.Local? = null
    private var maxHeightOverride: Int? = null
    private var speedOverride: Float? = null
    private val _overrides = MutableStateFlow(PlaybackOverrides())
    /** The viewer's own picks for the current video (speed from the speed menu, a quality cap from the quality menu), so they can be kept across a restart. */
    val overrides: StateFlow<PlaybackOverrides> = _overrides
    private var pendingRestore: Pair<String, PlaybackOverrides>? = null
    /** After a restart: the next start of [videoId] (from the restored mini player or its page) begins with these picks. */
    fun restoreOverrides(videoId: String, overrides: PlaybackOverrides) { pendingRestore = videoId to overrides }
    private fun publishOverrides() { _overrides.value = PlaybackOverrides(speedOverride, maxHeightOverride) }
    private var reResolves = 0
    private var networkRecoveries = 0
    /** The last position/duration the player reported while it was really playing, buffering or paused. */
    private var lastGood = PlayerState()
    private var slowFailovers = 0
    private var stallJob: Job? = null
    /** What was playing when a stall made the session look for another source: put back if the player goes on by itself before that is found. */
    private var beforeStall: SessionState.Ready? = null
    private val _recoveryNote = MutableStateFlow<String?>(null)
    /** Why playback was re-resolved last ("network error, retry 1/3 ..."), for Diagnostics; null when nothing happened. */
    val recoveryNote: StateFlow<String?> = _recoveryNote
    private var loadedAtMs = 0L
    private var settled = false // false from load() until the player reports it is ready; position is not trustworthy meanwhile

    // ---- history bookkeeping ----
    private var recordId: Long? = null
    private var watchedMs = 0L
    private var playingSince: kotlin.time.Instant? = null
    /** Whether this start has played at all: loading a video (as after a restart) is not watching it. */
    private var hasPlayed = false
    /** Position, duration and time watched as last written, so a write that would change none of them (closing a paused video) is skipped. */
    private var written: Triple<Long, Long, Long>? = null
    /** False from a start until its first load; a seek asked for meanwhile (a link's timestamp) is kept in [pendingSeekMs] for that load. */
    private var loadedOnce = false
    private var pendingSeekMs: Long? = null
    private var lastStatus = PlaybackStatus.IDLE

    private var work: Job? = null
    /** The [work] that brings the player back after an error, while it runs. */
    private var recovery: Job? = null
    /** The title and channel lookup running beside [work] for a start that does not wait for it. Its own job: a re-resolve must not cancel it. */
    private var lookUp: Job? = null
    private var observers: List<Job> = emptyList()

    /**
     * Starts [videoId], replacing whatever played before. [hint] (from the search result being opened) provides the
     * title and channel without another request; without it they are looked up.
     *
     * [restored] re-applies the picks saved before the process died (speed, quality cap); a normal start passes none. With [awaitInfo] playback
     * starts when both the streams and that lookup have answered; without it (Shorts) the streams alone are waited for, and the title and channel
     * are filled in when they arrive.
     */
    fun start(videoId: String, hint: VideoSummary? = null, restored: PlaybackOverrides? = null, autoPlay: Boolean = true, awaitInfo: Boolean = true) {
        finishCurrent()
        clearPreviousVideo()
        if (_sleepTimer.value?.mode == SleepTimerMode.EndOfVideo) setSleepTimer(null)
        viewingPrivate = privacy.isPrivate
        this.videoId = videoId
        isShort = hint?.isShort == true
        title = hint?.title.orEmpty()
        channelId = hint?.channelId.orEmpty()
        channelNameShown = hint?.channelName.orEmpty(); artworkUrl = hint?.thumbnailUrl; channelAvatarUrl = hint?.channelAvatarUrl
        streams = null; _captions.value = emptyList(); _caption.value = null; _audioTracks.value = emptyList(); audioKeyOverride = null; _audioKey.value = null
        localPlan = null
        maxHeightOverride = null
        speedOverride = null
        publishOverrides()
        val pick = restored ?: pendingRestore?.takeIf { it.first == videoId }?.second
        pendingRestore = null
        if (pick != null) { speedOverride = pick.speed; maxHeightOverride = pick.maxHeight; publishOverrides() }
        lastGood = PlayerState()
        reResolves = 0; networkRecoveries = 0; slowFailovers = 0
        resetViewing()
        publishMedia()
        forAddons { it.onVideo(videoId, channelId, offline = false) } // before the observers, so an add-on knows the video before any state of it arrives
        ensureObservers()
        // A hint with no title (a video opened from a link carries only its id) is no hint: the title and channel are looked up.
        val needsInfo = hint == null || hint.title.isBlank() || hint.channelId.isBlank()
        work = sessionScope.launch { resolveAndLoad(videoId, resume = true, needsInfo = needsInfo && awaitInfo, autoPlay = autoPlay) }
        if ((needsInfo || hint.channelName.isBlank()) && !awaitInfo) lookUp = sessionScope.launch { lookUpAlongside(videoId) }
    }

    /**
     * Plays a downloaded file. No stream is resolved and no network is touched: the file is the whole source, so there
     * is no URL expiry and no quality menu. The title and channel come from the stored download.
     */
    fun startLocal(
        videoId: String, plan: PlaybackPlan.Local, title: String, channelId: String, captions: List<com.greenaltambe.vela.extractor.CaptionTrack> = emptyList(),
        channelName: String = "", artworkUrl: String? = null,
    ) {
        finishCurrent()
        clearPreviousVideo()
        viewingPrivate = privacy.isPrivate
        this.videoId = videoId
        isShort = false
        this.title = title; channelNameShown = channelName; this.artworkUrl = artworkUrl; channelAvatarUrl = null
        this.channelId = channelId
        streams = null; _captions.value = captions; _caption.value = null; _audioTracks.value = emptyList(); audioKeyOverride = null; _audioKey.value = null
        localPlan = plan
        maxHeightOverride = null
        speedOverride = null
        publishOverrides()
        reResolves = 0; networkRecoveries = 0
        resetViewing()
        forAddons { it.onVideo(videoId, channelId, offline = true) }
        ensureObservers()
        work = sessionScope.launch {
            val startMs = firstLoadPosition(resumePosition(videoId))
            settled = false
            loadedAtMs = startMs
            controller.load(plan, startMs, true, metadata())
            controller.setSpeed(settings.resolve(Settings.defaultPlaybackSpeed, channelId.ifEmpty { null }, videoId))
            _state.value = SessionState.Ready(videoId, plan, emptyList(), null, OFFLINE_CLIENT)
        }
    }

    private fun resetViewing() {
        recordId = null
        watchedMs = 0
        playingSince = null
        settled = false
        hasPlayed = false
        written = null
        loadedOnce = false
        pendingSeekMs = null
    }

    /** Where a load starts: a seek asked for before the first load wins over [positionMs]. */
    private fun firstLoadPosition(positionMs: Long): Long {
        val at = pendingSeekMs ?: positionMs
        pendingSeekMs = null
        loadedOnce = true
        return at
    }

    /**
     * The player still holds the last video (its frame, position and duration) until something new is loaded, which is
     * only after the streams are resolved. Unload it now so a new page never shows the previous video's state.
     */
    private fun clearPreviousVideo() {
        if (controller.state.value.status != PlaybackStatus.IDLE) controller.stop()
        lastStatus = PlaybackStatus.IDLE
    }

    fun play() {
        if (needsRefresh()) {
            val id = videoId ?: return
            cancelWork()
            work = sessionScope.launch { refresh(id, controller.state.value.positionMs, playWhenReady = true) }
        } else {
            controller.play()
        }
    }

    fun pause() = controller.pause()

    /**
     * Pauses playback after [mode] (null cancels). The countdown runs on wall-clock time whether or not the video is
     * playing. [SleepTimerMode.EndOfVideo] applies to the current video only: starting another one cancels it.
     */
    fun setSleepTimer(mode: SleepTimerMode?) {
        sleepJob?.cancel()
        sleepJob = null
        when (mode) {
            null -> _sleepTimer.value = null
            SleepTimerMode.EndOfVideo -> _sleepTimer.value = SleepTimerState(mode)
            is SleepTimerMode.After -> {
                _sleepTimer.value = SleepTimerState(mode, deadline = clock.now() + mode.duration)
                sleepJob = sessionScope.launch {
                    delay(mode.duration)
                    controller.pause()
                    _sleepTimer.value = null
                }
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        reResolves = 0; networkRecoveries = 0
        if (videoId != null && !loadedOnce) pendingSeekMs = positionMs
        controller.seekTo(positionMs)
    }

    /** Applies [speed] now and for the rest of this session, over what settings say. */
    fun goLive() = controller.goLive()

    /** A temporary speed (holding the screen or space bar): not remembered, and null puts back the viewer's pick or the setting. */
    fun holdSpeed(speed: Float?) {
        val id = videoId ?: return
        _heldSpeed.value = speed
        controller.setSpeed(speed ?: speedOverride ?: settings.resolve(Settings.defaultPlaybackSpeed, channelId.ifEmpty { null }, id))
    }

    fun setSpeed(speed: Float) {
        speedOverride = speed
        publishOverrides()
        controller.setSpeed(speed)
    }

    /** Plans the current video again (e.g. after the output changed to or from a cast device) and resumes at [positionMs], default the current one. */
    fun replan(positionMs: Long? = null) {
        if (localPlan != null) return
        val id = videoId ?: return
        val wasPlaying = controller.state.value.status != PlaybackStatus.PAUSED
        val position = positionMs ?: controller.state.value.positionMs
        cancelWork()
        work = sessionScope.launch { if (needsRefresh() || streams == null) refresh(id, position, wasPlaying) else { persist(); loadPlan(position, wasPlaying) } }
    }

    /** Caps the resolution at [maxHeight] (null = automatic, per the network settings) and re-plans at the current position. */
    fun selectQuality(maxHeight: Int?) {
        if (localPlan != null) return // one file, one quality
        val id = videoId ?: return
        maxHeightOverride = maxHeight
        publishOverrides()
        val wasPlaying = controller.state.value.status != PlaybackStatus.PAUSED
        val position = controller.state.value.positionMs
        cancelWork()
        work = sessionScope.launch {
            if (needsRefresh() || streams == null) refresh(id, position, wasPlaying)
            else {
                persist()
                loadPlan(position, wasPlaying)
            }
        }
    }

    /** Ends the session: writes history, stops playback. The session can be [start]ed again. */
    fun stop() {
        forAddons { it.onStop() }
        setSleepTimer(null)
        finishCurrent()
        controller.stop()
        videoId = null
        _state.value = SessionState.Idle
        publishMedia()
    }

    /** Stops everything this session launched; call when it will not be used again. */
    fun release() {
        stop()
        unlisten()
        observers.forEach(Job::cancel)
        observers = emptyList()
        ticker.cancel()
    }

    // ---- resolving ----

    /** Streams looked up ahead of time ([prefetch]), with when the lookup started. */
    private val prefetched = LinkedHashMap<String, Pair<kotlinx.coroutines.Deferred<ExtractorResult<com.greenaltambe.vela.extractor.StreamSet>>, kotlin.time.Instant>>()

    /**
     * Looks up the streams of [videoIds] now, so that starting one of them later skips the lookup (about 1.3 s per Short, measured in report 240).
     * Used by the Shorts pager for the next videos. At most [PREFETCH_KEEP] are kept, each for [PREFETCH_TTL] (stream addresses expire after hours).
     */
    fun prefetch(videoIds: List<String>) {
        val now = clock.now()
        prefetched.entries.removeAll { (_, v) -> now - v.second > PREFETCH_TTL || (v.first.isCompleted && v.first.getCompletedOrNull() is ExtractorResult.Failure) }
        for (id in videoIds) {
            if (id in prefetched) continue
            prefetched[id] = sessionScope.async { extractor.streams(id) } to now
        }
        while (prefetched.size > PREFETCH_KEEP) prefetched.remove(prefetched.keys.first())?.first?.cancel()
    }

    /** A prefetched lookup for [id] that is still fresh, taken out of the store. */
    private fun takePrefetched(id: String): kotlinx.coroutines.Deferred<ExtractorResult<com.greenaltambe.vela.extractor.StreamSet>>? {
        val (d, at) = prefetched.remove(id) ?: return null
        return d.takeIf { clock.now() - at <= PREFETCH_TTL }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun <T> kotlinx.coroutines.Deferred<T>.getCompletedOrNull(): T? = runCatching { getCompleted() }.getOrNull()

    private suspend fun resolveAndLoad(id: String, resume: Boolean, needsInfo: Boolean, autoPlay: Boolean = true) {
        _state.value = SessionState.Resolving(id, refresh = false)
        val (result, info) = coroutineScope {
            val ahead = takePrefetched(id)
            val s = async { ahead?.let { d -> runCatching { d.await() }.getOrNull() }?.takeIf { it is ExtractorResult.Success } ?: extractor.streams(id) }
            // Only when there is no hint: videoInfo is a second full request on some tiers.
            val i = if (needsInfo) async { extractor.videoInfo(id) } else null
            s.await() to i?.await()
        }
        (info as? ExtractorResult.Success)?.value?.let { take(id, it) }
        publishMedia()
        val set = when (result) {
            is ExtractorResult.Success -> result.value
            is ExtractorResult.Failure -> return fail(id, result.error)
        }
        streams = set; _captions.value = set.captions; _audioTracks.value = set.audioChoices()
        val startMs = if (resume) resumePosition(id) else 0L
        leases.awaitAvailable(set)
        loadPlan(startMs, playWhenReady = autoPlay)
    }

    /** Fills in what a lookup says about [id], the current video, and into its history row if that was written without it. */
    private fun take(id: String, info: com.greenaltambe.vela.extractor.VideoInfo) {
        title = info.title.ifBlank { title }; channelId = info.channelId.ifBlank { channelId }; channelNameShown = info.channelName.ifBlank { channelNameShown }
        artworkUrl = info.thumbnailUrl ?: artworkUrl; channelAvatarUrl = info.channelAvatarUrl ?: channelAvatarUrl
        if (!viewingPrivate && !privacy.isPrivate) runCatching { history.healMissing(accountId(), id, title, channelId) }
    }

    /** The lookup of a start that does not wait for it. A failure leaves what the listing said; an answer for a video no longer on is dropped. */
    private suspend fun lookUpAlongside(id: String) {
        val result = try { extractor.videoInfo(id) } catch (e: kotlin.coroutines.cancellation.CancellationException) { throw e } catch (e: Exception) { return }
        val info = (result as? ExtractorResult.Success)?.value ?: return
        if (videoId != id) return
        take(id, info)
        publishMedia()
        // The channel was not known when the video was loaded: its own speed applies now, unless the viewer has picked one meanwhile.
        if (_state.value is SessionState.Ready && speedOverride == null && _heldSpeed.value == null) {
            controller.setSpeed(settings.resolve(Settings.defaultPlaybackSpeed, channelId.ifEmpty { null }, id))
        }
    }

    /** Re-resolves the streams of the current video and resumes at [positionMs]. */
    private suspend fun refresh(id: String, positionMs: Long, playWhenReady: Boolean, preferOther: Boolean = false) {
        persist()
        _state.value = SessionState.Resolving(id, refresh = true)
        val result = if (preferOther) extractor.streamsPreferringOther(id) else extractor.streams(id)
        currentCoroutineContext().ensureActive() // an answer for a video that is no longer on is dropped
        when (result) {
            is ExtractorResult.Success -> {
                streams = result.value; _captions.value = result.value.captions; _audioTracks.value = result.value.audioChoices()
                leases.awaitAvailable(result.value)
                currentCoroutineContext().ensureActive()
                loadPlan(positionMs, playWhenReady)
            }
            is ExtractorResult.Failure -> fail(id, result.error)
        }
    }

    private fun loadPlan(positionMs: Long, playWhenReady: Boolean) {
        val id = videoId ?: return
        val set = streams ?: return
        val device = constraints().copy(network = network.type.value)
        val base = PlaybackPrefs.from(settings, channelId.ifEmpty { null }, id)
        val prefs = base.copy(maxHeight = maxHeightOverride, audioLanguage = audioKeyOverride ?: base.audioLanguage)
        val plan = StreamSelector.plan(set, prefs, device)
        if (plan is PlaybackPlan.NothingPlayable) {
            _state.value = SessionState.Failed(id, plan.reason)
            return
        }
        val at = firstLoadPosition(positionMs)
        settled = false
        loadedAtMs = at
        controller.load(plan, at, playWhenReady, metadata())
        controller.setSpeed(speedOverride ?: settings.resolve(Settings.defaultPlaybackSpeed, channelId.ifEmpty { null }, id))
        _state.value = SessionState.Ready(id, plan, StreamSelector.availableHeights(set, device), maxHeightOverride, set.client)
    }

    private fun fail(id: String, error: ExtractorError) {
        _state.value = SessionState.Failed(id, "${error.reason}: ${error.message}", extractorError = error)
    }

    private fun needsRefresh(): Boolean = leases.isExpired(streams)

    private fun resumePosition(id: String): Long {
        if (viewingPrivate) return 0
        val last = history.lastForVideo(accountId(), id) ?: return 0
        return if (ResumeRule.resumes(last.positionMs, last.durationMs)) last.positionMs else 0
    }

    // ---- player feedback ----

    private fun ensureObservers() {
        if (observers.any { it.isActive }) return
        observers = listOf(
            sessionScope.launch(start = CoroutineStart.UNDISPATCHED) { controller.state.collect(::onPlayerState) },
            sessionScope.launch(start = CoroutineStart.UNDISPATCHED) {
                controller.events.collect { if (it is PlayerEvent.Error) onPlayerError(it.error) }
            },
        )
    }

    private fun onPlayerState(st: PlayerState) {
        forAddons { it.onPlayerState(st) }
        val previous = lastStatus
        lastStatus = st.status
        if (st.status != PlaybackStatus.IDLE && st.positionMs > 0) lastGood = st
        if (st.status == PlaybackStatus.PLAYING) hasPlayed = true
        if (st.status == PlaybackStatus.BUFFERING && settled && localPlan == null) {
            if (stallJob?.isActive != true) stallJob = sessionScope.launch { delay(stallAfter); onStall() }
        } else if (st.status != PlaybackStatus.BUFFERING) {
            stallJob?.cancel(); stallJob = null
            beforeStall?.let { if (_state.value is SessionState.Resolving) _state.value = it }
            beforeStall = null
        }
        if (st.status == PlaybackStatus.PLAYING || st.status == PlaybackStatus.PAUSED || st.status == PlaybackStatus.ENDED) settled = true
        if (previous == PlaybackStatus.PLAYING && st.status != PlaybackStatus.PLAYING) {
            persist() // accrues the time played so far
            playingSince = null
        } else if (previous != PlaybackStatus.PLAYING && st.status == PlaybackStatus.PLAYING) {
            playingSince = clock.now()
        }
        if (st.status == PlaybackStatus.PLAYING && st.positionMs >= loadedAtMs + PROGRESS_MS) { reResolves = 0; networkRecoveries = 0 }
        if (st.status == PlaybackStatus.ENDED) {
            persist()
            if (_sleepTimer.value?.mode == SleepTimerMode.EndOfVideo) setSleepTimer(null)
        }
    }

    private suspend fun onStall() {
        val id = videoId ?: return
        if (controller.state.value.status != PlaybackStatus.BUFFERING || slowFailovers >= 1 || !settings.resolve(Settings.slowStreamFailover)) return
        slowFailovers++
        val position = controller.state.value.positionMs
        _recoveryNote.value = "stream buffering for ${stallAfter.inWholeSeconds}s at ${position / 1000}s; re-resolved once preferring another source"
        work?.cancel()
        beforeStall = _state.value as? SessionState.Ready
        refresh(id, position, playWhenReady = true, preferOther = true)
        beforeStall = null
    }

    /** Recovers in [work], which the next start, stop or pick by the viewer cancels: the old video must not come back over what is on then. */
    private fun onPlayerError(error: PlaybackError) {
        val id = videoId ?: return
        if (recovery?.isActive == true) return // the failed load is being replaced already
        persist()
        if (localPlan == null && error.kind == PlaybackErrorKind.Network && networkRecoveries < maxNetworkRecoveries) {
            // A handoff changes the client's IP, which also invalidates URLs bound to it, so the streams are resolved again, not just resumed.
            networkRecoveries++
            _recoveryNote.value = "network error (${error.message.take(80)}); re-resolving, try $networkRecoveries/$maxNetworkRecoveries"
            val position = controller.state.value.positionMs
            val wait = networkBackoff * networkRecoveries
            recover {
                delay(wait)
                // Offline: wait (bounded) for a connection before spending a try on the network.
                var waited = 0
                while (network.type.value == NetworkType.OFFLINE && waited < 30) { delay(1.seconds); waited++ }
                refresh(id, position, playWhenReady = true)
            }
            return
        }
        val urlsDead = localPlan == null && (error.kind == PlaybackErrorKind.StreamExpiredOrForbidden || needsRefresh())
        if (!urlsDead || reResolves >= maxReResolves) {
            _state.value = SessionState.Failed(id, "${error.kind}: ${error.message}", playbackError = error)
            return
        }
        reResolves++
        val position = controller.state.value.positionMs
        recover { refresh(id, position, playWhenReady = true) }
    }

    private fun recover(block: suspend () -> Unit) {
        cancelWork()
        val job = sessionScope.launch(start = CoroutineStart.LAZY) { block() }
        work = job; recovery = job
        job.start()
    }

    /** Stops whatever is resolving or recovering for the current video. */
    private fun cancelWork() {
        work?.cancel()
        stallJob?.cancel(); stallJob = null
        beforeStall = null
    }

    // ---- history ----

    private fun accrue() {
        val since = playingSince ?: return
        val now = clock.now()
        val speed = controller.state.value.speed
        watchedMs += ((now - since).inWholeMilliseconds * speed).toLong()
        playingSince = now
    }

    private val _historyWrites = MutableStateFlow(0L)
    /** Counts this session's writes to the watch history: lists that show watched progress on thumbnails read it again when it moves. */
    val historyWrites: StateFlow<Long> = _historyWrites

    private fun persist() {
        val id = videoId ?: return
        if (viewingPrivate || privacy.isPrivate) { viewingPrivate = true; return }
        if (!settled) return
        accrue()
        // A player that was stopped or reset (IDLE) reports position 0; that must never overwrite the position the viewer had reached.
        val raw = controller.state.value
        val st = if (raw.status == PlaybackStatus.IDLE && raw.positionMs == 0L && lastGood.positionMs > 0) raw.copy(positionMs = lastGood.positionMs, durationMs = lastGood.durationMs) else raw
        if (st.status == PlaybackStatus.PLAYING) hasPlayed = true
        if (!hasPlayed) return
        if (recordId == null && watchedMs == 0L && st.positionMs == 0L) return
        val progress = Triple(st.positionMs, st.durationMs, watchedMs)
        if (progress == written) return
        written = progress
        val now = clock.now()
        val existing = recordId
        if (existing == null) {
            recordId = history.begin(accountId(), id, channelId, title, now, st.positionMs, st.durationMs, watchedMs, isShort)
        } else {
            history.update(existing, now, st.positionMs, st.durationMs, watchedMs)
        }
        _historyWrites.value++
    }

    private fun finishCurrent() {
        persist()
        cancelWork()
        lookUp?.cancel()
    }

    // The periodic writer lives as long as the session; it only acts while something is playing.
    private val ticker: Job = sessionScope.launch {
        while (true) {
            delay(historyInterval)
            if (controller.state.value.status == PlaybackStatus.PLAYING) persist()
        }
    }

    companion object {
        /** [SessionState.Ready.client] of a downloaded file. */
        const val OFFLINE_CLIENT = "offline"

        /** Playback this far past the (re)load position counts as the reload having worked. */
        private const val PROGRESS_MS = 3_000L
    }
}

/** One soundtrack the viewer can pick: [key] is its language code (what the stream selector matches on), [label] what the menu shows. */
data class AudioTrackChoice(val key: String, val label: String, val original: Boolean)

/** The distinct language tracks of a stream set, original first; empty unless there are at least two (a single track is no choice). */
internal fun StreamSet.audioChoices(): List<AudioTrackChoice> {
    val tracks = audioStreams.filter { !it.languageCode.isNullOrBlank() }.distinctBy { it.languageCode }
        .map { AudioTrackChoice(it.languageCode!!, it.trackName ?: it.languageCode!!, it.isOriginalTrack) }
    return if (tracks.size >= 2) tracks.sortedByDescending { it.original } else emptyList()
}

/** How long a prefetched stream lookup is used: well inside the hours YouTube's stream addresses last. */
private val PREFETCH_TTL = kotlin.time.Duration.parse("10m")
private const val PREFETCH_KEEP = 4
