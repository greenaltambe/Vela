package com.greenaltambe.vela.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.ytdlp.installedVersion
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.AndroidDatabaseDriverFactory
import com.greenaltambe.vela.data.SqlDelightSettingsStore
import com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository
import com.greenaltambe.vela.data.createDatabase
import com.greenaltambe.vela.extractor.chain.DiagnosticsLog
import com.greenaltambe.vela.extractor.chain.FallbackChain
import com.greenaltambe.vela.extractor.chain.withFaults
import com.greenaltambe.vela.auth.AccountManager
import com.greenaltambe.vela.auth.AndroidKeystoreSecretStore
import com.greenaltambe.vela.auth.CredentialStore
import com.greenaltambe.vela.auth.DbAuditLog
import com.greenaltambe.vela.auth.DbBreakerStore
import com.greenaltambe.vela.auth.GovernorRegistry
import com.greenaltambe.vela.auth.governorLimits
import com.greenaltambe.vela.extractor.chain.PacedExtractor
import com.greenaltambe.vela.extractor.chain.TierOrder
import com.greenaltambe.vela.health.DbHealthStore
import com.greenaltambe.vela.health.ExtractorHealth
import com.greenaltambe.vela.innertube.OkHttpStreamProbe
import com.greenaltambe.vela.extractor.chain.downloadAccountMode
import com.greenaltambe.vela.innertube.InnertubeAccountSync
import com.greenaltambe.vela.extractor.chain.AccountOp
import com.greenaltambe.vela.extractor.chain.AttemptOutcome
import com.greenaltambe.vela.extractor.chain.ExtractorTier
import com.greenaltambe.vela.extractor.chain.TierAttempt
import com.greenaltambe.vela.extractor.chain.TierId
import com.greenaltambe.vela.innertube.AltClientExtractor
import com.greenaltambe.vela.innertube.InnertubeAccountLogin
import kotlin.time.Clock
import kotlin.time.Duration
import com.greenaltambe.vela.extractor.newpipe.NewPipeExtractor
import com.greenaltambe.vela.downloads.createAndroidDownloads
import com.greenaltambe.vela.modules.createModules
import com.greenaltambe.vela.net.OkHttpTransport
import com.greenaltambe.vela.player.PlaybackSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Everything that has to outlive the activity because playback does: the player (which the playback service also
 * wraps in a media session), the extractor chain, and the [PlaybackSession] driving them. One per process; the
 * foreground service keeps the process, and so this, alive while audio plays in the background.
 */
class PlaybackRuntime private constructor(context: Context) {
    private val appContext = context.applicationContext

    /** One database for settings and history; opened on first use. */
    val database by lazy { createDatabase(AndroidDatabaseDriverFactory(appContext)) }

