package com.greenaltambe.vela.ui

import com.greenaltambe.vela.ui.nav.holdsClicks
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.tappableElement
import com.greenaltambe.vela.ui.nav.MiniPlayerSlotSpacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.MaterialTheme
import com.greenaltambe.vela.ui.theme.LocalMotion
import kotlinx.coroutines.launch
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import com.greenaltambe.vela.ui.components.navEntries
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.openTab
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.ui.screens.playlistFilter
import com.greenaltambe.vela.ui.screens.ProfileButton
import com.greenaltambe.vela.ui.screens.ProfileMenu
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import com.greenaltambe.vela.ui.nav.drawsUnderBar
import com.greenaltambe.vela.ui.nav.recordsBackdrop
import com.greenaltambe.vela.ui.nav.frostedArea
import androidx.compose.foundation.background
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.nav.NavAction
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.vela.ui.components.trackSheetAnchor
import com.greenaltambe.vela.ui.components.VelaTopBar
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.LocalWindowWidthDp
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.layout.windowSizeClassFor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.topLevel
import com.greenaltambe.vela.ui.platform.LocalInPictureInPicture
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.player.ShortcutAction
import com.greenaltambe.vela.ui.player.applyShortcut
import com.greenaltambe.vela.ui.player.digitSeekTenth
import com.greenaltambe.vela.ui.player.seekToTenth
import com.greenaltambe.vela.ui.player.shortcutFor
import com.greenaltambe.vela.ui.screens.AccountActivityScreen
import com.greenaltambe.vela.ui.screens.AccountBanner
import com.greenaltambe.vela.ui.screens.HealthStartEffect
import com.greenaltambe.vela.ui.screens.SessionCheckEffect
import com.greenaltambe.vela.ui.screens.ChannelScreen
import com.greenaltambe.vela.ui.screens.DownloadsScreen
import com.greenaltambe.vela.ui.screens.HistoryScreen
import com.greenaltambe.vela.ui.screens.HomeScreen
import com.greenaltambe.vela.ui.screens.LibraryScreen
import com.greenaltambe.vela.ui.screens.PlaylistScreen
import com.greenaltambe.vela.ui.screens.SearchScreen
import com.greenaltambe.vela.ui.screens.SubscriptionsScreen

/**
 * The frame around every screen. The window's real width picks the size class (provided to everything below): a bottom
 * bar on COMPACT, a side rail on MEDIUM and EXPANDED. Each screen gets a top bar with its title, search and an overflow
 * menu (the video page and the search view draw their own), the mini player docks above the nav while something plays
 * and its page is closed, and Back works on both platforms. System bars and cutouts are respected by the bars
 * themselves, so no screen below needs to think about insets.
 */
@Composable
fun AppShell(services: AppServices, navigator: Navigator = remember { Navigator() }, startupAnimation: Boolean = false, homeFeed: com.greenaltambe.vela.ui.screens.HomeFeedStore = remember { com.greenaltambe.vela.ui.screens.HomeFeedStore() }, onSplashDone: () -> Unit = {}) {
    var splashDone by remember { androidx.compose.runtime.mutableStateOf(!startupAnimation) }
    // Before anything below reads the page stack, so a hidden Home is never built (and never asks for its feed), also when a sync switches it off.
    val settingsNow by services.settings.revision.collectAsState()
    val homeHidden = remember(settingsNow) { !services.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.showHome) }
    remember(navigator, homeHidden) { navigator.homeHidden = homeHidden }
    // Every settings change raises an undo toast from here, over whatever page is open.
    val toasts = remember { com.greenaltambe.vela.ui.look.UndoToasts() }
    com.greenaltambe.vela.ui.look.UndoHost(toasts, Modifier.fillMaxSize(), showHost = false) { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        val accountScope = androidx.compose.runtime.rememberCoroutineScope()
        CompositionLocalProvider(com.greenaltambe.vela.ui.screens.LocalAccountScope provides accountScope) { IncognitoFrame(services, navigator, homeFeed) }
        // A waiting account change that had to be given up on is said, whatever page is open.
        val problem = services.actions?.problems?.collectAsState()?.value
        LaunchedEffect(problem) { if (problem != null) { toasts.show(problem); services.actions?.problemShown() } }
        services.updates?.let { updates ->
            LaunchedEffect(updates) { updates.checkOnStart() }
            if (splashDone && !LocalInPictureInPicture.current) UpdatePrompt(updates)
        }
        // The ship that sails while the first page loads: ready once Home has its videos (or Home is not the page the app opened on).
        if (!splashDone) com.greenaltambe.vela.ui.look.StartupSplash(isReady = { homeFeed.loadedAt != null || navigator.current != Route.Home }, onFinished = { splashDone = true; onSplashDone() })
        val rev by services.settings.revision.collectAsState()
        val on = remember(rev) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.debugFrameStats) }
        // 90 Hz phones: 11.1 ms is the frame budget; the report prints through the platform log.
        com.greenaltambe.vela.ui.debug.FrameStatsOverlay(on, budgetMs = 11.1, onReport = { println("VELA-FRAMES $it") }, modifier = Modifier.align(Alignment.TopEnd))
    } }
}

/**
 * Incognito around the shell. A host with its own way of showing it (desktop tabs) provides [LocalIncognitoHost]; without one the shell follows the
 * app-wide switch itself: the bar with Exit on every screen, the question on coming back, and "Open in incognito" turning the switch on.
 */
@Composable
private fun IncognitoFrame(services: AppServices, navigator: Navigator, homeFeed: com.greenaltambe.vela.ui.screens.HomeFeedStore) {
    val host = LocalIncognitoHost.current
    val switch = services.incognito
    val own = remember(services, navigator) {
        IncognitoActions(
            openLabel = "Open in incognito",
            openInIncognito = { v ->
                switch.set(true); navigator.clearQueue()
                // A Short stays in the Shorts player: that page is rebuilt by the switch and would take the one player back from a video page opened over it.
                if (v.isShort && navigator.shortsInPlayer) navigator.push(Route.ShortsPlayer(v, stayOnChannel = true)) else navigator.replaceWithVideo(v)
            },
            openNormally = { v -> switch.set(false); navigator.replaceWithVideo(v) },
        )
    }
    if (host == null) androidx.compose.runtime.DisposableEffect(switch, navigator, homeFeed) {
        val remove = switch.listen(incognitoPages(navigator, homeFeed))
        onDispose { remove() }
    }
    val on = switch.on
    androidx.compose.runtime.SideEffect { if (on) navigator.touchedIncognito = true }
    val window = LocalWindowControls.current
    val bar = host == null && on && window?.isFullscreen != true && !LocalInPictureInPicture.current
    CompositionLocalProvider(LocalIncognitoActions provides (host ?: own), LocalStatusBarTaken provides bar) {
        Column(Modifier.fillMaxSize()) {
            if (bar) IncognitoBar(onExit = { switch.set(false) })
            // The same box with or without the bar, so turning it on never rebuilds the app under it.
            Box(Modifier.weight(1f).fillMaxWidth().then(if (bar) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)) else Modifier)) {
                AppShellContent(services, navigator, homeFeed)
            }
        }
    }
    if (host == null && on && switch.askStay) StillIncognitoDialog(onStay = switch::stay, onExit = { switch.set(false) })
}

