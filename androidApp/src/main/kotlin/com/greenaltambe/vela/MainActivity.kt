package com.greenaltambe.vela

import com.greenaltambe.vela.ytdlp.installedVersion
import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.WindowControls
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.player.videoHeight
import com.greenaltambe.vela.playback.AndroidPlayerHost
import com.greenaltambe.vela.playback.PlaybackRuntime
import com.greenaltambe.vela.playback.VelaPlaybackService
import com.greenaltambe.vela.ui.nav.skipToNext
import com.greenaltambe.vela.ui.platform.LocalInPictureInPicture
import com.greenaltambe.vela.ui.theme.DefaultAppearanceSource
import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.ui.openSharedInIncognito
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * What outlives the activity while the app runs: Android builds the activity again for a new font size, display size or language, and the pages, with
 * what they had loaded, are then still there. (After the app itself was ended, [PAGES] brings the page stack back.)
 */
class KeptPages : androidx.lifecycle.ViewModel() {
    val navigator = com.greenaltambe.vela.ui.nav.Navigator()
    val homeFeed = com.greenaltambe.vela.ui.screens.HomeFeedStore()
    /** An activity has shown them before. */
    var used = false
}

/** The page stack's name in the activity's saved state. */
private const val PAGES = "vela.pages"

class MainActivity : ComponentActivity() {
    // The system document picker for backups. The launchers must exist before the activity is started, hence fields.
    private var pendingSave: kotlinx.coroutines.CompletableDeferred<android.net.Uri?>? = null
    private var pendingOpen: kotlinx.coroutines.CompletableDeferred<android.net.Uri?>? = null
    private val createDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { pendingSave?.complete(it) }
    private val openDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { pendingOpen?.complete(it) }
    private val backupFiles = object : com.greenaltambe.vela.backup.BackupFiles {
        override suspend fun save(suggestedName: String, text: String): String? {
            val d = kotlinx.coroutines.CompletableDeferred<android.net.Uri?>().also { pendingSave = it }
            createDoc.launch(suggestedName)
            val uri = d.await() ?: return null
            kotlinx.coroutines.withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
            return uri.lastPathSegment ?: uri.toString()
        }
        override suspend fun pick(): String? {
            val d = kotlinx.coroutines.CompletableDeferred<android.net.Uri?>().also { pendingOpen = it }
            openDoc.launch(arrayOf("application/json", "text/plain", "*/*"))
            val uri = d.await() ?: return null
            return kotlinx.coroutines.withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)?.use { String(it.readBytes()) } }
        }
    }
    private var pendingTree: kotlinx.coroutines.CompletableDeferred<android.net.Uri?>? = null
    private val openTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { pendingTree?.complete(it) }
    private val syncFolders = com.greenaltambe.vela.sync.AndroidSyncFolders(this) {
        kotlinx.coroutines.CompletableDeferred<android.net.Uri?>().also { pendingTree = it }.let { d -> openTree.launch(null); d.await() }
    }
    private val backupFolders = com.greenaltambe.vela.sync.AndroidBackupFolders(this) {
        kotlinx.coroutines.CompletableDeferred<android.net.Uri?>().also { pendingTree = it }.let { d -> openTree.launch(null); d.await() }
    }
    /** Android drops broadcast packets unless a multicast lock is held; Sync holds it only while it is looking for devices. */
    private val lanLock by lazy {
        (applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as android.net.wifi.WifiManager).createMulticastLock("vela-sync").apply { setReferenceCounted(false) }
    }
    private val runtime by lazy { PlaybackRuntime.get(this) }
    private val host by lazy { AndroidPlayerHost(runtime, ::ensureNotificationPermission) }
    private val healthSchedule by lazy { com.greenaltambe.vela.playback.HealthWorker.schedule(applicationContext); com.greenaltambe.vela.playback.AutoDownloadWorker.schedule(applicationContext); com.greenaltambe.vela.playback.FeedRefreshWorker.schedule(applicationContext); com.greenaltambe.vela.playback.AccountHistoryWorker.schedule(applicationContext); com.greenaltambe.vela.playback.PlaylistSyncWorker.schedule(applicationContext); com.greenaltambe.vela.playback.SyncWorker.schedule(applicationContext); com.greenaltambe.vela.playback.AutoBackupWorker.schedule(applicationContext) }
    /** Reads the account's history at start when the setting says so (ON_START, or EVERY_6H when six hours have passed). */
    private val historyOnStart by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { services.homeFirst.await(); runCatching { services.accountHistory.syncIfDue(com.greenaltambe.vela.auth.HistorySyncTrigger.START) } }
    }
    /** Sync between devices: shortly after start, then periodically while the app is open (nothing happens until the viewer sets it up). */
    private val syncAuto by lazy { val s = CoroutineScope(SupervisorJob() + Dispatchers.IO); services.syncService.startAuto(s); services.autoBackups.startAuto(s) }
    private val remoteConfigJob by lazy {
        // Fetched once per start in the background; a failure only changes the Diagnostics line and keeps the last good config.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runtime.remote.refresh()
            runtime.log.record(com.greenaltambe.vela.extractor.chain.TierAttempt("remote config", com.greenaltambe.vela.extractor.chain.TierId.ALT_CLIENT,
                com.greenaltambe.vela.extractor.chain.AttemptOutcome.NOTE, null, runtime.remote.status.value, kotlin.time.Duration.ZERO, kotlin.time.Clock.System.now()))
        }
    }
    private val services by lazy {
        remoteConfigJob; healthSchedule
        AppServices(
            com.greenaltambe.vela.extractor.CaptchaAwareExtractor(com.greenaltambe.vela.extractor.TimeoutExtractor(runtime.chain), runtime.captcha), runtime.settings, runtime.log, runtime.database, host,
            utcOffsetMinutes = { TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000 },
            settingPlatform = com.greenaltambe.vela.core.settings.SettingPlatform.ANDROID,
            modules = runtime.modules,
            downloads = runtime.downloads,
            accounts = runtime.accounts,
            login = runtime.login,
            sync = runtime.sync,
            actions = runtime.actions,
            reads = runtime.reads,
            profiles = runtime.profiles,
            audit = runtime.audit,
            incognito = runtime.incognito,
            updates = runtime.updates,
            wellbeingGuard = runtime.wellbeing,
            health = runtime.health,
            governors = runtime.governors,
            faults = runtime.faults,
            backupFiles = backupFiles,
            syncFolders = syncFolders,
            networkType = { runtime.network.type.value },
            backupStorage = com.greenaltambe.vela.backup.fileBackupStorage(java.io.File(filesDir, "backups").path, "This app's folder"),
            backupFolders = backupFolders,
            webDavFactory = { u, n, pw -> com.greenaltambe.vela.syncwebdav.WebDavSyncBackend(u, n, pw) },
            lanTransport = com.greenaltambe.vela.synclan.LanSyncTransport(java.io.File(filesDir, "sync-lan"), networkLock = { on ->
                val wifi = applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as android.net.wifi.WifiManager
                if (on) lanLock.acquire() else if (lanLock.isHeld) lanLock.release()
            }),
            deviceName = Build.MODEL ?: "Android",
            liveChat = com.greenaltambe.vela.innertube.LiveChatClient(),
            captcha = runtime.captcha,
            solveCaptcha = { url -> startActivity(Intent(this, com.greenaltambe.vela.auth.CaptchaActivity::class.java).putExtra(com.greenaltambe.vela.auth.CaptchaActivity.EXTRA_URL, url)) },
            autoDownloader = runtime.autoDownloader,
            exportLog = { val out = java.io.File(getExternalFilesDir(null) ?: filesDir, "vela-log-${System.currentTimeMillis() / 1000}.txt"); out.writeText(runtime.logFile.readAll()); out.path },
            releases = listOf<com.greenaltambe.vela.health.ReleaseWatch?>(com.greenaltambe.vela.health.ReleaseWatch(com.greenaltambe.vela.health.ReleaseCheck(
                "NewPipeExtractor", com.greenaltambe.vela.health.NewPipeVersion.VERSION, "TeamNewPipe/NewPipeExtractor",
                com.greenaltambe.vela.core.http.ApiClient(com.greenaltambe.vela.net.OkHttpTransport(), com.greenaltambe.vela.core.http.InMemoryApiCache()),
                com.greenaltambe.vela.data.SqlDelightSettingsStore(runtime.database))),
                runtime.embeddedYtDlp.installedVersion(applicationContext)?.let { v -> com.greenaltambe.vela.health.ReleaseWatch(com.greenaltambe.vela.health.ReleaseCheck(
                    "yt-dlp", v, "yt-dlp/yt-dlp", com.greenaltambe.vela.core.http.ApiClient(com.greenaltambe.vela.net.OkHttpTransport(), com.greenaltambe.vela.core.http.InMemoryApiCache()),
                    com.greenaltambe.vela.data.SqlDelightSettingsStore(runtime.database)),
                    copies = listOf(com.greenaltambe.vela.health.ToolCopy("embedded in the app (Python 3.12 + QuickJS, no root, no PATH)", v, used = true, updateHint = "Health > Install, or the Settings option for automatic yt-dlp updates"))) }).filterNotNull(),
            managedYtDlp = runtime.ytDlpUpdater,
            webLogin = { startActivity(android.content.Intent(this, com.greenaltambe.vela.auth.WebLoginActivity::class.java)) },
        )
    }

    /** Connecting a controller binds the playback service, which is what lets Media3 raise the foreground notification. */
    private var mediaController: ListenableFuture<MediaController>? = null
    private var askedForNotifications = false
    private var inPip by mutableStateOf(false)
    private var fullscreen by mutableStateOf(false)

    /** Immersive fullscreen with the same overlay controls: system bars hidden, the screen turned to landscape. */
    private val windowControls = object : WindowControls {
        override val isFullscreen: Boolean get() = fullscreen
        override fun toggleFullscreen() = applyFullscreen(!fullscreen, byUser = true)
        override fun exitFullscreenKeepOrientation() = applyFullscreen(false, byUser = false)
    }
    /** The fullscreen swipes: this window's brightness (the system setting is left alone) and the music stream's volume, the one the buttons change while video plays. */
    private val playerLevels = object : com.greenaltambe.vela.ui.platform.PlayerLevels {
        private val audio get() = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        override var brightness: Float
            get() = window.attributes.screenBrightness.takeIf { it >= 0f }
                ?: (android.provider.Settings.System.getInt(contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128) / 255f)
            // Never fully black: a swipe to the bottom ends at 1%, so the picture can still be seen to swipe back up.
            set(value) { window.attributes = window.attributes.also { it.screenBrightness = value.coerceIn(0.01f, 1f) } }
        override fun useSystemBrightness() { window.attributes = window.attributes.also { it.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
        override var volume: Float
            get() = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            set(value) {
                val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, Math.round(value.coerceIn(0f, 1f) * max).coerceIn(0, max), 0)
            }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* playback works either way */ }

    /** The buttons in the picture-in-picture window. */
    private val pipButtons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_PIP_TOGGLE -> if (runtime.switching.state.value.status == PlaybackStatus.PLAYING) runtime.session.pause() else runtime.session.play()
                ACTION_PIP_BACKGROUND -> listenInBackground()
            }
        }
    }

    /** Set from the music button until the app is on screen again: nothing may bring the picture-in-picture window back meanwhile. */
    private var listeningInBackground = false

    /** Closes the picture-in-picture window and keeps playing: moving a pinned task to the back removes the window and stops the activity, not the playback service. */
    private fun listenInBackground() {
        if (runtime.switching.state.value.status == PlaybackStatus.PAUSED) runtime.session.play()
        listeningInBackground = true
        updatePipParams()
        moveTaskToBack(true)
    }

    /**
     * If the last process died while playing (the OS or a battery manager killed background playback), say so once and offer the
     * system's battery-optimisation screen. Skipped when the app is already exempt; no permission is needed to open that screen.
     */
    private fun explainBatteryOptimisationOnce() {
        if (!runtime.previousProcessDiedWhilePlaying || runtime.batteryHintAlreadyShown) return
        val pm = getSystemService(android.os.PowerManager::class.java)
        if (pm?.isIgnoringBatteryOptimizations(packageName) == true) return
        runtime.markBatteryHintShown()
        android.app.AlertDialog.Builder(this)
            .setTitle("Playback was stopped by the system")
            .setMessage("Android ended Vela while it was playing. Letting Vela ignore battery optimisation usually keeps background playback alive. Some phones also have their own battery manager with an 'auto-start' or 'background activity' switch for apps.")
            .setPositiveButton("Open battery settings") { _, _ -> runCatching { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
            .setNegativeButton("Not now", null).show()
    }

    /** Many phones keep an app at 60 Hz unless it asks: pick the display's highest-rate mode for the current resolution. */
    private fun requestHighRefreshRate() {
        try {
            val display = if (android.os.Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val current = display?.mode ?: return
            val best = display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate } ?: return
            window.attributes = window.attributes.also {
                it.preferredDisplayModeId = best.modeId
                if (android.os.Build.VERSION.SDK_INT < 31) it.preferredRefreshRate = best.refreshRate
            }
        } catch (_: Throwable) { /* a hint only */ }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.greenaltambe.vela.ui.platform.configureImageLoader(applicationContext) { runtime.incognito.on }
        requestHighRefreshRate()
        // The data layer (database, accounts/Keystore, extractor tiers, modules) is built lazily; start building it off the main thread now so the first
        // composition, which needs all of it, mostly finds it ready. The lazies are synchronized, so nothing is built twice.
        Thread {
            runCatching { runtime.database; runtime.accounts; runtime.modules; runtime.chain }
        }.apply { name = "vela-warmup"; start() }
        explainBatteryOptimisationOnce()
        val buttons = IntentFilter(ACTION_PIP_TOGGLE).apply { addAction(ACTION_PIP_BACKGROUND) }
        ContextCompat.registerReceiver(this, pipButtons, buttons, ContextCompat.RECEIVER_NOT_EXPORTED)

        runtime.onSystemNext = systemNext
        val again = kept.used
        kept.used = true
        // The Shorts feed asks through the activity that is gone; the page makes a new one and keeps its list and its place.
        if (again) navigator.shortsFeed.feed = null
        else if (!runtime.incognito.on) savedInstanceState?.getString(PAGES)?.let(navigator::restorePages)
        if (savedInstanceState == null) openLinkFrom(intent)

        // Keeps the PiP window's actions in step, and (API 31+) lets the system enter PiP on its own when the user leaves.
        // After the first frame (idle main thread): this builds ExoPlayer and the playback session, which the first screen does not need.
        android.os.Looper.myQueue().addIdleHandler {
            scope.launch {
                combine(runtime.switching.state, runtime.session.state) { player, session -> player.status to session }.collect { (status, session) ->
                    val hasVideo = (session as? SessionState.Ready)?.plan?.videoHeight != null
                    updatePipParams()
                    // The screen stays on while a video plays (not for audio-only, not paused); the flag is cleared again so it can sleep.
                    if (status == PlaybackStatus.PLAYING && hasVideo) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            false
        }

        historyOnStart
        syncAuto
        services.onNewUploads = { videos -> if (runtime.settings.resolve(com.greenaltambe.vela.core.settings.Settings.notifySystem)) com.greenaltambe.vela.playback.UploadNotifier.show(applicationContext, videos) }
        setContent {
            val incognito = runtime.incognito.on
            androidx.compose.runtime.SideEffect { hideFromRecents(incognito) }
            // Material You: the colours the system makes from the wallpaper. A new wallpaper recreates the activity, and with it these.
            val dynamic = androidx.compose.runtime.remember { com.greenaltambe.vela.ui.theme.systemColors(this) }
            CompositionLocalProvider(com.greenaltambe.vela.ui.theme.LocalDynamicColors provides dynamic, com.greenaltambe.vela.ui.theme.LocalSystemReducedMotion provides systemReducedMotion, LocalInPictureInPicture provides inPip, LocalWindowControls provides windowControls, com.greenaltambe.vela.ui.platform.LocalPlayerLevels provides playerLevels, com.greenaltambe.vela.ui.platform.LocalShare provides { title, url ->
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, title)
                    putExtra(android.content.Intent.EXTRA_TEXT, if (title.isBlank()) url else "$title\n$url")
                }
                runCatching { startActivity(android.content.Intent.createChooser(send, null)) }
            }) { NoLearningKeyboard(incognito) { App(services, navigator, startupAnimation = !again, homeFeed = kept.homeFeed) } }
        }
    }

    private val kept by viewModels<KeptPages>()
    private val navigator get() = kept.navigator

    /** Held by the system, and only until the app is closed: never in the settings, so not in sync or backups either. Nothing is kept in incognito. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!runtime.incognito.on) navigator.savePages()?.let { outState.putString(PAGES, it) }
    }

    /** "Next" in the notification, on the lock screen and in other apps' media controls. */
    private val systemNext: suspend () -> Unit = { services.skipToNext(navigator) }

    /** A YouTube address from "Open with" (VIEW) or a shared message (SEND) opens in the app, in incognito when shared to that entry. */
    private fun openLinkFrom(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        } ?: return
        // At a start the shell has not said yet whether Shorts have their player.
        navigator.shortsInPlayer = runtime.settings.shortsEnabled()
        if (intent?.asksForIncognito() == true) navigator.openSharedInIncognito(runtime.incognito, text) else navigator.openYoutubeLink(text)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLinkFrom(intent)
    }

    override fun onDestroy() {
        stopOrientationLock()
        unregisterReceiver(pipButtons)
        if (runtime.onSystemNext === systemNext) runtime.onSystemNext = null
        scope.cancel()
        super.onDestroy()
    }

    /** Android's "Remove animations" (Accessibility), read again whenever the app comes back: it may have been changed meanwhile. */
    private var systemReducedMotion by androidx.compose.runtime.mutableStateOf(false)

    override fun onStart() {
        super.onStart()
        systemReducedMotion = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        runtime.appVisible = true
        if (listeningInBackground) { listeningInBackground = false; updatePipParams() }
        // Back after a long while with incognito still on and nothing playing: the app asks whether to stay in it (it never switches by itself).
        runtime.incognito.returned(System.currentTimeMillis()) { runtime.switching.state.value.status == PlaybackStatus.PLAYING }
        val token = SessionToken(this, ComponentName(this, VelaPlaybackService::class.java))
        mediaController = MediaController.Builder(this, token).buildAsync()
    }

    override fun onStop() {
        runtime.appVisible = false
        runtime.incognito.leftApp(System.currentTimeMillis())
        // Leaving the app: publish what changed (a short wait lets a burst of edits become one sync).
        services.syncService.nudge(CoroutineScope(SupervisorJob() + Dispatchers.IO), 2_000)
        mediaController?.let(MediaController::releaseFuture)
        mediaController = null
        super.onStop()
    }

    /** Before API 31 there is no auto-enter: leaving with a video playing enters PiP here. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S && videoIsPlaying()) {
            runCatching { enterPictureInPictureMode(pipParams(playing = true, hasVideo = true)) }
        }
    }

    private fun applyFullscreen(on: Boolean, byUser: Boolean = false) {
        if (fullscreen == on) return
        fullscreen = on
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            stopOrientationLock()
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            // A brightness set by swiping belongs to watching in fullscreen: hand the screen back to the system setting.
            window.attributes = window.attributes.also { it.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
            // Leaving fullscreen with a button or a swipe means "back to the video page": turn upright even though the phone is still held sideways, and
            // hand rotation back to the sensor once it is held upright (otherwise the sideways phone would turn the page straight back to landscape).
            // Turning the phone upright by hand is the other way out of fullscreen and needs no lock.
            if (byUser) lockPortraitUntilUpright() else requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private var orientationLock: android.view.OrientationEventListener? = null

    private fun lockPortraitUntilUpright() {
        stopOrientationLock()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val listener = object : android.view.OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val upright = orientation <= 25 || orientation >= 335 || orientation in 155..205
                if (upright) { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; stopOrientationLock() }
            }
        }
        if (listener.canDetectOrientation()) { orientationLock = listener; listener.enable() } else requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun stopOrientationLock() { orientationLock?.disable(); orientationLock = null }

    /** Turning the phone sideways while a video plays enters fullscreen; turning it upright leaves it. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE && videoIsPlaying()) applyFullscreen(true)
        else if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT && fullscreen) applyFullscreen(false)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        // The icon theme may have changed since the actions were last made.
        if (isInPictureInPictureMode) updatePipParams()
    }

    private fun videoIsPlaying(): Boolean =
        runtime.controller.state.value.status == PlaybackStatus.PLAYING &&
            (runtime.session.state.value as? SessionState.Ready)?.plan?.videoHeight != null

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val hasVideo = (runtime.session.state.value as? SessionState.Ready)?.plan?.videoHeight != null
        setPictureInPictureParams(pipParams(runtime.switching.state.value.status == PlaybackStatus.PLAYING, hasVideo))
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipParams(playing: Boolean, hasVideo: Boolean): PictureInPictureParams {
        val toggle = pipAction(
            ACTION_PIP_TOGGLE, Icon.createWithResource(this, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play),
            if (playing) "Pause" else "Play",
        )
        val icons = DefaultAppearanceSource.resolve(runtime.settings).icons
        val background = pipAction(ACTION_PIP_BACKGROUND, Icon.createWithBitmap(iconBitmap(icons.shape(IconSlot.AUDIO_TRACK), resources.displayMetrics.density)), "Play in background")
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(toggle, background))
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(hasVideo && playing && !listeningInBackground) }
            .build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun pipAction(broadcast: String, icon: Icon, title: String) = RemoteAction(
        icon, title, title,
        PendingIntent.getBroadcast(this, 0, Intent(broadcast).setPackage(packageName), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
    )

    /** Asked once, when the first video starts rather than at launch; denial only hides the notification. */
    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || askedForNotifications) return
        askedForNotifications = true
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private companion object {
        const val ACTION_PIP_TOGGLE = "com.greenaltambe.vela.PIP_TOGGLE"
        const val ACTION_PIP_BACKGROUND = "com.greenaltambe.vela.PIP_BACKGROUND"
    }
}