    val settings = SettingsResolver(SqlDelightSettingsStore(database))
    val network = AndroidNetworkMonitor(appContext)
    /** Bounded rotating redacted log (tier attempts and governor decisions) in the app's own files folder. */
    val logFile = com.greenaltambe.vela.net.FileLogSink(java.io.File(appContext.filesDir, "vela.log"))
    val log = DiagnosticsLog(sink = logFile)
    /** Captcha challenges from anonymous requests (see CaptchaActivity) and the exemption cookie they yield. */
    val captcha = com.greenaltambe.vela.extractor.CaptchaCoordinator()
    val exemption by lazy { com.greenaltambe.vela.extractor.SettingsExemptionCookie(SqlDelightSettingsStore(database)) }
    /** The app-wide incognito switch: one for the screens, the player and the modules. */
    val incognito by lazy { com.greenaltambe.vela.privacy.IncognitoSwitch(SqlDelightSettingsStore(database)) }
    val modules by lazy { createModules(OkHttpTransport(), database, settings, accountId = { accounts.active.value.id }, isPrivate = { incognito.on }) }
    /** Accounts and their credentials (Keystore-encrypted, excluded from backup). */
    val accounts by lazy { AccountManager(database, CredentialStore(AndroidKeystoreSecretStore(appContext))) }
    val audit by lazy { DbAuditLog(database, sink = logFile) }
    val governors by lazy { GovernorRegistry(Clock.System, { governorLimits(settings) }, DbBreakerStore(database), audit) }
    val login by lazy { InnertubeAccountLogin(accounts, governors) }
    val profileStore by lazy { com.greenaltambe.vela.auth.ProfileStore(SqlDelightSettingsStore(database)) }
    val profiles by lazy { com.greenaltambe.vela.innertube.InnertubeAccountProfiles(accounts, governors, profileStore) }
    val sync by lazy { InnertubeAccountSync(accounts, governors, database, profiles = profileStore) }
    val reads by lazy {
        com.greenaltambe.vela.innertube.InnertubeAccountReads(
            accounts, governors, profiles = profileStore,
            onFailure = { note("account feed", TierId.AUTHENTICATED, it, AttemptOutcome.FAILED) },
            region = { settings.resolve(com.greenaltambe.vela.core.settings.Settings.contentRegion) },
            onNote = { note("account feed", TierId.AUTHENTICATED, it) },
        )
    }
    /** Tells the signed-in account what is watched (Settings > Privacy, off by default). */
    val activity by lazy {
        com.greenaltambe.vela.innertube.InnertubeAccountActivity(
            accounts, governors,
            enabled = { !incognito.on && settings.resolve(com.greenaltambe.vela.core.settings.Settings.accountReportActivity) },
            note = { line -> log.record(com.greenaltambe.vela.extractor.chain.TierAttempt("activity report", com.greenaltambe.vela.extractor.chain.TierId.AUTHENTICATED, com.greenaltambe.vela.extractor.chain.AttemptOutcome.NOTE, null, line, kotlin.time.Duration.ZERO, kotlin.time.Clock.System.now())) },
            profiles = profileStore,
        )
    }
    val actions by lazy { com.greenaltambe.vela.innertube.InnertubeAccountActions(accounts, governors, profiles = profileStore, pending = com.greenaltambe.vela.auth.DbPendingWrites(database), paused = { incognito.on }) }
    private fun pausedReason(): String? = accounts.active.value.takeIf { it.isSignedIn }
        ?.let { governors.forAccount(it.id).cooldownUntil() }?.let { "account cooling down until ${it.toString().substring(11, 16)} UTC" }

    /** Signed remote configuration (profiles, kill switches, canary videos). Android 13+ verifies Ed25519 natively; older devices keep the bundled data. */
    val remote by lazy { com.greenaltambe.vela.config.createRemoteConfig({ settings.resolve(Settings.remoteConfigUrl) }, SqlDelightSettingsStore(database)) }