@Composable
private fun AppShellContent(services: AppServices, navigator: Navigator, homeFeed: com.greenaltambe.vela.ui.screens.HomeFeedStore) {
    val route = navigator.current
    val spacing = com.greenaltambe.vela.ui.theme.SpacingTokens()
    val window = LocalWindowControls.current
    val inPip = LocalInPictureInPicture.current
    val focus = remember { FocusRequester() }
    val tabPlayer = com.greenaltambe.vela.ui.nav.LocalTabPlayer.current
    // Desktop: this tab's own player (none until it first plays something); elsewhere the app's one.
    val host = tabPlayer?.host ?: services.player
    val playerState = host?.controllerState?.collectAsState()?.value

    // Digital wellbeing: this tab's player reports to the shared guard, which counts time where video plays (also in the background on Android, and
    // in incognito) and applies the break reminder, the daily Shorts limit and bedtime, each as strict as the viewer chose.
    val guard = services.wellbeing
    val inShorts = navigator.baseRoute.let { it == Route.Shorts || it is Route.ShortsPlayer }
    val currentHost by androidx.compose.runtime.rememberUpdatedState(host)
    val currentInShorts by androidx.compose.runtime.rememberUpdatedState(inShorts)
    androidx.compose.runtime.DisposableEffect(guard) {
        val off = guard.register {
            val h = currentHost
            com.greenaltambe.vela.wellbeing.PlayState(
                playing = h?.controllerState?.value?.status == PlaybackStatus.PLAYING, inShorts = currentInShorts, private = services.isPrivate,
                pause = { h?.session?.pause() },
                startSleepTimer = { m -> h?.session?.let { s -> if (s.sleepTimer.value == null) s.setSleepTimer(com.greenaltambe.vela.library.SleepTimerMode.After(kotlin.time.Duration.parse("${m}m"))) } },
            )
        }
        onDispose { off() }
    }
    LaunchedEffect(guard) { while (true) { kotlinx.coroutines.delay(1000); guard.tick() } }
    val hold by guard.hold.collectAsState()
    val dialogHaptics = com.greenaltambe.vela.ui.player.rememberPlayerHaptics()
    LaunchedEffect(hold?.kind, hold?.shown) { if (hold?.shown == true) dialogHaptics.perform(com.greenaltambe.vela.ui.player.HapticKind.HEAVY) }
    hold?.takeIf { it.shown }?.let { h -> WellbeingDialog(h, services, navigator, resume = { host?.session?.play() }) }

    // "Stop after videos in a row" held the next video back: ask. Back or a tap outside means "stop here", so the question is never a trap.
    navigator.heldBack?.let { held ->
        val bedtimeHeld = remember(held) { services.wellbeing.bedtimeNow() }
        LaunchedEffect(held) { dialogHaptics.perform(com.greenaltambe.vela.ui.player.HapticKind.HEAVY) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { navigator.dropHeldBack() },
            icon = { androidx.compose.material3.Icon(com.greenaltambe.vela.ui.theme.AppIcons.history, null) },
            title = { androidx.compose.material3.Text(if (bedtimeHeld) "It's bedtime" else if (held.inARow == 1) "That was the video you chose" else "${held.inARow} videos in a row") },
            text = { androidx.compose.material3.Text(if (bedtimeHeld) "At bedtime nothing plays by itself. Play the next one, or stop for now?" else "You asked Vela to stop here. Play the next one, or stop for now?") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { navigator.dropHeldBack() }, modifier = Modifier.testTag("stopAfter.stop")) { androidx.compose.material3.Text("Stop here") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { navigator.playHeldBack() }, modifier = Modifier.testTag("stopAfter.next")) { androidx.compose.material3.Text("Play next") } },
            modifier = Modifier.testTag("stopAfter.dialog"),
        )
    }

    val sheetState = com.greenaltambe.vela.ui.player.rememberPlayerSheetState(services, navigator)
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    // A video opened from a link has no title until the player looks it up: hand it to the mini player and the page when it arrives.
    val mediaNow = host?.session?.media?.collectAsState()?.value
    LaunchedEffect(mediaNow) { mediaNow?.let { sheetState.fillDetails(it.videoId, it.title, "", it.channelName, it.artworkUrl) } }
    // Taken off screen (a desktop tab switched away from) with the video page open: it comes back open, not shrunk to the mini player.
    androidx.compose.runtime.DisposableEffect(sheetState) { onDispose { navigator.sheetWasExpanded = sheetState.isExpanded } }
    val miniSlot = remember { com.greenaltambe.vela.ui.nav.MiniSlot() }
    androidx.compose.runtime.SideEffect { navigator.playerSheetState = sheetState }

    PlatformBackHandler(enabled = navigator.canGoBack) { navigator.back() }

    // The mini player survives the process being killed: remember what it shows, and bring it back (idle) on the next start. On desktop only one tab
    // (the first) does this, so tabs do not overwrite each other's snapshot; a tab that comes back to the front shows what its own player still plays.
    val persists = tabPlayer == null || tabPlayer.persistsNowPlaying
    var restored by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val playing = navigator.nowPlaying
        if (playing != null) {
            // This tab's page stack already has a video (the tab was switched away from and back): its player is still playing it.
            sheetState.adopt(playing, expanded = navigator.sheetWasExpanded)
        } else if (persists && !services.isPrivate) {
            com.greenaltambe.vela.ui.nav.NowPlayingSnapshot.decodeAll(services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.restoreNowPlaying))?.let { (video, picks) ->
                navigator.restore(video); tabPlayer?.ensure(); (tabPlayer?.host ?: services.player)?.session?.restoreOverrides(video.id, picks)
            }
        }
        restored = true
    }
    val picks = host?.session?.overrides?.collectAsState()?.value
    LaunchedEffect(navigator.nowPlaying, restored, picks) {
        if (!restored || !persists || services.isPrivate) return@LaunchedEffect
        runCatching { services.settings.set(com.greenaltambe.vela.core.settings.Settings.restoreNowPlaying, com.greenaltambe.vela.ui.nav.NowPlayingSnapshot.encode(navigator.nowPlaying, picks)) }
    }


    // Switching accounts: every observer that is not a plain read of the active repositories is told here (downloads list and schedule).
    LaunchedEffect(services.accounts.active.collectAsState().value.id) { services.downloads?.manager?.reload() }

    // Queue: when a video ends and others are queued, play the next one.
    LaunchedEffect(playerState?.status) {
        if (playerState?.status == PlaybackStatus.ENDED) {
            // "Delete after watching": a finished download is removed once it has played to the end.
            val finished = navigator.nowPlaying
            val downloads = services.downloads
            if (finished != null && downloads != null && !services.isPrivate && services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.downloadsDeleteAfterWatch)) {
                downloads.repo.completedFor(finished.id)?.let { downloads.manager.remove(it.id) }
            }
            // "Repeat" on: the same video again (no history entry, no queue step). Otherwise the queue's next, unless "Stop after videos in a row" holds it back.
            if (navigator.repeatOne && host != null) { host.session.seekTo(0); host.session.play() }
            else if (navigator.queue.isNotEmpty()) navigator.advanceByItself(services.wellbeing.inARowLimit()) { navigator.playNext() != null }
        }
    }
    // The search page's typing view keeps focus in its own field; the results page leaves it to the shell so "/" works there.
    // The desktop's search pill is a text field of the shell: while it holds the cursor the shell leaves the focus alone and "/" is a letter.
    var pillFocused by remember { mutableStateOf(false) }
    val pillFocus = remember { FocusRequester() }
    val pointerPlatform = com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
    val typingSearch = pillFocused || route.let { it is Route.Search && (it.query.isBlank() || it.edit) }
    // Shortcuts need the page to hold focus; a text field the user used earlier must not keep it after navigating.
    LaunchedEffect(route) { if (!typingSearch) runCatching { focus.requestFocus() } }
    var rootFocused by remember { mutableStateOf(true) }
    // The page itself (not a text field or a button inside it) holds the focus: only then is "/" a shortcut, so typing a slash in a field is never taken.
    var pageFocused by remember { mutableStateOf(true) }
    LaunchedEffect(rootFocused, route) { if (!rootFocused && !typingSearch) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() } } }

    val shellScope = androidx.compose.runtime.rememberCoroutineScope()
    val videoPageCache = navigator.videoPageCache
    val shortsFeed = navigator.shortsFeed
    val exploreStore = navigator.exploreStore
    val channelStore = navigator.channelStore
    val searchStore = navigator.searchStore
    val spaceHold = remember { SpaceHold() }
    // "Play all" on a long playlist goes on queueing its pages whatever page is open; run again after the shell comes back, it carries on.
    val playlistFill = navigator.playlistStore.fill
    val fillToasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    LaunchedEffect(playlistFill) {
        if (playlistFill == null) return@LaunchedEffect
        val stopped = playlistFill.run(navigator, services::playlistFilter)
        // Another "Play all" may have taken its place while the last page was on its way.
        if (navigator.playlistStore.fill === playlistFill) navigator.playlistStore.fill = null
        stopped?.let { fillToasts.show(it) }
    }
    val refreshHandle = remember { com.greenaltambe.vela.ui.components.RefreshHandle() }
    // The search pill and "/": the typing view, with the current query in the field when a results page is open.
    val openSearch = {
        if (pointerPlatform) runCatching { pillFocus.requestFocus() }
        else navigator.push(Route.Search((route as? Route.Search)?.query.orEmpty(), edit = route is Route.Search))
    }
    // "/" opens the search page (as on YouTube's site), from anywhere but its typing view.
    val slashSearch: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { e ->
        (e.type == KeyEventType.KeyDown && e.key == androidx.compose.ui.input.key.Key.Slash && !e.isCtrlPressed && !e.isAltPressed && !e.isMetaPressed && !e.isShiftPressed && !typingSearch)
            .also { if (it) openSearch() }
    }
    val onKey: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = onKey@{ e ->
        // Space: a tap toggles play, holding it plays fast until it is released (the speed is a playback setting). X11 reports a held key as release+press pairs,
        // so a release only counts when no press follows within a moment.
        // The playback keys belong to the video page; with the mini player (or PiP) showing, other pages keep Space and the letters for themselves.
        if (e.key == androidx.compose.ui.input.key.Key.Spacebar && host != null && navigator.nowPlaying != null && (route is Route.Video || sheetState.isExpanded)) {
            when (e.type) {
                KeyEventType.KeyDown -> if (spaceHold.release != null) { spaceHold.release?.cancel(); spaceHold.release = null }
                    else if (spaceHold.job == null) spaceHold.job = shellScope.launch {
                        kotlinx.coroutines.delay(400)
                        spaceHold.fast = true
                        host.session.holdSpeed(services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.holdSpeed))
                    }
                KeyEventType.KeyUp -> if (spaceHold.job != null && spaceHold.release == null) spaceHold.release = shellScope.launch {
                    kotlinx.coroutines.delay(90)
                    spaceHold.job?.cancel(); spaceHold.job = null; spaceHold.release = null
                    if (spaceHold.fast) { spaceHold.fast = false; host.session.holdSpeed(null) }
                    else applyShortcut(ShortcutAction.TogglePlay, host.session, host.controllerState.value) { window?.toggleFullscreen() }
                }
            }
            return@onKey true
        }
        if (e.type != KeyEventType.KeyDown) return@onKey false
        // Ctrl+R: refresh the page that is showing (desktop has no pull to refresh).
        if (e.key == androidx.compose.ui.input.key.Key.R && (e.isCtrlPressed || e.isMetaPressed)) {
            // The video page over another page is the one to refresh; otherwise the page's own refresh, else it is rebuilt and fetches again.
            val own = if (route is Route.Video || sheetState.isExpanded) null else refreshHandle.action
            if (own != null) own() else navigator.refreshPage()
            return@onKey true
        }
        val ctrl = (e.isCtrlPressed || e.isMetaPressed) && !e.isAltPressed && !e.isShiftPressed
        // Ctrl+M: the video goes to the mini player, and from the mini player back to the video page. From fullscreen it leaves fullscreen and minimises in one go;
        // the next Ctrl+M opens the video page (not fullscreen).
        if (e.key == androidx.compose.ui.input.key.Key.M && ctrl) {
            if (navigator.nowPlaying == null) return@onKey false
            val wasFullscreen = window?.isFullscreen == true
            if (wasFullscreen) window?.toggleFullscreen()
            if (wasFullscreen || route is Route.Video || sheetState.isExpanded) sheetState.collapse() else navigator.expandNowPlaying()
            return@onKey true
        }
        // Ctrl+X: close the video (playing or paused, in the mini player or on the video page): leaves fullscreen and the page, stops it, with an Undo.
        if (e.key == androidx.compose.ui.input.key.Key.X && ctrl) {
            if (navigator.nowPlaying == null) return@onKey false
            if (window?.isFullscreen == true) window.toggleFullscreen()
            sheetState.dismiss { closed -> toasts.show("Player closed") { sheetState.reopen(closed) } }
            return@onKey true
        }
        // Ctrl+H: History (a playing video goes to the mini player).
        if (e.key == androidx.compose.ui.input.key.Key.H && ctrl) {
            if (window?.isFullscreen == true) window.toggleFullscreen()
            navigator.selectTab(Route.Library); navigator.push(Route.History)
            return@onKey true
        }
        // Ctrl+1-9: the nth item of the navigation bar as the viewer set it up (Shorts missing when hidden, and so on). Going to a page minimises a playing video.
        // (Plain 1-9 stay the video's jump-to-a-tenth keys.)
        if (ctrl) {
            val n = listOf(androidx.compose.ui.input.key.Key.One, androidx.compose.ui.input.key.Key.Two, androidx.compose.ui.input.key.Key.Three, androidx.compose.ui.input.key.Key.Four, androidx.compose.ui.input.key.Key.Five,
                androidx.compose.ui.input.key.Key.Six, androidx.compose.ui.input.key.Key.Seven, androidx.compose.ui.input.key.Key.Eight, androidx.compose.ui.input.key.Key.Nine).indexOf(e.key)
            val tab = if (n >= 0) com.greenaltambe.vela.ui.nav.NavConfig.of(services.settings).tabs.getOrNull(n) else null
            if (tab != null) {
                if (window?.isFullscreen == true) window.toggleFullscreen()
                navigator.openTab(tab)
                return@onKey true
            }
        }
        if (e.key == androidx.compose.ui.input.key.Key.Escape || (e.key == androidx.compose.ui.input.key.Key.DirectionLeft && e.isAltPressed)) {
            if (window?.isFullscreen == true) { window.toggleFullscreen(); return@onKey true }
            if (sheetState.isExpanded) { sheetState.collapse(); return@onKey true }
            return@onKey navigator.back()
        }
        // 0-9: jump to that tenth of the video (YouTube's own shortcut), on the video page only and never with a modifier held. Ctrl+1-9 go to the navigation bar (above).
        if (!e.isShiftPressed && !e.isCtrlPressed && !e.isAltPressed && !e.isMetaPressed) digitSeekTenth(e.key)?.let { tenth ->
            if (host == null || navigator.nowPlaying == null || (!sheetState.isExpanded && route !is Route.Video)) return@onKey false
            seekToTenth(tenth, host.session, host.controllerState.value)
            return@onKey true
        }
        // The video keys are plain keys: Ctrl+K, Ctrl+F, Ctrl+Left, Alt+... belong to the app, the window or the system, never to the player.
        if (e.isCtrlPressed || e.isAltPressed || e.isMetaPressed) return@onKey false
        val action = shortcutFor(e.key, e.isShiftPressed)
        if (host == null || action == null || navigator.nowPlaying == null || (!sheetState.isExpanded && route !is Route.Video)) return@onKey false
        applyShortcut(action, host.session, host.controllerState.value, toggleWide = { if (window?.isFullscreen != true) navigator.wideVideo = !navigator.wideVideo }) { window?.toggleFullscreen() }
        true
    }
    androidx.compose.runtime.SideEffect { navigator.keyHandler = { e -> slashSearch(e) || onKey(e) } }
    androidx.compose.runtime.DisposableEffect(navigator) { onDispose { navigator.keyHandler = null } }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // When the focused control goes away (the player's buttons fade out after a click) nothing holds focus and the keys would stop: the page takes it back.
            .onFocusChanged { rootFocused = it.hasFocus; pageFocused = it.isFocused }
            .focusRequester(focus)
            .trackSheetAnchor()
            .focusable()
            // On the video page the keys are taken before a focused button can use them (Space would press the button the mouse last clicked). Elsewhere onKeyEvent
            // (not preview): a focused text field takes its own keys first, so typing never triggers a shortcut.
            // A page with keys of its own (the Shorts player) takes them first, also before a focused button (Space would press it).
            .onPreviewKeyEvent { if (route is Route.Video || sheetState.isExpanded) (slashSearch(it) || onKey(it)) else navigator.pageKeys?.invoke(it) == true }
            .onKeyEvent { (pageFocused && slashSearch(it)) || onKey(it) },
    ) {
        val revision by services.settings.revision.collectAsState()
        val nav = remember(revision) { NavConfig.of(services.settings) }
        val regionCode = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.contentRegion).trim().ifEmpty { "US" } }
        var profileOpen by remember { mutableStateOf(false) }
        val sizeClass = windowSizeClassFor(maxWidth.value, spacing)
        val rail = sizeClass != WindowSizeClass.COMPACT
        val fullscreenVideo = (window?.isFullscreen == true || inPip) && (route is Route.Video || sheetState.isExpanded)
        // Everything but the video page itself follows the screen under it (see Navigator.baseRoute).
        val uiRoute = navigator.baseRoute
        // The Shorts player replaces whatever the mini player was showing; leaving it docked there looked wrong and expanded a video that was no longer loaded.
        val shortsUi = uiRoute == Route.Shorts || uiRoute is Route.ShortsPlayer
        LaunchedEffect(shortsUi) { if (shortsUi && sheetState.isVisible) sheetState.releaseForShorts() }
        val chrome = !fullscreenVideo
        val scrollChrome = remember { com.greenaltambe.vela.ui.nav.ScrollChrome() }
        // A new page starts with its chrome showing.
        LaunchedEffect(uiRoute) { scrollChrome.show() }
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        val lifecycleState by lifecycle.currentStateFlow.collectAsState()
        CompositionLocalProvider(
            LocalWindowSize provides sizeClass, LocalWindowWidthDp provides maxWidth.value,
            com.greenaltambe.vela.ui.layout.LocalPhoneSideways provides (rail && maxHeight.value < com.greenaltambe.vela.ui.layout.SHORT_WINDOW_DP && !com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer),
            com.greenaltambe.vela.ui.nav.LocalNavigator provides navigator,
            com.greenaltambe.vela.ui.nav.LocalScrollChrome provides scrollChrome,
            // Looping animations (shimmer) stop while the app is not on screen.
            com.greenaltambe.vela.ui.look.LocalAnimationsActive provides lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
            com.greenaltambe.vela.ui.screens.LocalHomeFeed provides homeFeed,
            com.greenaltambe.vela.ui.screens.LocalVideoPageCache provides videoPageCache,
            com.greenaltambe.vela.ui.screens.LocalShortsFeed provides shortsFeed,
            com.greenaltambe.vela.ui.screens.LocalSearchStore provides searchStore,
            com.greenaltambe.vela.ui.screens.LocalChannelStore provides channelStore,
            com.greenaltambe.vela.ui.screens.LocalPlaylistStore provides navigator.playlistStore,
            com.greenaltambe.vela.ui.screens.LocalExploreStore provides exploreStore,
            com.greenaltambe.vela.ui.platform.LocalTextFetcher provides { url -> com.greenaltambe.vela.ui.platform.OfflineSubtitles.get(url) ?: (services.modules.client.get(url, ttl = kotlin.time.Duration.parse("6h")) as? com.greenaltambe.vela.core.http.ApiResult.Ok)?.body },
        ) {
            androidx.compose.runtime.SideEffect { navigator.shortsInPlayer = services.settings.shortsEnabled() }
            val notifRevision by services.notificationsRevision.collectAsState()
            val notifUnread = com.greenaltambe.vela.ui.screens.rememberAsync(notifRevision, services.activeId, keepWhileLoading = true, first = { false }, compute = { services.notifications.unreadCount() > 0 })
            // Desktop: one top bar over everything (mark, search, bell, profile) and the side bar under it, like a website; the pages' own bars sit below.
            val desktopBar = rail && com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
            val shellBarRoute = uiRoute != Route.Shorts && uiRoute !is Route.ShortsPlayer && uiRoute !is Route.Video && uiRoute !is Route.Search && uiRoute != Route.Settings && uiRoute !is Route.Channel && uiRoute != Route.Accounts && uiRoute != Route.AccountActivity && uiRoute != Route.Health && uiRoute != Route.Backup && uiRoute != Route.Sync && uiRoute != Route.DownloadRules && uiRoute != Route.Blocklist && uiRoute != Route.WatchStats && uiRoute != Route.Customize && uiRoute != Route.Notifications && uiRoute != Route.History && uiRoute != Route.Downloads && uiRoute != Route.ManageSubscriptions && uiRoute !is Route.Playlist && uiRoute !is Route.CustomizePage && uiRoute !is Route.SettingsPage
            // Explore is where looking for something starts, so choosing it again goes on to the search. On a phone it is the page of the Search button.
            val searchIsExplore = nav.exploreInSearch && !rail
            val openTab: (com.greenaltambe.vela.core.settings.NavTab) -> Unit = { tab ->
                val explore = tab == com.greenaltambe.vela.core.settings.NavTab.EXPLORE || (searchIsExplore && tab == com.greenaltambe.vela.core.settings.NavTab.SEARCH)
                when {
                    explore && navigator.current == Route.Explore && !sheetState.isExpanded -> navigator.push(Route.Search())
                    explore -> navigator.selectTab(Route.Explore)
                    else -> navigator.openTab(tab)
                }
            }
            // Beside the open video the side bar folds by itself, which leaves the setting alone; its button opens it there until the video is closed or minimised.
            val sideways = com.greenaltambe.vela.ui.layout.LocalPhoneSideways.current
            var openBesideVideo by remember { mutableStateOf(false) }
            LaunchedEffect(sheetState.isExpanded) { if (!sheetState.isExpanded) openBesideVideo = false }
            val videoFolds = rail && !sideways && !nav.railCollapsed && !openBesideVideo
            val barFolded = nav.railCollapsed || sideways || (videoFolds && sheetState.isExpanded)
            val toggleSideBar: () -> Unit = {
                if (sheetState.isExpanded && !nav.railCollapsed) openBesideVideo = !openBesideVideo
                else { if (sheetState.isExpanded) openBesideVideo = true; services.settings.set(com.greenaltambe.vela.core.settings.LookSettings.railCollapsed, !nav.railCollapsed) }
            }
            // The page behind see-through bars is shown blurred where the platform can (Android 12+, desktop); elsewhere the bars are just more opaque.
            val blurOk = remember { com.greenaltambe.vela.ui.platform.backdropBlurSupported() }
            val backdrop = com.greenaltambe.vela.ui.nav.rememberBarBackdrop()
            // With translucent bars the desktop's bar is laid over the window's top edge, and a page that has no header of its own runs under it.
            val underDesktopBar = chrome && desktopBar && nav.translucentBar
            val desktopTop: @Composable (Boolean) -> Unit = { clear ->
                com.greenaltambe.vela.ui.components.DesktopTopBar(
                    onToggleSideBar = { toggleSideBar() }, onHome = { navigator.selectTab(Route.Home) },
                    onBack = if (shellBarRoute && navigator.baseCanGoBack) ({ navigator.back() }) else null,
                    showSearch = !(uiRoute is Route.Search && (uiRoute.query.isBlank() || uiRoute.edit) && !pointerPlatform), searchText = (uiRoute as? Route.Search)?.query.orEmpty(), onSearch = { openSearch() },
                    unread = notifUnread, onNotifications = { navigator.push(Route.Notifications) },
                    profile = { ProfileButton(services) { profileOpen = true } },
                    region = regionCode,
                    translucent = clear,
                    searchPill = { m ->
                        com.greenaltambe.vela.ui.components.DesktopSearchPill(
                            text = (uiRoute as? Route.Search)?.query.orEmpty(), focusRequester = pillFocus, onFocusChange = { pillFocused = it },
                            recent = { if (services.isPrivate) emptyList() else services.searchHistory.recent() },
                            suggest = { q -> (services.extractor.suggestions(q) as? com.greenaltambe.vela.extractor.ExtractorResult.Success)?.value.orEmpty() },
                            onSubmit = { q -> if (!navigator.openYoutubeLink(q)) { if (uiRoute is Route.Search) navigator.replace(Route.Search(q)) else navigator.push(Route.Search(q)) } },
                            onRemoveRecent = { services.searchHistory.remove(it) },
                            onClearRecent = { services.syncService.markIntentionalDelete(); services.searchHistory.clear() },
                            modifier = m,
                        )
                    },
                )
            }
            val barCover = remember { com.greenaltambe.vela.ui.nav.BarCover() }
            // Shorts and their bar are dark on a phone, whatever the theme is; held sideways they have the whole screen.
            val inShorts = uiRoute == Route.Shorts || uiRoute is Route.ShortsPlayer
            val darkShorts = inShorts && (!rail || sideways)
            val sideBarShown = chrome && rail && !(inShorts && sideways)
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().then(if (darkShorts) Modifier.background(com.greenaltambe.vela.ui.theme.ExtraColors.mediaBackground) else Modifier)) {
            Column(Modifier.fillMaxSize()) {
            if (chrome && desktopBar && !underDesktopBar) desktopTop(false)
            Row(Modifier.weight(1f).fillMaxWidth().then(if (chrome) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) else Modifier)) {
                if (sideBarShown) {
                    // A phone turned sideways is short and narrow: it has the folded bar only.
                    val folded = barFolded
                    val barDensity = androidx.compose.ui.platform.LocalDensity.current
                    val barStyle = com.greenaltambe.vela.ui.theme.VelaTheme.styles.sideBar
                    var openWidth by remember { mutableStateOf(barStyle.width) }
                    // While it is folded for the video it keeps the room of the open bar, so the page under the video is not laid out again.
                    val reserved = folded && videoFolds
                    androidx.compose.runtime.SideEffect { miniSlot.reclaimed = if (videoFolds) with(barDensity) { (openWidth - barStyle.foldedWidth).toPx() }.coerceAtLeast(0f) else 0f }
                    val links = if (nav.sideLibrary && !folded) com.greenaltambe.vela.ui.nav.rememberSideLinks(services, navigator, uiRoute) else emptyList()
                    androidx.compose.foundation.layout.Box(if (reserved) Modifier.width(openWidth) else Modifier.onSizeChanged { if (!folded) openWidth = with(barDensity) { it.width.toDp() } }) { com.greenaltambe.vela.ui.designsystem.VelaSideBar(
                        navEntries(nav.tabs), nav.selected(uiRoute).takeIf { links.none { l -> l.selected } }, folded, onSelect = openTab, showLabels = nav.showLabels, animateIcons = nav.animateIcons, library = links,
                        footer = com.greenaltambe.vela.ui.designsystem.SideBarLink("settings", "Settings", com.greenaltambe.vela.ui.theme.AppIcons.settings, uiRoute.isSettingsPaneRoute()) { if (uiRoute.isSettingsPaneRoute()) navigator.push(uiRoute) else navigator.push(Route.Settings) },
                        // On a desktop the button is in the bar above.
                        onToggle = if (desktopBar || sideways) null else toggleSideBar,
                        modifier = Modifier.padding(top = if (underDesktopBar) com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.height else 0.dp),
                    ) }
                }
                // A page that does not run under the desktop's bar starts below it.
                Column(Modifier.weight(1f).fillMaxHeight().padding(top = if (underDesktopBar && !shellBarRoute) com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.height else 0.dp)) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val topBarShown = chrome && !desktopBar && shellBarRoute
                    val barShown = chrome && uiRoute !is Route.ShortsPlayer && !rail
                    // See-through bars: the page runs underneath and the bars are laid over its edges. Top and bottom are independent (a wide window without a bottom bar still has a top bar).
                    val overlayTop = nav.translucentBar && (topBarShown || (underDesktopBar && shellBarRoute))
                    val floatingMini = com.greenaltambe.vela.ui.player.rememberFloatingMini(services)
                    val miniDocked = chrome && sheetState.isVisible && !floatingMini
                    // A see-through bar and a floating one lie over the page, and so does the mini player's card. A solid bar has the page end above it.
                    val overlayBar = barShown && (nav.translucentBar || nav.floatingBar)
                    val overlayBottom = overlayBar || miniDocked
                    // What a page hangs under the top bar (Home's chip strip) is shown inside the same frosted top area, so the two are one surface.
                    val topExtras = remember(overlayTop) { com.greenaltambe.vela.ui.nav.TopExtras(overlayTop) }
                    var topChrome by remember { mutableStateOf(0.dp) }
                    var bottomChrome by remember { mutableStateOf(0.dp) }
                    val hiddenByScroll = nav.hideBarOnScroll && scrollChrome.hidden
                    // Everything above the page: the top bar, the profile menu, the banners.
                    val topArea: @Composable (Boolean) -> Unit = { frosted ->
                        if (topBarShown) {
                            VelaTopBar(
                                if (searchIsExplore && uiRoute == Route.Explore) "Search" else routeTitle(uiRoute), onBack = if (navigator.baseCanGoBack) ({ navigator.back() }) else null,
                                onSearch = if (barShown && nav.detached == com.greenaltambe.vela.core.settings.NavTab.SEARCH) null else ({ navigator.push(Route.Search()) }),
                                onNotifications = ({ navigator.push(Route.Notifications) }), unread = notifUnread,
                                profile = { ProfileButton(services) { profileOpen = true } },
                                translucent = frosted,
                                region = regionCode.takeIf { uiRoute == Route.Home },
                            )
                        }
                        if (profileOpen) ProfileMenu(services, navigator) { profileOpen = false }
                        if (chrome) AccountBanner(services, navigator)
                        if (chrome) com.greenaltambe.vela.ui.screens.HealthBanner(services, navigator)
                        if (chrome) com.greenaltambe.vela.ui.screens.CaptchaBanner(services)
                    }
                    if (!overlayTop) topArea(false)
                    SessionCheckEffect(services)
                    HealthStartEffect(services)
                    // Keyed by the active account, so switching rebuilds every screen on the new account's data.
                    val activeAccount by services.accounts.active.collectAsState()
                    val pageContent: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
                        // The insets hold while the bar slides away on scroll, so the lists do not jump; pages the shell pads itself are padded here.
                        val bottomInset = if (overlayBottom) bottomChrome else 0.dp
                        val topInset = if (overlayTop) topChrome else 0.dp
                        val selfPadded = uiRoute.drawsUnderBar()
                        CompositionLocalProvider(
                            com.greenaltambe.vela.ui.components.LocalRefreshHandle provides refreshHandle,
                            com.greenaltambe.vela.ui.nav.LocalBarInset provides (if (selfPadded) bottomInset else 0.dp),
                            com.greenaltambe.vela.ui.nav.LocalTopBarInset provides (if (selfPadded) topInset else 0.dp),
                            com.greenaltambe.vela.ui.nav.LocalTopExtras provides topExtras,
                            com.greenaltambe.vela.ui.nav.LocalTranslucentBars provides nav.translucentBar,
                            com.greenaltambe.vela.ui.nav.LocalBarCover provides barCover,
                        ) {
                            androidx.compose.runtime.key(activeAccount.id, navigator.pageRefresh) {
                                AnimatedDestination(services, navigator, uiRoute, { nav.place(it, wide = rail) }, searchIsExplore, Modifier.fillMaxSize().padding(top = if (selfPadded) 0.dp else topInset, bottom = if (selfPadded) 0.dp else bottomInset))
                            }
                        }
                        // The undo snackbar sits in the page's own area, above the mini player and the bar.
                        if (!sheetState.isExpanded) com.greenaltambe.vela.ui.look.UndoSnackbarHost(com.greenaltambe.vela.ui.look.LocalUndoToasts.current, Modifier.align(Alignment.BottomCenter).padding(Spacing.sm).padding(bottom = maxOf(bottomInset, barCover.room)))
                    }
                    val bottomBar: @Composable () -> Unit = {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !hiddenByScroll && !barCover.covered,
                            enter = androidx.compose.animation.expandVertically(expandFrom = Alignment.Top) + androidx.compose.animation.slideInVertically { it / 2 } + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically(shrinkTowards = Alignment.Bottom) + androidx.compose.animation.slideOutVertically { it / 2 } + androidx.compose.animation.fadeOut(),
                        ) {
                            val bar: @Composable () -> Unit = { com.greenaltambe.vela.ui.designsystem.VelaBottomBar(
                                navEntries(nav.barTabs), nav.selectedInBottomBar(uiRoute), openTab, showLabels = nav.showLabels, animateIcons = nav.animateIcons,
                                floating = nav.floatingBar, detached = nav.detached?.let { navEntries(listOf(it)).single() },
                                translucent = nav.translucentBar, backdrop = if (blurOk) backdrop else null,
                                chosenAction = { if (uiRoute == Route.Explore) "Search" else null },
                                ground = if (darkShorts) com.greenaltambe.vela.ui.theme.ExtraColors.mediaBackground else com.greenaltambe.vela.ui.theme.VelaTheme.surfaces.page,
                            ) }
                            if (darkShorts) com.greenaltambe.vela.ui.theme.DarkTheme(bar) else bar()
                        }
                    }
                    // What lies over the bottom of the page: the mini player's room (it tells the player sheet where it is) and the bar, when that is not solid.
                    val bottomArea: @Composable () -> Unit = {
                        val card = com.greenaltambe.vela.ui.theme.VelaTheme.styles.miniBar
                        if (chrome && sheetState.isVisible) MiniPlayerSlotSpacer(miniSlot, floating = floatingMini)
                        // Where there is no bar, or it has slid away, the mini player keeps clear of the edge of the screen. The gap under the card is part of its room.
                        val rest = if (miniDocked) WindowInsets.tappableElement.asPaddingValues().calculateBottomPadding() + card.margin - card.gap else 0.dp
                        when {
                            overlayBar -> Box(Modifier.fillMaxWidth().heightIn(min = rest)) { bottomBar() }
                            barShown -> androidx.compose.animation.AnimatedVisibility(miniDocked && hiddenByScroll, enter = androidx.compose.animation.expandVertically(), exit = androidx.compose.animation.shrinkVertically()) { Spacer(Modifier.height(rest)) }
                            else -> Spacer(Modifier.height(rest))
                        }
                    }
                    if (overlayTop || overlayBottom) Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(scrollChrome.connection)) {
                        // Made anew when the bars become see-through or solid: see VelaBottomBar.
                        androidx.compose.runtime.key(nav.translucentBar) { Box(Modifier.fillMaxSize().then(if (blurOk && nav.translucentBar) Modifier.recordsBackdrop(backdrop) else Modifier)) { pageContent() } }
                        val cs = MaterialTheme.colorScheme
                        val frostSource = if (blurOk) backdrop else null
                        if (overlayTop) Column(
                            // As wide as the page: under the desktop's bar there may be nothing in it but room.
                            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                                .frostedArea(frostSource, cs.surface, edge = cs.outlineVariant.copy(alpha = 0.6f), edgeAtBottom = true)
                                .testTag("shell.top")
                                .holdsClicks()
                                // The room kept for the lists is not re-measured while the strip is slid away on scroll, so they do not jump.
                                .onSizeChanged { if (!topExtras.held) topChrome = with(density) { it.height.toDp() } },
                        ) {
                            // The desktop's bar is drawn over this room, so that it, what hangs under it and Home's chips are one blurred strip.
                            if (underDesktopBar) Spacer(Modifier.height(com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.height))
                            topArea(true); topExtras.content?.invoke()
                        }
                        if (overlayBottom) Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { if (!hiddenByScroll && !barCover.covered) bottomChrome = with(density) { it.height.toDp() } },
                        ) { bottomArea() }
                    } else {
                        Box(Modifier.weight(1f).fillMaxWidth().nestedScroll(scrollChrome.connection)) { pageContent() }
                    }
                    if (!overlayBottom) bottomArea()
                    if (barShown && !overlayBar) bottomBar()
                    if (chrome && rail && !miniDocked && !darkShorts) Spacer(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
                }
            }
            }
            if (underDesktopBar) desktopTop(true)
            }
            // Persistent video player sheet (seamless GPU-interpolated morphing between collapsed and expanded)
            com.greenaltambe.vela.ui.player.PlayerSheet(
                services = services,
                navigator = navigator,
                sheetState = sheetState,
                miniSlot = miniSlot,
                frosted = nav.translucentBar, backdrop = if (blurOk) backdrop else null,
                // The open video page starts under the desktop top bar, which stays on screen.
                modifier = Modifier.fillMaxSize().then(if (chrome && desktopBar) Modifier.padding(top = com.greenaltambe.vela.ui.theme.VelaTheme.styles.topBar.height) else Modifier),
            )
            // With the video page open it covers the page area, so the toast is drawn above it (it was hidden underneath).
            if (sheetState.isExpanded) com.greenaltambe.vela.ui.look.UndoSnackbarHost(
                com.greenaltambe.vela.ui.look.LocalUndoToasts.current,
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(Spacing.sm),
            )
        }
    }
}

