package com.greenaltambe.vela.player.mpv

import com.greenaltambe.vela.player.PlaybackError
import com.greenaltambe.vela.player.PlaybackErrorKind
import com.greenaltambe.vela.player.PlaybackMetadata
import com.greenaltambe.vela.player.PlaybackPlan
import com.greenaltambe.vela.player.PlaybackStats
import com.greenaltambe.vela.player.PlayerController
import com.greenaltambe.vela.player.PlayerEvent
import com.greenaltambe.vela.player.PlayerState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * [PlayerController] over libmpv with the software render API. Safe to call from any thread: commands run on one
 * control thread (so the UI thread never blocks on mpv) and mpv's events on another.
 *
 * - **State** is derived from mpv's observed properties by [MpvStateMapper]; position is published at most every 250 ms.
 * - **Errors**: from the chunking proxy (exact upstream status, immediately), and from mpv's `end-file` error with the
 *   recent log lines (non-proxied URLs). At most one error per [load].
 * - **Shutdown** ([release]) is idempotent and orders itself: stop commands, join threads, render context, core, proxy.
 *
 * @param runEventLoop false in tests, which feed events through [dispatch].
 */
class MpvPlayerController(
    backend: MpvBackend,
    private val config: MpvConfig = MpvConfig(),
    private val control: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "vela-mpv-control").apply { isDaemon = true } },
    runEventLoop: Boolean = true,
    private val proxyFactory: ((UpstreamFailureSink) -> ChunkingProxy)? = { sink -> ChunkingProxy(config.chunkSizeBytes) { sink.onFailure(it) } },
) : PlayerController {
    /** Lets the proxy report into the controller without a constructor cycle. */
    fun interface UpstreamFailureSink { fun onFailure(failure: UpstreamFailure) }

    private val client: MpvClient = backend.create()
    private val proxy: ChunkingProxy? = if (config.chunkedRanges) proxyFactory?.invoke { onUpstreamFailure(it) } else null
    private var renderLoop: SoftwareRenderLoop? = null

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state

    private val _stats = MutableStateFlow(PlaybackStats())
    val stats: StateFlow<PlaybackStats> = _stats

    private val _events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 8)
    override val events = _events.asSharedFlow()

    private val _volume = MutableStateFlow(100)
    val volume: StateFlow<Int> = _volume

    private val released = AtomicBoolean(false)
    private val lock = Any()

    // ---- guarded by lock ----
    private var snapshot = MpvSnapshot()
    private var loadGeneration = 0
    private var errorEmitted = false
    private var recentLog = ArrayDeque<String>()
    private var upstreamStatus: Int? = null
    /** Whether mpv has the current load's file open: before that it refuses a seek, which is held in [heldSeekMs] until then. */
    private var fileOpen = false
    private var heldSeekMs: Long? = null

    private var eventThread: Thread? = null
    private var statsTimer: ScheduledExecutorService? = null

    init {
        try {
            for ((k, v) in MpvOptions.initOptions(config)) client.setOption(k, v)
            client.initialize()
            client.requestLog("warn")
            client.observe("time-pos", MpvFormat.Double)
            client.observe("duration", MpvFormat.Double)
            client.observe("pause", MpvFormat.Flag)
            client.observe("paused-for-cache", MpvFormat.Flag)
            client.observe("core-idle", MpvFormat.Flag)
            client.observe("eof-reached", MpvFormat.Flag)
            client.observe("speed", MpvFormat.Double)
            renderLoop = SoftwareRenderLoop(client)
        } catch (t: Throwable) {
            runCatching { client.close() }
            proxy?.close()
            throw t
        }
        if (runEventLoop) {
            eventThread = Thread(::eventLoop, "vela-mpv-events").apply { isDaemon = true; start() }
            statsTimer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "vela-mpv-stats").apply { isDaemon = true } }
                .also { it.scheduleWithFixedDelay({ runCatching { refreshStats() } }, 1, 1, TimeUnit.SECONDS) }
        }
    }

    // ---- video surface -------------------------------------------------------------------------------------------

    fun attachSink(sink: FrameSink) { renderLoop?.setSink(sink) }
    /** Returns only once no frame is being written into [sink], so the caller may free its memory right after. */
    fun detachSink(sink: FrameSink) { renderLoop?.detachSink(sink) }
    fun setSurfaceSize(width: Int, height: Int) { renderLoop?.setSize(width, height) }

    val framesRendered: Long get() = renderLoop?.framesRendered?.get() ?: 0
    val framesSkipped: Long get() = renderLoop?.framesSkipped?.get() ?: 0
    val averageRenderMs: Double get() = renderLoop?.averageRenderMs ?: 0.0

    /** The proxy's counters, for measurements; null when chunking is off. */
    val proxyBytesServed: Long get() = proxy?.bytesServed?.get() ?: 0

    /** mpv's own report of what it opened, e.g. `pipewire`. Null until the first file has started. */
    fun property(name: String): String? = client.getProperty(name)

    // ---- PlayerController ----------------------------------------------------------------------------------------

    override fun load(plan: PlaybackPlan, startPositionMs: Long, playWhenReady: Boolean, metadata: PlaybackMetadata) {
        lastPlan = plan; lastMetadata = metadata
        val generation = synchronized(lock) {
            loadGeneration += 1
            errorEmitted = false
            recentLog.clear()
            upstreamStatus = null
            fileOpen = false; heldSeekMs = null
            snapshot = snapshot.copy(
                loadRequested = true, failed = false, eofReached = false, pause = !playWhenReady, pausedForCache = false,
                coreIdle = true, timePosSeconds = null, durationSeconds = null,
                positionOverrideMs = startPositionMs,
            )
            publishLocked(force = true)
            loadGeneration
        }
        submit {
            if (generation != currentGeneration()) return@submit
            proxy?.reset()
            val live = plan as? PlaybackPlan.Hls
            val opened = proxy?.let { p -> live?.copy(url = p.registerLive(live.url, live.headers)) } ?: plan
            val load = MpvOptions.build(
                opened, startPositionMs, playWhenReady, metadata,
                route = { role, url, headers -> proxy?.takeIf { plan !is PlaybackPlan.Hls && plan !is PlaybackPlan.Local }?.register(role, url, headers) ?: url },
                chunked = proxy != null,
            )
            if (load == null) {
                fail(generation, PlaybackError(PlaybackErrorKind.Other, (plan as? PlaybackPlan.NothingPlayable)?.reason ?: "nothing playable"))
                return@submit
            }
            applyHeaders(load)
            loadfile(load)
            // `speed` survives loadfile, `pause` is per file via the option above.
        }
    }

    /** mpv older than 0.38 rejects the index argument ("invalid parameter"): the first refusal is retried without it, and that form is kept once it worked. */
    private var legacyLoadfile = false

    private fun loadfile(load: MpvLoad) {
        if (legacyLoadfile) return client.command(*load.loadfileArgs(legacy = true))
        try { client.command(*load.loadfileArgs()) } catch (first: Exception) {
            try { client.command(*load.loadfileArgs(legacy = true)); legacyLoadfile = true } catch (_: Exception) { throw first }
        }
    }

    private fun applyHeaders(load: MpvLoad) {
        client.setProperty("user-agent", load.userAgent ?: "")
        client.command("change-list", "http-header-fields", "clr", "")
        for (field in load.headerFields) client.command("change-list", "http-header-fields", "append", field)
    }

    override fun play() = submit {
        synchronized(lock) { snapshot = snapshot.copy(pause = false) }
        // At the end of a keep-open file, un-pausing does nothing: start over, as the Android player does.
        if (synchronized(lock) { snapshot.eofReached }) try { client.command("seek", "0", "absolute") } catch (_: MpvException) { /* un-pause all the same */ }
        client.setProperty("pause", "no")
    }

    override fun pause() = submit {
        client.setProperty("pause", "yes")
    }

    override fun seekTo(positionMs: Long) {
        val generation = synchronized(lock) {
            snapshot = snapshot.copy(positionOverrideMs = positionMs, eofReached = false)
            overrideSetAtMs = System.currentTimeMillis()
            publishLocked(force = true)
            loadGeneration
        }
        submit { sendSeek(generation, positionMs) }
    }

    /**
     * Sends a seek, or holds it while mpv is still opening the file, which it answers with "error running command" (SponsorBlock skipping a segment at
     * the very start does exactly that). A refused seek never ends the viewing: playback goes on from where it is.
     */
    private fun sendSeek(generation: Int, positionMs: Long) {
        synchronized(lock) {
            if (generation != loadGeneration) return
            if (!fileOpen) { heldSeekMs = positionMs; return }
        }
        try { client.command("seek", "%.3f".format(java.util.Locale.ROOT, positionMs / 1000.0), "absolute") } catch (_: MpvException) {
            synchronized(lock) { if (generation == loadGeneration) { snapshot = snapshot.copy(positionOverrideMs = null); publishLocked(force = true) } }
        }
    }

    private fun onFileOpen() {
        val (generation, held) = synchronized(lock) {
            fileOpen = true
            if (heldSeekMs != null) overrideSetAtMs = System.currentTimeMillis()
            loadGeneration to heldSeekMs.also { heldSeekMs = null }
        }
        if (held != null) submit { sendSeek(generation, held) }
    }

    /**
     * mpv ignores a seek towards the end of a live HLS stream (measured: a seek to the cached end did nothing), so going live loads the stream
     * again, which starts at the live edge. Only for live HLS; anything else is left alone.
     */
    override fun goLive() {
        val plan = lastPlan as? PlaybackPlan.Hls ?: return
        load(plan, 0, true, lastMetadata ?: PlaybackMetadata())
    }
    @Volatile private var lastPlan: PlaybackPlan? = null
    @Volatile private var lastMetadata: PlaybackMetadata? = null

    override fun setSpeed(speed: Float) {
        synchronized(lock) { snapshot = snapshot.copy(speed = speed.toDouble()); publishLocked(force = true) }
        submit { client.setProperty("speed", speed.toString()) }
    }

    override fun setVolume(volume: Float) = setVolume((volume * 100).toInt())

    fun setVolume(percent: Int) {
        val v = percent.coerceIn(0, 130)
        _volume.value = v
        submit { client.setProperty("volume", v.toString()) }
    }

    override fun stop() {
        synchronized(lock) {
            loadGeneration += 1
            fileOpen = false; heldSeekMs = null
            val speed = snapshot.speed
            snapshot = MpvSnapshot(speed = speed)
            _state.value = MpvStateMapper.map(snapshot)
            _stats.value = PlaybackStats()
        }
        submit { client.command("stop"); proxy?.reset() }
    }

    override fun release() {
        if (!released.compareAndSet(false, true)) return
        statsTimer?.shutdownNow()
        // Queued commands may still be useful (a final `stop`); give them a moment, then force.
        runCatching { control.submit { runCatching { client.command("stop") } }.get(1, TimeUnit.SECONDS) }
        control.shutdown()
        if (!control.awaitTermination(2, TimeUnit.SECONDS)) control.shutdownNow()
        renderLoop?.close()
        client.close() // wakes the event loop, frees the render context (already done), destroys the core
        eventThread?.join(2000)
        proxy?.close()
        synchronized(lock) { _state.value = PlayerState(speed = snapshot.speed.toFloat()) }
    }

    // ---- events --------------------------------------------------------------------------------------------------

    private fun eventLoop() {
        while (!released.get()) {
            val event = try { client.waitEvent(0.25) } catch (e: MpvClosedException) { return }
            if (event == MpvEvent.Shutdown) return
            dispatch(event)
        }
    }

    /** Applies one mpv event. Internal so tests can drive the controller with scripted events. */
    internal fun dispatch(event: MpvEvent) {
        when (event) {
            is MpvEvent.Property -> synchronized(lock) {
                snapshot = when (event.name) {
                    "time-pos" -> snapshot.copy(timePosSeconds = event.value as? Double)
                    "duration" -> snapshot.copy(durationSeconds = event.value as? Double)
                    "pause" -> snapshot.copy(pause = event.value as? Boolean ?: snapshot.pause)
                    "paused-for-cache" -> snapshot.copy(pausedForCache = event.value as? Boolean ?: false)
                    "core-idle" -> snapshot.copy(coreIdle = event.value as? Boolean ?: true)
                    "eof-reached" -> snapshot.copy(eofReached = event.value as? Boolean ?: false)
                    "speed" -> snapshot.copy(speed = event.value as? Double ?: snapshot.speed)
                    else -> snapshot
                }
                publishLocked()
            }
            MpvEvent.StartFile -> synchronized(lock) { fileOpen = false }
            MpvEvent.FileLoaded -> onFileOpen()
            MpvEvent.PlaybackRestart -> {
                // While a seek is still held, its target stays on show.
                synchronized(lock) { if (heldSeekMs == null) { snapshot = snapshot.copy(positionOverrideMs = null); publishLocked(force = true) } }
                onFileOpen()
            }
            is MpvEvent.Log -> synchronized(lock) {
                if (event.level in setOf("error", "fatal", "warn")) {
                    recentLog.addLast("${event.prefix}: ${event.text}")
                    while (recentLog.size > 12) recentLog.removeFirst()
                }
            }
            is MpvEvent.EndFile -> onEndFile(event)
            else -> Unit
        }
    }

    private fun onEndFile(event: MpvEvent.EndFile) {
        if (event.reason != EndReason.Error) return // Eof is shown through eof-reached (keep-open); Stop/Redirect are ours
        val (generation, error) = synchronized(lock) {
            loadGeneration to mpvPlaybackError(event.errorCode, errorName(event.errorCode), recentLog.toList(), upstreamStatus)
        }
        fail(generation, error)
    }

    private fun errorName(code: Int) = when (code) {
        MpvErrorCode.LOADING_FAILED -> "loading failed"
        MpvErrorCode.AO_INIT_FAILED -> "audio output init failed"
        MpvErrorCode.VO_INIT_FAILED -> "video output init failed"
        MpvErrorCode.NOTHING_TO_PLAY -> "nothing to play"
        MpvErrorCode.UNKNOWN_FORMAT -> "unknown format"
        MpvErrorCode.UNSUPPORTED -> "unsupported"
        else -> "mpv error $code"
    }

    private fun onUpstreamFailure(failure: UpstreamFailure) {
        val generation = synchronized(lock) {
            if (failure.status != null) upstreamStatus = failure.status
            loadGeneration
        }
        val kind = classifyMpvError(MpvErrorCode.LOADING_FAILED, failure.status, failure.message)
        fail(generation, PlaybackError(kind, "${failure.role}: ${failure.message}", failure.status))
    }

    /** Emits [error] once per load, and only if [generation] is still the current load. */
    private fun fail(generation: Int, error: PlaybackError) {
        synchronized(lock) {
            if (generation != loadGeneration || errorEmitted) return
            errorEmitted = true
            snapshot = snapshot.copy(failed = true, positionOverrideMs = snapshot.positionOverrideMs)
            publishLocked(force = true)
        }
        _events.tryEmit(PlayerEvent.Error(error))
    }

    private fun currentGeneration() = synchronized(lock) { loadGeneration }

    private fun publishLocked(force: Boolean = false) {
        val new = MpvStateMapper.map(snapshot)
        if (force || MpvStateMapper.worthPublishing(_state.value, new)) _state.value = new
    }

    // ---- stats ---------------------------------------------------------------------------------------------------

    @Volatile private var overrideSetAtMs = 0L

    fun refreshStats() {
        if (released.get() || !synchronized(lock) { snapshot.loadRequested }) return
        // A seek past what is cached (live streams) is ignored by mpv and never sends playback-restart: without this the shown position would stay at the target for ever (measured: 630 s shown, 20 s real).
        synchronized(lock) {
            val o = snapshot.positionOverrideMs
            if (o != null && System.currentTimeMillis() - overrideSetAtMs > 3_000 && snapshot.timePosSeconds != null) { snapshot = snapshot.copy(positionOverrideMs = null); publishLocked(force = true) }
        }
        run {
            val cached = client.getProperty("demuxer-cache-time")?.toDoubleOrNull(); val pos = client.getProperty("time-pos")?.toDoubleOrNull()
            val ahead = if (cached != null && pos != null) ((cached - pos) * 1000).toLong().coerceAtLeast(0) else null
            synchronized(lock) { if (snapshot.cacheAheadMs != ahead) { snapshot = snapshot.copy(cacheAheadMs = ahead); publishLocked() } }
        }
        fun str(name: String) = client.getProperty(name)
        fun num(name: String) = str(name)?.toDoubleOrNull()
        val w = num("video-params/w")?.toInt()
        val h = num("video-params/h")?.toInt()
        val fps = num("container-fps") ?: num("estimated-vf-fps")
        val hwdec = str("hwdec-current")?.takeIf { it.isNotBlank() && it != "no" }
        val position = num("time-pos") ?: 0.0
        val cached = num("demuxer-cache-time")
        val proxyBps = proxy?.lastChunkBitsPerSecond?.takeIf { it > 0 }
        val ownBps = num("cache-speed")?.let { (it * 8).toLong() }?.takeIf { it > 0 }
        _stats.value = PlaybackStats(
            videoResolution = if (w != null && h != null && w > 0) "${w}x$h" + (fps?.let { "@${Math.round(it)}" } ?: "") else null,
            videoCodec = str("video-format")?.let { it + (hwdec?.let { d -> " ($d)" } ?: "") },
            videoBitrateBps = num("video-bitrate")?.toLong()?.takeIf { it > 0 },
            audioCodec = str("audio-codec-name"),
            audioBitrateBps = num("audio-bitrate")?.toLong()?.takeIf { it > 0 },
            bandwidthEstimateBps = proxyBps ?: ownBps,
            bufferedAheadMs = cached?.let { ((it - position) * 1000).toLong().coerceAtLeast(0) } ?: 0,
            droppedFrames = (num("frame-drop-count")?.toInt() ?: 0) + (num("decoder-frame-drop-count")?.toInt() ?: 0),
        )
    }

    private inline fun submit(crossinline block: () -> Unit) {
        if (released.get()) return
        try {
            control.execute {
                try { block() } catch (e: MpvClosedException) { /* shut down meanwhile */ } catch (e: MpvException) {
                    fail(currentGeneration(), PlaybackError(PlaybackErrorKind.Other, e.message ?: "mpv error", cause = e))
                }
            }
        } catch (e: RejectedExecutionException) { /* released */ }
    }
}