    // Tiers on Android: NewPipe (anonymous), the alt client, embedded yt-dlp (Python + QuickJS inside the APK) and,
    // last by default order, yt-dlp with the active account's cookies. Account use goes through the AccountGovernor like everywhere else.
    val embeddedYtDlp by lazy { com.greenaltambe.vela.ytdlp.EmbeddedYtDlp(appContext) }
    private val ytDlpRunner by lazy { com.greenaltambe.vela.ytdlp.EmbeddedProcessRunner(embeddedYtDlp) }
    private fun note(subject: String, tier: TierId, detail: String, outcome: AttemptOutcome = AttemptOutcome.NOTE) =
        log.record(TierAttempt(subject, tier, outcome, null, detail, Duration.ZERO, Clock.System.now()))
    /** Updates the app's own yt-dlp (checksum, version check, canary, rollback). The Health screen offers it when the release check finds a newer tag. */
    val ytDlpUpdater by lazy {
        com.greenaltambe.vela.ytdlp.EmbeddedYtDlpUpdater(embeddedYtDlp.ytDlpFile, embeddedYtDlp::ensureInit, healthCheck = {
            val r = com.greenaltambe.vela.extractor.ytdlp.YtDlpExtractor(ytDlpRunner).streams("dQw4w9WgXcQ")
            r is com.greenaltambe.vela.extractor.ExtractorResult.Success && (r.value.videoStreams.isNotEmpty() || r.value.audioStreams.isNotEmpty())
        }, onResult = { m, ok ->
            note("yt-dlp updater", TierId.YT_DLP, m, if (ok) AttemptOutcome.NOTE else AttemptOutcome.FAILED)
            // "health." keys are not part of a backup.
            SqlDelightSettingsStore(database).put(UPDATE_KEY, com.greenaltambe.vela.core.settings.SettingLayer.Global, "${Clock.System.now().toString().substring(0, 16).replace('T', ' ')} UTC: $m")
        }, initialStatus = SqlDelightSettingsStore(database).get(UPDATE_KEY, com.greenaltambe.vela.core.settings.SettingLayer.Global).orEmpty())
    }
    // Cookie files of a call that was killed mid-flight are deleted as soon as the process starts again (not when the tier is first used).
    init { Thread { runCatching { embeddedYtDlp.cookieDir } }.start() }
    private val ytDlpVersion = com.greenaltambe.vela.ytdlp.ReadOnChange(embeddedYtDlp.ytDlpFile) { embeddedYtDlp.installedVersion(appContext) }
    private val ytDlpLabel = { "yt-dlp ${ytDlpVersion.get() ?: "?"} (embedded Python 3.12 + QuickJS; client picked by yt-dlp itself)" }
    /** Simulated failures (Diagnostics) exist only in debuggable builds. */
    val faults: com.greenaltambe.vela.extractor.chain.FaultInjector? =
        if (appContext.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) com.greenaltambe.vela.extractor.chain.FaultInjector() else null
    private val tiers by lazy {
        val dynamicClientVersion = {
            runCatching { org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getClientVersion() }.getOrNull()
                ?: com.greenaltambe.vela.innertube.WebClient.bundled().clientVersion
        }
        val channelBrowse = com.greenaltambe.vela.innertube.ChannelBrowse(
            clientVersion = dynamicClientVersion,
            onUnknownRenderer = { line ->
                log.record(TierAttempt("alt client", TierId.ALT_CLIENT, AttemptOutcome.NOTE, null, "unknown renderer: $line", Duration.ZERO, Clock.System.now()))
            },
            contentRegion = { settings.resolve(Settings.contentRegion) },
        )
        listOfNotNull(
            ExtractorTier(TierId.ANONYMOUS, PacedExtractor(NewPipeExtractor({ com.greenaltambe.vela.extractor.newpipe.OkHttpDownloader(exemptionCookie = exemption::headerFor) }, region = { settings.resolve(Settings.contentRegion) })), "NewPipeExtractor ${com.greenaltambe.vela.health.NewPipeVersion.VERSION}"),
            ExtractorTier(TierId.ALT_CLIENT, AltClientExtractor(
                profiles = { remote.profiles(com.greenaltambe.vela.innertube.ClientProfile.load()) },
                onProfile = { line ->
                    log.record(TierAttempt("alt client", TierId.ALT_CLIENT, AttemptOutcome.NOTE, null, line, Duration.ZERO, Clock.System.now()))
                },
                contentChecks = { settings.resolve(Settings.allowControversial) },
                channelBrowse = channelBrowse,
            ), "innertube-profiles.json"),
            ExtractorTier(TierId.AUTHENTICATED, com.greenaltambe.vela.extractor.ytdlp.AuthenticatedYtDlpExtractor(
                governors = governors,
                account = { accounts.active.value.takeIf { it.isSignedIn }?.let { a -> accounts.cookies(a.id)?.let { jar -> com.greenaltambe.vela.extractor.ytdlp.AccountCookies(a.id, a.label, jar) } } },
                onCookiesUpdated = { id, jar -> accounts.saveCookies(id, jar) },
                tempDir = embeddedYtDlp.cookieDir, runner = ytDlpRunner,
                // Measured on the phone: yt-dlp's own pick for a signed-in account is WEB_EMBEDDED_PLAYER, whose
                // googlevideo URLs answer 403 for any byte range past ~1 MiB without a PO token, so nothing plays. web_safari plays.
                extraArgs = { listOf("--extractor-args", "youtube:player_client=web_safari") },
                // Some videos give web_safari images only: ask once more with yt-dlp's own clients and the embedded one.
                noFormatsArgs = { listOf("--extractor-args", "youtube:player_client=default,web_embedded") },
            ), ytDlpLabel),
            ExtractorTier(TierId.YT_DLP, PacedExtractor(com.greenaltambe.vela.extractor.ytdlp.YtDlpExtractor(ytDlpRunner, timeout = kotlin.time.Duration.parse("90s"))), ytDlpLabel),
        ).withFaults(faults)
    }
    val health by lazy { ExtractorHealth(tiers, OkHttpStreamProbe(), DbHealthStore(database), onAlert = { HealthNotifier.show(appContext, it); runCatching { com.greenaltambe.vela.data.NotificationRepository(database, accounts.active.value.id).add(com.greenaltambe.vela.data.NotificationKind.HEALTH, it.message(), "Playback may be broken", Clock.System.now(), body = it.message()) } }, slowTiers = setOf(TierId.YT_DLP), canaries = { ExtractorHealth.DefaultCanaries + remote.canaryVideoIds().map { com.greenaltambe.vela.health.Canary(it, "remote") } }) }
    val chain by lazy {
        FallbackChain(tiers, accountMode = { settings.resolve(Settings.accountFallbackMode) }, log = log, allowAgeRestricted = { settings.resolve(Settings.allowAgeRestricted) },
            signedInAccount = { accounts.active.value.takeIf { it.isSignedIn }?.label },
            accountMayServe = { op -> when (op) {
                AccountOp.PLAYBACK -> true
                AccountOp.DETAILS -> settings.resolve(Settings.accountUseForDetails)
                AccountOp.CHANNELS -> settings.resolve(Settings.accountUseForChannels)
                AccountOp.FEED, AccountOp.NEVER -> false
            } },
            tierOrder = { TierOrder.parse(settings.resolve(Settings.accountTierOrder)) }, accountPaused = ::pausedReason, incognitoNow = { incognito.on })
    }
    /** Downloads use the anonymous tiers; the account only when the user allowed it and they failed. */
    val downloadChain by lazy {
        FallbackChain(tiers, accountMode = { downloadAccountMode(settings.resolve(Settings.accountDownloadsMayUse)) }, log = log, allowAgeRestricted = { settings.resolve(Settings.allowAgeRestricted) },
            signedInAccount = { accounts.active.value.takeIf { it.isSignedIn }?.label },
            accountMayServe = { op -> when (op) {
                AccountOp.PLAYBACK -> true
                AccountOp.DETAILS -> settings.resolve(Settings.accountUseForDetails)
                AccountOp.CHANNELS -> settings.resolve(Settings.accountUseForChannels)
                AccountOp.FEED, AccountOp.NEVER -> false
            } },
            tierOrder = { TierOrder.parse(settings.resolve(Settings.accountTierOrder)) }, accountPaused = ::pausedReason, incognitoNow = { incognito.on })
    }