fun routeTitle(route: Route): String = when (route) {
    Route.Home -> "Home"
    Route.Shorts, is Route.ShortsPlayer -> "Shorts"
    is Route.ChannelPlaylist -> route.title.ifBlank { "Playlist" }
    Route.Subscriptions -> "Subscriptions"
    Route.Library -> "Library"
    Route.Explore -> "Explore"
    Route.Settings -> "Settings"
    Route.Customize -> "Customize Vela"
    is Route.CustomizePage -> "Customize"
    is Route.SettingsPage -> "Settings"
    is Route.Channel -> route.name.ifBlank { "Channel" }
    is Route.ChannelLink -> "Channel"
    is Route.Playlist -> "Playlist"
    Route.History -> "History"
    Route.Notifications -> "Notifications"
    is Route.HomeShelf -> com.greenaltambe.vela.core.settings.HomeShelf.entries.firstOrNull { it.name == route.shelfId }?.label ?: "Home"
    Route.ManageSubscriptions -> "All channels"
    Route.Diagnostics -> "Diagnostics"
    Route.Accounts -> "Accounts"
    Route.AccountActivity -> "Account activity"
    Route.Health -> "Health"
    Route.Backup -> "Backup and restore"
    Route.Sync -> "Sync between devices"
    Route.Downloads -> "Downloads"
    Route.DownloadRules -> "Automatic downloads"
    Route.Blocklist -> "Blocked"
    Route.WatchStats -> "Watch statistics"
    is Route.Search -> "Search"
    is Route.Video -> ""
}