    /** Downloads and the offline library; the queue is recovered when this is first used. */
    val downloads by lazy { createAndroidDownloads(appContext, database, downloadChain, modules, settings, network) { accounts.active.value.id } }

    /** Automatic downloads (scheduled by [AutoDownloadWorker], also runnable from the Rules screen); anonymous tiers only unless the viewer allowed the account for downloads. */
    val autoDownloader by lazy {
        com.greenaltambe.vela.downloads.AutoDownloader(
            com.greenaltambe.vela.downloads.AutoDownloadStore(SqlDelightSettingsStore(database)), downloadChain, downloads.manager, downloads.repo,
            { com.greenaltambe.vela.data.PlaylistRepository(database, accounts.active.value.id) }, { com.greenaltambe.vela.data.HistoryLibrary(database, accounts.active.value.id) },
            network, settings, notifier = com.greenaltambe.vela.data.RecordingDownloadNotifier(com.greenaltambe.vela.downloads.AndroidDownloadNotifier(appContext), { com.greenaltambe.vela.data.NotificationRepository(database, accounts.active.value.id) }, { settings.resolve(com.greenaltambe.vela.core.settings.Settings.notifyDownloads) }),
        )
    }

    private val bandwidthMeter by lazy { DefaultBandwidthMeter.Builder(appContext).build() }

    val player: ExoPlayer by lazy {
        ExoPlayer.Builder(appContext)
            .setBandwidthMeter(bandwidthMeter)
            .setLoadControl(streamingLoadControl())
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    val controller by lazy { Media3PlayerController(player, bandwidthMeter, androidx.media3.datasource.DefaultDataSource.Factory(appContext)) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Moves to the next video; set by the activity, which holds the queue. Returns once that video is loaded, or when there is none. */
    var onSystemNext: (suspend () -> Unit)? = null

    /** Next from the system's media controls. The future completes when the change is over; until then the controls keep showing the video that was on. */
    fun systemNext(): ListenableFuture<*> {
        val done = SettableFuture.create<Unit>()
        scope.launch {
            try { withTimeoutOrNull(SYSTEM_NEXT_TIMEOUT_MS) { onSystemNext?.invoke() } }
            finally { done.set(Unit) }
        }
        return done
    }

    /** Vela's own updates; kept here so a download outlives the activity that started it. */
    val updates by lazy {
        com.greenaltambe.vela.update.AppUpdater(
            com.greenaltambe.vela.health.GeneratedVersions.APP,
            com.greenaltambe.vela.core.http.ApiClient(com.greenaltambe.vela.net.OkHttpTransport(), com.greenaltambe.vela.core.http.InMemoryApiCache()),
            SqlDelightSettingsStore(database), settings, com.greenaltambe.vela.update.AndroidUpdates(appContext), scope,
        )
    }

    private val flags = SqlDelightSettingsStore(database)
    private val wasPlayingKey = "battery.wasPlaying"
    private val explainedKey = "battery.explained"
    /** True when the previous process of this app died while something was playing (no clean pause/stop): the system, or a battery manager, killed it. Evaluated once, before this process records anything. */
    val previousProcessDiedWhilePlaying: Boolean = flags.get(wasPlayingKey, com.greenaltambe.vela.core.settings.SettingLayer.Global) == "1"
    val batteryHintAlreadyShown: Boolean get() = flags.get(explainedKey, com.greenaltambe.vela.core.settings.SettingLayer.Global) == "1"
    fun markBatteryHintShown() = flags.put(explainedKey, com.greenaltambe.vela.core.settings.SettingLayer.Global, "1")
    init {
        // Not at construction: touching `controller` builds ExoPlayer on the main thread before the first frame. Start when the main thread is idle.
        android.os.Looper.getMainLooper().queue.addIdleHandler { scope.launch {
            controller.state.map { it.status == com.greenaltambe.vela.player.PlaybackStatus.PLAYING }.distinctUntilChanged()
                .collect { flags.put(wasPlayingKey, com.greenaltambe.vela.core.settings.SettingLayer.Global, if (it) "1" else "0") }
        }; false }
    }

    /** The controller the session drives: Media3, or a DLNA device while casting. */
    val switching by lazy { com.greenaltambe.vela.cast.SwitchingController(controller) }
    val cast: com.greenaltambe.vela.cast.CastManager by lazy {
        // Android drops multicast replies unless a MulticastLock is held; it is held only for the seconds a search runs.
        val wifi = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
        val lock = wifi.createMulticastLock("vela-cast").apply { setReferenceCounted(false) }
        com.greenaltambe.vela.cast.CastManager(
            com.greenaltambe.vela.cast.dlna.DlnaCastBackend(scope, onSearchWindow = { search -> lock.acquire(); try { search() } finally { if (lock.isHeld) lock.release() } }),
            switching,
        )
    }

    val session: PlaybackSession by lazy {
        PlaybackSession(
            com.greenaltambe.vela.privacy.IncognitoExtractor(com.greenaltambe.vela.extractor.CaptchaAwareExtractor(com.greenaltambe.vela.extractor.TimeoutExtractor(chain), captcha)) { incognito.on },
            switching, settings, SqlDelightWatchHistoryRepository(database), scope,
            network = network, constraints = { deviceConstraints(appContext).copy(castOnly = cast.casting) },
            addons = listOf(modules.sponsorBlock, com.greenaltambe.vela.player.ActivityAddon(activity, isPrivate = { incognito.on })),
            accountId = { accounts.active.value.id }, privacy = com.greenaltambe.vela.privacy.Privacy(incognito),
        )
    }

    /** Whether an activity of the app is on screen (set by MainActivity): a limit reached with none is told by notification. */
    @Volatile var appVisible = false

    /**
     * Digital wellbeing's limits, shared with the activity's services: ticked here too, so listening with the app closed or the screen off counts
     * (owner's decision: passive viewing counts) and a limit can pause it.
     */
    val wellbeing: com.greenaltambe.vela.wellbeing.WellbeingGuard by lazy {
        val store = SqlDelightSettingsStore(database)
        com.greenaltambe.vela.wellbeing.WellbeingGuard(settings, store, { System.currentTimeMillis() }, { java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000 }).also { guard ->
            guard.register {
                com.greenaltambe.vela.wellbeing.PlayState(
                    playing = switching.state.value.status == com.greenaltambe.vela.player.PlaybackStatus.PLAYING, private = incognito.on, pause = { session.pause() }, resume = { session.play() },
                    startSleepTimer = { m -> if (session.sleepTimer.value == null) session.setSleepTimer(com.greenaltambe.vela.library.SleepTimerMode.After(kotlin.time.Duration.parse("${m}m"))) },
                )
            }
            // An open activity ticks the same guard, also while it is not on screen, so either of the two may be the one that pauses.
            guard.onPaused = { hold -> if (!appVisible) WellbeingNotifier.show(appContext, hold) }
            scope.launch {
                while (true) {
                    kotlinx.coroutines.delay(1_000)
                    runCatching { guard.tick() }
                }
            }
        }
    }

    companion object {
        private const val UPDATE_KEY = "health.ytdlp.lastUpdate"
        private const val SYSTEM_NEXT_TIMEOUT_MS = 60_000L
        @Volatile private var instance: PlaybackRuntime? = null

        fun get(context: Context): PlaybackRuntime =
            instance ?: synchronized(this) { instance ?: PlaybackRuntime(context).also { instance = it } }
    }
}