/**
 * The page, with the app's one navigation motion ([VelaMotion.pageTransition]) for every kind of page change: a tab, a pushed page, Back and the
 * search page all fade and slide the same way, towards a later tab or a pushed page, back for Back or an earlier tab; a replace (a new search,
 * a Settings page beside the list) only cross-fades. Moving between two videos is not animated here (the video layer above shows the next one).
 */
@Composable
private fun AnimatedDestination(services: AppServices, navigator: Navigator, route: Route, tabPlace: (Route) -> Int, searchIsExplore: Boolean, modifier: Modifier) {
    val m = LocalMotion.current
    val action = navigator.lastAction
    val maxShift = with(androidx.compose.ui.platform.LocalDensity.current) { VelaMotion.PAGE_SHIFT_MAX.roundToPx() }
    // In the two-pane Settings the panes animate themselves: the list on the left must not slide when another page opens, so the area is one destination.
    val settingsPanes = LocalWindowSize.current == WindowSizeClass.EXPANDED && route.isSettingsPaneRoute()
    androidx.compose.animation.AnimatedContent(
        targetState = if (settingsPanes) Route.Settings else route,
        modifier = modifier,
        transitionSpec = {
            // Within one tab, choosing it again goes back to its first page.
            VelaMotion.pageTransition(m, navDirection(action) { if (tabPlace(targetState) > tabPlace(initialState)) 1 else -1 }, maxShift)
        },
        label = "destination",
    ) { target ->
        // Tagged by the kind of page, so tests can find the page coming in and the one going out.
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().testTag("destination.${target::class.simpleName}")) {
            Destination(services, navigator, if (settingsPanes && target == Route.Settings) route else target, searchIsExplore, Modifier.fillMaxSize())
        }
    }
}

/** Which way a page change moves for [VelaMotion.pageTransition]: forward for a push, back for a pop, by [tabOrder] for a tab, none for a replace. */
internal inline fun navDirection(action: NavAction, tabOrder: () -> Int): Int = when (action) {
    NavAction.TAB -> tabOrder()
    NavAction.PUSH -> 1
    NavAction.POP -> -1
    NavAction.REPLACE -> 0
}

private fun Route.isSettingsPaneRoute() = this == Route.Settings || this is Route.SettingsPage || this == Route.Customize || this is Route.CustomizePage || this == Route.Accounts || this == Route.Backup || this == Route.Sync || this == Route.Health

@Composable
private fun Destination(services: AppServices, navigator: Navigator, route: Route, searchIsExplore: Boolean, modifier: Modifier) {
    when (route) {
        Route.Home -> HomeScreen(services, navigator, modifier)
        Route.Shorts -> com.greenaltambe.vela.ui.screens.ShortsScreen(services, navigator, modifier)
        is Route.ShortsPlayer -> com.greenaltambe.vela.ui.screens.ShortsScreen(services, navigator, modifier, start = route.video, following = route.following, stayOnChannel = route.stayOnChannel, fromYouTubeRow = route.fromYouTubeRow, from = route.from)
        Route.Subscriptions -> SubscriptionsScreen(services, navigator, modifier)
        Route.Library -> LibraryScreen(services, navigator, modifier)
        Route.Settings, Route.Customize, is Route.CustomizePage, is Route.SettingsPage, Route.Accounts, Route.Backup, Route.Sync, Route.Health -> com.greenaltambe.vela.ui.screens.SettingsPaneHost(services, navigator, route, modifier)
        Route.Explore -> com.greenaltambe.vela.ui.screens.ExploreScreen(services, navigator, modifier, onSearch = if (searchIsExplore) ({ navigator.push(Route.Search()) }) else null)
        is Route.Search -> SearchScreen(services, navigator, route.query, route.edit, modifier)
        is Route.Video -> Unit   // drawn by VideoLayer, above the screen
        is Route.ChannelPlaylist -> com.greenaltambe.vela.ui.screens.ChannelPlaylistScreen(services, navigator, route.id, modifier)
        is Route.Channel -> ChannelScreen(services, navigator, route.id, route.name, modifier, route.viaVideoId)
        is Route.ChannelLink -> com.greenaltambe.vela.ui.screens.ChannelLinkScreen(services, navigator, route, modifier)
        is Route.Playlist -> PlaylistScreen(services, navigator, route.id, modifier)
        Route.History -> HistoryScreen(services, navigator, modifier)
        Route.Notifications -> com.greenaltambe.vela.ui.screens.NotificationsScreen(services, navigator, modifier)
        is Route.HomeShelf -> com.greenaltambe.vela.ui.screens.HomeShelfScreen(services, navigator, route.shelfId, modifier)
        Route.ManageSubscriptions -> com.greenaltambe.vela.ui.screens.AllChannelsScreen(services, navigator, modifier)
        Route.Diagnostics -> DiagnosticsScreen(services.extractor, services.log, services.modules.log, services.downloads, modifier, faults = services.faults, exportLog = services.exportLog, rebuildCaches = services.rebuildCaches)
        Route.Downloads -> DownloadsScreen(services, navigator, modifier)
        Route.DownloadRules -> com.greenaltambe.vela.ui.screens.DownloadRulesScreen(services, navigator, modifier)
        Route.Blocklist -> com.greenaltambe.vela.ui.screens.BlocklistScreen(services, navigator, modifier)
        Route.WatchStats -> com.greenaltambe.vela.ui.screens.WatchStatsScreen(services, navigator, modifier)
        Route.AccountActivity -> AccountActivityScreen(services, navigator, modifier)
    }
}

/** The space bar's hold state: the pending "start fast playback" timer, and whether fast playback is on. */
private class SpaceHold { var job: kotlinx.coroutines.Job? = null; var release: kotlinx.coroutines.Job? = null; var fast = false }
