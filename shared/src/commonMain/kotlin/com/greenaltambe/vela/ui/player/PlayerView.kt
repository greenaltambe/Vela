package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.width
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.LocalMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.extractor.Chapter
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.SleepTimerMode
import com.greenaltambe.vela.library.SleepTimerPresets
import com.greenaltambe.vela.library.currentChapter
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.player.PlaybackStats
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerHost
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.player.videoIdOrNull
import com.greenaltambe.vela.ui.components.ScrubMarker
import com.greenaltambe.vela.ui.components.Scrubber
import com.greenaltambe.vela.ui.describe
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import kotlinx.coroutines.delay

/** A coloured span of the timeline in milliseconds (a SponsorBlock segment). */
data class SeekMarker(val startMs: Long, val endMs: Long, val color: Color)

/** The brief "+10 s" / "−10 s" badge a double-tap shows; [token] makes each tap a new one so the badge restarts its timer. */
private class SeekFlash(val forward: Boolean, val seconds: Int, val token: Int)

private const val HIDE_AFTER_MS = 3_000L

/**
 * The picture with its controls over it. Tap toggles the controls; they hide on their own three seconds after the
 * last touch while playing, and stay up while paused, buffering or failed. Speed, quality, sleep timer and stats are
 * menus, never rows. Everything shown is for [video]: while the session is on another video (or still resolving this
 * one) the picture is its poster and the position is zero, so a page can never show the previous video's state.
 */
@Composable
fun PlayerView(
    host: PlayerHost,
    video: VideoSummary,
    chapters: List<Chapter>,
    markers: List<SeekMarker>,
    modifier: Modifier = Modifier,
    /** Pictures along the seek bar (YouTube's storyboard), when the source has them. */
    storyboard: com.greenaltambe.vela.extractor.Storyboard? = null,
    fullscreen: Boolean = false,
    /** False in Picture-in-Picture, where only the picture is drawn. */
    controlsEnabled: Boolean = true,
    /** Name the current chapter inside the controls; narrow players show it on the page instead. */
    showChapterTitle: Boolean = false,
    onBack: (() -> Unit)? = null,
    /** Closes the video (stops it and leaves the page); shown as a cross beside the back arrow where the player is wide (desktop, fullscreen). Null: no cross. */
    onClose: (() -> Unit)? = null,
    /** Fullscreen: tapping the title opens the description beside the picture. Null: the title is plain text. */
    onTitleClick: (() -> Unit)? = null,
    /** Fullscreen: a button in the bottom row that opens the comments beside the picture. Null: no button. */
    onOpenComments: (() -> Unit)? = null,
    /** Ends the active account's pause (the caller owns the governor); null when there is nothing to end. PlayerView asks first, then retries. */
    tryAccountNow: (() -> Unit)? = null,
    /** Incognito only: a video that would not play can be opened outside it. Never done without a tap. */
    openNormally: (() -> Unit)? = null,
    /** One line shown under the spinner while resolving takes long (see [resolveNote]); null shows nothing. */
    resolvingNote: String? = null,
    /** Opens Settings (the age-restricted switch lives there); null hides the button. */
    openAgeSetting: (() -> Unit)? = null,
    /** The page knows the video is live even when the summary did not say so. */
    isLive: Boolean = false,
    /** Drawn over the picture, above the controls' bottom edge: SponsorBlock's skip prompt and "skipped, Undo" notice. */
    overlay: @Composable () -> Unit = {},
    /** Autoplay-next (a setting the page owns); both null hides the row in the settings sheet. */
    autoplay: Boolean? = null,
    onAutoplayChange: ((Boolean) -> Unit)? = null,
    /** How captions are drawn, and how a change is saved (null hides the style controls). */
    captionStyle: com.greenaltambe.vela.core.settings.CaptionStyle = com.greenaltambe.vela.core.settings.CaptionStyle(),
    onCaptionStyleChange: ((com.greenaltambe.vela.core.settings.CaptionStyle) -> Unit)? = null,
    /** Volume boost: null hides the row (a device that cannot boost). */
    boost: com.greenaltambe.vela.core.settings.VolumeBoost? = null,
    onBoostChange: ((com.greenaltambe.vela.core.settings.VolumeBoost) -> Unit)? = null,
    /** "Repeat": play this video again when it ends. Null hides the row. */
    repeat: Boolean? = null,
    onRepeatChange: ((Boolean) -> Unit)? = null,
    /** How far a double-tap (and the skip buttons) jump, in seconds; and the speed while the picture is held. Both are playback settings. */
    seekStepSeconds: Int = 10,
    holdSpeed: Float = 2f,
    /** The fullscreen edge swipes (Settings, Playback): brightness on the left, volume on the right. A side that is off is left to the page, like the middle. */
    swipeBrightness: Boolean = true,
    swipeVolume: Boolean = true,
    /** The previous / next video buttons beside play. Null disables the button (nothing before / after). */
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    /** Open chapters bottom panel (used by VideoScreen to open in-page panel under player). */
    onOpenChapters: (() -> Unit)? = null,
) {
    val session = host.session
    val sessionState by session.state.collectAsState()
    val player by host.controllerState.collectAsState()
    val stats by host.stats.collectAsState()
    val volume by session.volume.collectAsState()
    val muted by session.muted.collectAsState()
    val sleep by session.sleepTimer.collectAsState()
    val captions by session.captions.collectAsState()
    val audioTracks by session.audioTracks.collectAsState()
    val audioTrack by session.audioTrack.collectAsState()
    val activeCaption by session.activeCaption.collectAsState()
    val window = LocalWindowControls.current
    val haptics = rememberPlayerHaptics()
    val gestureLock = com.greenaltambe.vela.ui.components.LocalPlayerGestureLock.current
    val desktop = LocalVelaPlatform.current.pointer // desktop has its own volume; Android uses the system's
    // The small portrait player (not fullscreen, not the desktop window): controls on top, only time / chapter / seek bar below.
    val compact = !fullscreen && !desktop

    val mine = sessionState.videoIdOrNull() == video.id
    val ready = (sessionState as? SessionState.Ready)?.takeIf { mine }
    val failed = (sessionState as? SessionState.Failed)?.takeIf { mine }
    val resolving = !mine || sessionState is SessionState.Resolving || sessionState is SessionState.Idle
    val active = ready != null
    /** A live stream shows how far behind live it is instead of a position (the live window slides, so the position is not stable). */
    val live = active && (video.isLive || isLive)
    val behind = if (live) player.liveOffsetMs else null
    val position = if (active) player.positionMs else 0L
    val duration = if (active) player.durationMs else 0L
    val playing = active && player.status == PlaybackStatus.PLAYING
    val buffering = resolving || (active && player.status == PlaybackStatus.BUFFERING)

    var controlsVisible by remember(video.id) { mutableStateOf(true) }
    var touches by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Float?>(null) }
    var menu by remember { mutableStateOf<Menu?>(null) }
    // The menu a submenu was opened from (Settings -> Quality): its Back arrow returns there. Cleared whenever the menus close.
    var menuFrom by remember { mutableStateOf<Menu?>(null) }
    LaunchedEffect(menu) { if (menu == null) menuFrom = null }
    // Tapping the time swaps the elapsed reading for the time left ("-19:26 / 19:28"), as YouTube does; it stays that way across videos.
    var showRemaining by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var chaptersOpen by remember(video.id) { mutableStateOf(false) }
    val showControls = controlsEnabled && (controlsVisible || menu != null || preview != null || chaptersOpen)
    // Pausing (from anywhere) brings the controls up; after that a tap on the picture hides them again even though it stays paused.
    LaunchedEffect(player.status) { if (player.status == PlaybackStatus.PAUSED) controlsVisible = true }

    LaunchedEffect(controlsVisible, playing, touches, menu, preview) {
        if (controlsVisible && playing && menu == null && preview == null) { delay(HIDE_AFTER_MS); controlsVisible = false }
    }
    fun touch() { touches++; controlsVisible = true }

    // Double-tap a half to jump; hold the picture for fast playback (back to normal on release). The latest position is read when the gesture fires.
    val positionNow by androidx.compose.runtime.rememberUpdatedState(position)
    val durationNow by androidx.compose.runtime.rememberUpdatedState(duration)
    val activeNow by androidx.compose.runtime.rememberUpdatedState(active)
    var flash by remember { mutableStateOf<SeekFlash?>(null) }
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(flash) { if (flash != null) { delay(650); flash = null } }
    androidx.compose.runtime.DisposableEffect(video.id) { onDispose { if (holding) session.holdSpeed(null) } }

    // Where the picture ends on screen: the chapters sheet must stay below it (portrait), never cover the video.
    var videoBottomPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0f) }
    val boxModifier = if (fullscreen) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(16f / 9f)
    val onMedia = ExtraColors.onMedia
    // Desktop: the mouse over the picture brings the controls up (they stay while it moves, and go after it rests for a few seconds); leaving hides them.
    val hoverModifier = if (!desktop) Modifier else Modifier.pointerInput(video.id) {
        awaitPointerEventScope {
            // Only a pointer that really moved counts: Compose replays hover events when something changes under a resting pointer.
            var last: androidx.compose.ui.geometry.Offset? = null
            while (true) {
                val event = awaitPointerEvent()
                when (event.type) {
                    androidx.compose.ui.input.pointer.PointerEventType.Enter, androidx.compose.ui.input.pointer.PointerEventType.Move -> {
                        val at = event.changes.firstOrNull()?.position
                        if (at != last) { last = at; controlsVisible = true; touches++ }
                    }
                    androidx.compose.ui.input.pointer.PointerEventType.Exit -> { controlsVisible = false; last = null }
                    else -> {}
                }
            }
        }
    }
    // Fullscreen on desktop: the pointer goes with the controls (it comes back when the mouse moves, as the controls do).
    val blank = com.greenaltambe.vela.ui.platform.LocalBlankPointer.current
    // Always attached, only its icon changes: adding / removing the modifier under a resting pointer made Compose replay a hover event, which showed the controls again.
    val cursorModifier = if (blank != null) Modifier.pointerHoverIcon(if (fullscreen && !showControls) blank else PointerIcon.Default) else Modifier
    // The picture of the video page on desktop has softly rounded corners (a phone's edge-to-edge player and fullscreen keep square ones).
    val cornerClip = if (!fullscreen && desktop) Modifier.clip(MaterialTheme.shapes.small) else Modifier
    Box(boxModifier.then(cornerClip).then(hoverModifier).then(cursorModifier).background(ExtraColors.mediaBackground).androidx_onPos { videoBottomPx = it }.testTag("player.view")) {
        // The poster fills the box until the video has played: after that it only shows in the bars beside a letterboxed picture (fullscreen on a wide
        // screen), where it looked like part of the home screen bleeding through.
        var hasPlayed by remember(video.id) { mutableStateOf(false) }
        LaunchedEffect(playing) { if (playing) hasPlayed = true }
        if (video.thumbnailUrl != null && !hasPlayed) AsyncImage(video.thumbnailUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        var fillScreen by remember { mutableStateOf(false) }
        var zoomNote by remember { mutableStateOf<Pair<String, Int>?>(null) }
        LaunchedEffect(zoomNote?.second) { if (zoomNote != null) { kotlinx.coroutines.delay(1000); zoomNote = null } }
        host.Surface(Modifier.fillMaxSize(), fillScreen)

        // The poster stands in until this video has a picture of its own.
        if (!active || (player.status == PlaybackStatus.IDLE)) {
            Box(Modifier.fillMaxSize().background(ExtraColors.mediaBackground).testTag("player.poster")) {
                video.thumbnailUrl?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }

        // Subtitles, drawn here from the track's WebVTT (the same on every platform), above the controls' bottom row while they show.
        val fetch = com.greenaltambe.vela.ui.platform.LocalTextFetcher.current
        val cues by androidx.compose.runtime.produceState(emptyList<com.greenaltambe.vela.library.Cue>(), activeCaption, fetch) {
            val track = activeCaption
            value = if (track == null || fetch == null) emptyList() else fetch(track.url)?.let { com.greenaltambe.vela.library.Vtt.parse(it) }.orEmpty()
        }
        val shownCues = if (active && cues.isNotEmpty()) remember(cues, position / 100) { com.greenaltambe.vela.library.Vtt.active(cues, position) } else emptyList()
        if (shownCues.isNotEmpty()) CaptionOverlay(shownCues, captionStyle, fullscreen, bottomInset = if (showControls) 96.dp else Spacing.md, modifier = Modifier.matchParentSize())

        // Fullscreen only (the small player's vertical swipes belong to the page): up or down on the left half changes the brightness, on the right half the volume.
        val levels = com.greenaltambe.vela.ui.platform.LocalPlayerLevels.current
        var levelHud by remember { mutableStateOf<LevelHud?>(null) }
        LaunchedEffect(levelHud?.token) { if (levelHud != null) { kotlinx.coroutines.delay(900); levelHud = null } }
        // Taps toggle the controls. Under the controls, so their buttons take their own taps.
        Box(
            Modifier.fillMaxSize().testTag("player.surface")
                // Fullscreen: spread two fingers to zoom the picture to fill the screen (the edges are cropped), pinch to fit it back.
                .then(if (fullscreen) Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val first = awaitPointerEvent()
                            if (first.changes.count { it.pressed } < 2) continue
                            val a = first.changes.filter { it.pressed }.take(2)
                            val startDist = (a[0].position - a[1].position).getDistance().coerceAtLeast(1f)
                            var decided = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val down = e.changes.filter { it.pressed }
                                if (down.size < 2) break
                                if (!decided) {
                                    val ratio = (down[0].position - down[1].position).getDistance() / startDist
                                    if (ratio > 1.15f || ratio < 0.87f) { decided = true; val fill = ratio > 1f; if (fill != fillScreen) { fillScreen = fill; zoomNote = (if (fill) "Zoom to fill" else "Fit") to ((zoomNote?.second ?: 0) + 1) } }
                                }
                                e.changes.forEach { it.consume() }
                            }
                        }
                    }
                } else Modifier)
                // Brightness (left third) and volume (right third). The middle third, and a side switched off in Settings, is left alone, so a swipe down there still leaves fullscreen.
                .then(if (fullscreen && levels != null && (swipeBrightness || swipeVolume)) Modifier.pointerInput(levels, swipeBrightness, swipeVolume) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val left = swipeBrightness && down.position.x < size.width * 0.35f
                        val right = swipeVolume && down.position.x > size.width * 0.65f
                        if ((!left && !right) || !activeNow || gestureLock?.active == true) return@awaitEachGesture
                        val start = if (left) levels.brightness else levels.volume
                        var total = 0f
                        val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); total += over } ?: return@awaitEachGesture
                        controlsVisible = false // the controls' dim layer would grey the indicator
                        verticalDrag(slop.id) { change ->
                            change.consume(); total += change.position.y - change.previousPosition.y
                            val raw = com.greenaltambe.vela.ui.platform.swipedRaw(start, total, size.height.toFloat())
                            if (left) {
                                val target = com.greenaltambe.vela.ui.platform.brightnessTarget(raw)
                                if (target == null) levels.useSystemBrightness() else levels.brightness = target
                                levelHud = LevelHud(true, target ?: 0f, (levelHud?.token ?: 0) + 1, auto = target == null)
                            } else {
                                val v = raw.coerceIn(0f, 1f); levels.volume = v
                                levelHud = LevelHud(false, v, (levelHud?.token ?: 0) + 1)
                            }
                        }
                    }
                } else Modifier)
                .pointerInput(video.id, seekStepSeconds, holdSpeed) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible; touches++ },
                        onDoubleTap = { at ->
                            if (!activeNow || gestureLock?.active == true) return@detectTapGestures
                            val forward = at.x > size.width / 2f
                            val target = (positionNow + (if (forward) 1 else -1) * seekStepSeconds * 1000L).coerceAtLeast(0).let { if (durationNow > 0) it.coerceAtMost(durationNow) else it }
                            session.seekTo(target)
                            haptics.click()
                            flash = SeekFlash(forward, seekStepSeconds, (flash?.token ?: 0) + 1)
                        },
                        onLongPress = { if (activeNow && gestureLock?.active != true) { holding = true; haptics.heavy(); session.holdSpeed(holdSpeed) } },
                        onPress = { tryAwaitRelease(); if (holding) { holding = false; session.holdSpeed(null) } },
                    )
                },
        )
        flash?.let { f -> key(f.token) { SeekBadge(f.forward, f.seconds, onMedia, Modifier.align(if (f.forward) Alignment.CenterEnd else Alignment.CenterStart)) } }
        zoomNote?.let { (text, _) -> Text(text, color = onMedia, style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.md).clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.7f)).padding(horizontal = Spacing.md, vertical = Spacing.xs).testTag("player.zoomNote")) }
        levelHud?.let { hud -> LevelIndicator(hud, onMedia, Modifier.align(if (hud.brightness) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = Spacing.gutter * 2)) }
        val held by session.heldSpeed.collectAsState()
        held?.let { speed -> Text(
            "${if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()}× speed", color = onMedia, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.md).clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.55f)).padding(horizontal = Spacing.md, vertical = Spacing.xs).testTag("player.holdSpeed"),
        ) }

        if (buffering && failed == null) {
            val spinnerSize = if (!controlsEnabled) 18.dp else 40.dp
            LoadingSpinner(
                modifier = Modifier.align(Alignment.Center).size(spinnerSize).testTag("player.spinner"),
                color = onMedia,
            )
        }
        if (resolving && failed == null && resolvingNote != null && controlsEnabled) Text(resolvingNote, Modifier.align(Alignment.BottomCenter).padding(Spacing.gutter).testTag("player.resolvingNote"), color = onMedia, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)

        if (failed != null && controlsEnabled) {
            // The poster behind can be any picture: a scrim keeps the message and its buttons readable.
            Box(Modifier.matchParentSize().background(ExtraColors.mediaScrim.copy(alpha = 0.78f)).testTag("player.errorScrim"))
            // Clear of the back and close buttons; the buttons share a line, so the small portrait player has room for the whole message.
            Column(Modifier.align(Alignment.Center).padding(start = Spacing.md, end = Spacing.md, top = if (onBack != null || onClose != null) Spacing.minTouch else Spacing.sm, bottom = Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                val tiersFailed = failed.extractorError as? com.greenaltambe.vela.extractor.TiersFailed
                val needsSignIn = failed.extractorError?.reason == com.greenaltambe.vela.extractor.FailureReason.SIGN_IN_REQUIRED
                val ageDisabled = failed.extractorError is com.greenaltambe.vela.extractor.ExtractorError.AgeRestrictedDisabled
                val uri = androidx.compose.ui.platform.LocalUriHandler.current
                var confirmingTry by remember { mutableStateOf(false) }
                Text(
                    when {
                        ageDisabled -> com.greenaltambe.vela.extractor.ExtractorError.AgeRestrictedDisabled.MESSAGE
                        // Says which tiers failed and why, and what the account did; the buttons are the actions that can change the outcome.
                        tiersFailed != null -> tiersFailed.message
                        // Retrying cannot help: YouTube wants a signed-in viewer (age limit or bot check). Say so once, and offer the browser.
                        needsSignIn -> "YouTube only plays this video to a signed-in viewer (age limit or bot check). Vela could not use an account for it. Retrying will not change that."
                        else -> failed.message
                    },
                    // A long message gives up its last lines before a button is pushed out of the picture.
                    modifier = Modifier.weight(1f, fill = false).testTag("player.error"),
                    color = onMedia, style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    maxLines = 8, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    val action: @Composable (String, String, () -> Unit) -> Unit = { label, tag, onClick ->
                        OutlinedButton(onClick, Modifier.testTag(tag), colors = ButtonDefaults.outlinedButtonColors(contentColor = onMedia), border = BorderStroke(1.dp, onMedia.copy(alpha = 0.7f))) { Text(label, maxLines = 1) }
                    }
                    val browser = { runCatching { uri.openUri("https://www.youtube.com/watch?v=${video.id}") }; Unit }
                    if (ageDisabled) {
                        if (openAgeSetting != null) action("Open setting", "player.openAgeSetting", openAgeSetting)
                        action("Open in browser", "player.openInBrowser", browser)
                    } else if (tiersFailed != null) {
                        if (tiersFailed.account == com.greenaltambe.vela.extractor.AccountStatus.PAUSED && tryAccountNow != null) action("Try account now", "player.tryAccountNow") { confirmingTry = true }
                        action("Open in browser", "player.openInBrowser", browser)
                    } else if (needsSignIn) {
                        action("Open in browser", "player.openInBrowser", browser)
                    } else {
                        action("Retry", "player.retry") { session.start(video.id, video) }
                    }
                    if (openNormally != null) action("Open normally", "player.openNormally", openNormally)
                }
                if (confirmingTry) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmingTry = false },
                    title = { Text("Try the account now?") },
                    text = { Text("The pause protects the account. Trying early sends one request; if Google pushes back again the pause gets longer.") },
                    confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmingTry = false; tryAccountNow?.invoke(); session.start(video.id, video) }, modifier = Modifier.testTag("player.tryAccountNowConfirm")) { Text("Try now") } },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmingTry = false }) { Text("Keep paused") } },
                )
            }
        }

    // The player's menu buttons (mute, captions, audio, quality, speed, sleep). In fullscreen they sit in the bottom row; in the small portrait player
    // they move to the top bar, so the bottom holds only the time, the chapter and the seek bar, well away from the play buttons.
    val captionsButton: @Composable () -> Unit = {
                        if (captions.isEmpty()) ControlButton({}, enabled = false, modifier = Modifier.testTag("player.captions")) { Icon(AppIcons.captions, "No captions for this video", tint = onMedia.copy(alpha = 0.4f)) }
                        else ControlButton({ touch(); session.toggleCaptions() }, haptic = if (activeCaption != null) HapticKind.TOGGLE_OFF else HapticKind.TOGGLE_ON, onLongClick = { touch(); menu = Menu.CAPTIONS }, onSecondaryClick = { touch(); menu = Menu.CAPTIONS }, modifier = Modifier.testTag("player.captions")) {
                            SwapIcon(AppIcons.captions, if (activeCaption != null) "Captions on" else "Captions off", if (activeCaption != null) ExtraColors.activeOnMedia else onMedia)
                        }
    }
    val autoplayButton: @Composable () -> Unit = {
        if (autoplay != null && onAutoplayChange != null) ControlButton({ touch(); onAutoplayChange(!autoplay) }, haptic = if (autoplay) HapticKind.TOGGLE_OFF else HapticKind.TOGGLE_ON, modifier = Modifier.testTag("player.autoplay")) {
            AutoplayGlyph(autoplay, if (autoplay) ExtraColors.activeOnMedia else onMedia, if (autoplay) "Autoplay on" else "Autoplay off")
        }
    }
    val menuButtons: @Composable androidx.compose.foundation.layout.RowScope.(Boolean) -> Unit = { spaced ->
                        ControlButton({ touch(); session.toggleMute() }, haptic = if (muted) HapticKind.TOGGLE_ON else HapticKind.TOGGLE_OFF, modifier = Modifier.testTag("player.mute")) {
                            SwapIcon(if (muted) AppIcons.mute else AppIcons.volume, if (muted) "Unmute" else "Mute", onMedia)
                        }
                        if (desktop) Scrubber(
                            value = if (muted) 0f else volume, onPreview = { touches++ }, onCommit = { touch(); session.setVolume(it) },
                            modifier = Modifier.widthIn(max = 96.dp).testTag("player.volume"), description = "Volume", valueDescription = "${((if (muted) 0f else volume) * 100).toInt()} percent",
                            trackColor = onMedia.copy(alpha = 0.3f), style = com.greenaltambe.vela.core.settings.ProgressStyle.BOLD_DOT, lockGestures = false,
                        )
                        if (spaced) Box(Modifier.weight(1f))
                        // Autoplay, captions, speed, quality: the ones used most. Everything else (and these too) is in the gear, the same list in every mode.
                        autoplayButton()
                        if (fullscreen && onOpenComments != null) ControlButton({ touch(); onOpenComments() }, modifier = Modifier.testTag("player.comments")) { Icon(AppIcons.comment, "Comments", tint = onMedia) }
                        captionsButton()
                        ControlButton({ touch(); menu = Menu.SPEED }, modifier = Modifier.testTag("player.speed")) { Icon(AppIcons.speed, "Speed", tint = onMedia) }
                        ControlButton({ touch(); menu = Menu.QUALITY }, modifier = Modifier.testTag("player.quality")) { Icon(AppIcons.quality, "Quality", tint = onMedia) }
                        ControlButton({ touch(); menu = Menu.SETTINGS }, modifier = Modifier.testTag("player.settings")) { Icon(AppIcons.settings, "Player settings", tint = onMedia) }
    }

        AnimatedVisibility(showControls, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(ExtraColors.mediaScrim.copy(alpha = if (failed == null) 0.35f else 0f))) {
                // In fullscreen the controls keep clear of the screen's edges (a phone's rounded corners and bezel swallow anything flush against them).
                Box(Modifier.fillMaxSize().then(if (fullscreen) Modifier.padding(horizontal = Spacing.gutter * 1.5f, vertical = Spacing.md) else Modifier)) {
                // Top: minimise, close, and in fullscreen the title with the channel under it.
                Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) ControlButton({ touch(); onBack() }, modifier = Modifier.testTag("player.back")) {
                        Icon(AppIcons.chevronDown, "Minimise video", tint = onMedia)
                    }
                    if (onClose != null && !compact) ControlButton({ touch(); onClose() }, modifier = Modifier.testTag("player.close")) {
                        Icon(AppIcons.close, "Close video", tint = onMedia)
                    }
                    if (fullscreen && !compact) Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                            .then(if (onTitleClick != null) Modifier.clickable(onClickLabel = "Open description", role = androidx.compose.ui.semantics.Role.Button) { touch(); onTitleClick() } else Modifier)
                            // The padding is inside the clip: the rounded corners of the tap area never cut into the text.
                            .padding(horizontal = Spacing.md, vertical = Spacing.xs)
                            .testTag("player.fullscreen-title"),
                    ) {
                        Text(video.title, color = onMedia, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (video.channelName.isNotBlank()) Text(video.channelName, color = onMedia.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    // The small portrait player keeps its top bar to three things (back, captions, settings); quality, speed, soundtrack and the
                    // sleep timer live one tap away in the settings sheet (the bottom of the picture is for the time, chapter and seek bar).
                    if (compact && failed == null) {
                        Box(Modifier.weight(1f))
                        captionsButton()
                        ControlButton({ touch(); menu = Menu.SETTINGS }, modifier = Modifier.testTag("player.settings")) { Icon(AppIcons.settings, "Player settings", tint = onMedia) }
                    }
                }

                // Centre: previous video, play / pause, next video (seeking is the double tap).
                // In the small portrait player the seek bar and the buttons share little height: the buttons sit higher and smaller so a press on
                // pause can never land on the seek bar.
                // While buffering the spinner takes the centre, and after a failure the message does; the buttons would be drawn on top of them.
                if (active && !buffering && failed == null) Row(Modifier.align(Alignment.Center).offset(y = if (compact) (-8).dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(if (fullscreen) Spacing.lg else Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    ControlButton({ touch(); onPrevious?.invoke() }, enabled = onPrevious != null, size = if (fullscreen) PlayerButtonSizes.transportFullscreen else PlayerButtonSizes.transportCompact, pressShift = (-5).dp, modifier = Modifier.testTag("player.previous")) { Icon(AppIcons.skipPrevious, "Previous video", tint = onMedia.copy(alpha = if (onPrevious != null) 1f else 0.35f)) }
                    ControlButton({ touch(); if (playing) session.pause() else session.play() }, size = if (fullscreen) PlayerButtonSizes.playFullscreen else PlayerButtonSizes.playCompact, haptic = if (playing) HapticKind.TOGGLE_OFF else HapticKind.TOGGLE_ON, modifier = Modifier.testTag("player.playPause")) {
                        SwapIcon(if (playing) AppIcons.pause else AppIcons.play, if (playing) "Pause" else "Play", onMedia, Modifier.size(40.dp))
                    }
                    ControlButton({ touch(); onNext?.invoke() }, enabled = onNext != null, size = if (fullscreen) PlayerButtonSizes.transportFullscreen else PlayerButtonSizes.transportCompact, pressShift = 5.dp, modifier = Modifier.testTag("player.next")) { Icon(AppIcons.skipNext, "Next video", tint = onMedia.copy(alpha = if (onNext != null) 1f else 0.35f)) }
                }

                // Bottom: seek bar, time, icon row.
                // In the small portrait player the whole block sits 8 dp lower, so the seek bar lies near the picture's bottom edge (as in YouTube) and the
                // time/chapter pills have the room above it, clear of the play buttons. Not lower: the thumb grows to about 13 dp while held, and what
                // lies below the picture is cut off.
                // The small player has no room for a seek bar under a failure's message, and nothing to seek in.
                if (failed == null || !compact) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Spacing.xs).then(if (compact) Modifier.offset(y = 8.dp) else Modifier)) {
                    val shown = preview?.let { (it * duration).toLong() } ?: position
                    // The time and the chapter are two quiet pills on one line (the way YouTube shows them), the fullscreen button at the far end.
                    val pill = Modifier.clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.30f))
                    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm).then(if (compact) Modifier.offset(y = 20.dp) else Modifier), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(if (live) (if (behind == null || behind < LIVE_EDGE_MS) "LIVE" else "-${formatTimestamp(behind / 1000)} behind live") else "${if (showRemaining) "-" + formatTimestamp(((duration - shown).coerceAtLeast(0)) / 1000) else formatTimestamp(shown / 1000)} / ${formatTimestamp(duration / 1000)}", color = onMedia, style = MaterialTheme.typography.bodySmall, maxLines = 1, softWrap = false, modifier = pill.then(if (live) Modifier else Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { touch(); haptics.tick(); showRemaining = !showRemaining }).padding(horizontal = Spacing.sm, vertical = Spacing.xs).testTag("player.time"))
                        if (live && behind != null && behind >= LIVE_EDGE_MS) TextButton(onClick = { touch(); session.goLive() }, modifier = Modifier.testTag("player.goLive")) { Text("Go live", color = onMedia, maxLines = 1) }
                        // The current chapter's name sits above the seek bar; tapping it opens the chapter list.
                        currentChapter(chapters, shown)?.let { ch ->
                            Row(
                                pill.weight(1f, fill = false).clickable { touch(); if (onOpenChapters != null) onOpenChapters() else chaptersOpen = true }.padding(start = Spacing.sm, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs).testTag("player.chapterTitle"),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            ) {
                                Text(ch.title, Modifier.weight(1f, fill = false), color = onMedia, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(AppIcons.chevronRight, null, Modifier.size(16.dp), tint = onMedia)
                            }
                        }
                        // Whatever is left over pushes the fullscreen button to the right edge.
                        Box(Modifier.weight(1f))
                        if (compact && window != null) ControlButton({ touch(); window.toggleFullscreen() }, size = PlayerButtonSizes.compactFullscreenToggle, modifier = Modifier.testTag("player.fullscreen")) {
                            Icon(AppIcons.fullscreen, "Fullscreen", tint = onMedia)
                        }
                    }
                    Spacer(Modifier.height(if (compact) 0.dp else Spacing.xs))
                    Scrubber(
                        value = if (live && behind != null && duration > 0) (1f - behind.toFloat() / duration).coerceIn(0f, 1f) else if (duration > 0) position.toFloat() / duration else 0f,
                        onPreview = { preview = it; touches++ },
                        onCommit = { f -> touch(); haptics.confirm(); session.seekTo((f * duration).toLong()) },
                        enabled = duration > 0,
                        buffered = if (duration > 0) ((position + stats.bufferedAheadMs).toFloat() / duration).coerceIn(0f, 1f) else null,
                        markers = if (duration > 0) markers.map { ScrubMarker(it.startMs.toFloat() / duration, it.endMs.toFloat() / duration, it.color) } else emptyList(),
                        ticks = if (duration > 0) chapters.drop(1).map { (it.startSeconds * 1000f / duration) } else emptyList(),
                        animate = playing,
                        chapters = chapters,
                        durationMs = duration,
                        videoThumbnailUrl = video.thumbnailUrl,
                        storyboard = storyboard,
                        previewLabel = { f -> formatTimestamp((f * duration / 1000).toLong()) },
                        description = "Seek",
                        valueDescription = "${formatTimestamp(shown / 1000)} of ${formatTimestamp(duration / 1000)}",
                        trackColor = onMedia.copy(alpha = 0.3f), bufferedColor = onMedia.copy(alpha = 0.5f), tickColor = onMedia,
                        modifier = Modifier.testTag("player.seek"),
                    )
                    // Fullscreen and the desktop window (not compact) keep the menu buttons here; only the small phone player moves them to the top bar.
                    if (!compact) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        menuButtons(true)
                        if (window != null) ControlButton({ touch(); window.toggleFullscreen() }, modifier = Modifier.testTag("player.fullscreen")) {
                            SwapIcon(if (window.isFullscreen) AppIcons.fullscreenExit else AppIcons.fullscreen, if (window.isFullscreen) "Exit fullscreen" else "Fullscreen", onMedia)
                        }
                    }
                }
                }
            }
        }

        // The skip prompt and the "skipped, Undo" notice outlive the controls, so they have a place of their own: the bottom-right corner, just above the
        // time / chapter row (as in YouTube), and drawn after the controls so no button of theirs can lie over it.
        if (controlsEnabled) Box(
            Modifier.align(Alignment.BottomEnd).padding(end = if (fullscreen) Spacing.gutter * 1.5f else Spacing.md, bottom = if (compact) 68.dp else 148.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides onMedia) { overlay() }
        }
    }

    if (chaptersOpen && chapters.isNotEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            ChaptersPanel(
                chapters = chapters,
                positionMs = position,
                videoThumbnailUrl = video.thumbnailUrl,
                onSeek = { session.seekTo(it) },
                onDismiss = { chaptersOpen = false },
                modifier = Modifier.fillMaxWidth().fillMaxHeight(if (fullscreen) 0.65f else 0.75f),
            )
        }
    }
    val dismissMenu = { menu = null }
    val backMenu: (() -> Unit)? = menuFrom?.let { from -> { menu = from; menuFrom = null } }
    when (menu) {
        Menu.CAST -> host.cast?.let { CastSheet(it, session, dismissMenu) }
        Menu.CAPTIONS -> PlayerMenuSheet("Captions", dismissMenu, onBack = backMenu, subtitle = activeCaption?.label ?: "Off") {
            PlayerMenuRow("Off", selected = activeCaption == null, onClick = { session.selectCaption(null); menu = null }, index = 0)
            captions.forEachIndexed { i, c -> PlayerMenuRow(c.label, selected = activeCaption == c, onClick = { session.selectCaption(c); menu = null }, index = i + 1) }
            if (onCaptionStyleChange != null) PlayerMenuRow("Caption style", selected = false, onClick = { menuFrom = menu; menu = Menu.CAPTION_STYLE }, index = captions.size + 1, leading = AppIcons.captions, supporting = "${captionStyle.size.label} · ${captionStyle.background.label}")
        }
        Menu.CAPTION_STYLE -> if (onCaptionStyleChange != null) PlayerMenuSheet("Caption style", dismissMenu, onBack = backMenu) { CaptionStyleContent(captionStyle, onCaptionStyleChange) }
        Menu.AUDIO -> PlayerMenuSheet("Audio track", dismissMenu, onBack = backMenu) {
            val inUse = audioTrack ?: audioTracks.firstOrNull { it.original }?.key ?: audioTracks.firstOrNull()?.key
            audioTracks.forEachIndexed { i, t -> PlayerMenuRow(t.label, selected = t.key == inUse, onClick = { session.selectAudioTrack(if (t.original) null else t.key); menu = null }, index = i) }
        }
        Menu.QUALITY -> PlayerMenuSheet("Quality", dismissMenu, onBack = backMenu, subtitle = (sessionState as? SessionState.Ready)?.maxHeight?.let { "${it}p" } ?: "Auto") {
            val st = sessionState as? SessionState.Ready
            // Resolutions are short words: a grid of chips shows all of them at once, where a list would scroll.
            val choices: List<Int?> = listOf<Int?>(null) + (st?.heights.orEmpty())
            ChoiceChipGrid(
                options = choices, isSelected = { it == st?.maxHeight }, label = { if (it == null) "Auto" else "${it}p" }, onSelect = { session.selectQuality(it); menu = null },
                columns = 4, tag = { "player.quality.${it ?: "auto"}" }, modifier = Modifier.padding(horizontal = Spacing.gutter),
            )
            PlayerMenuRow("Stats for nerds", selected = false, onClick = { showStats = true; menu = null }, index = 0, leading = AppIcons.info)
        }
        // The complete list, the same in every mode: whatever has a button in the bottom row is here too.
        Menu.SETTINGS -> PlayerMenuSheet("Settings", dismissMenu) {
            PlayerMenuRow("Quality", selected = false, onClick = { menuFrom = menu; menu = Menu.QUALITY }, index = 0, leading = AppIcons.quality, value = (sessionState as? SessionState.Ready)?.maxHeight?.let { "${it}p" } ?: "Auto", modifier = Modifier.testTag("player.settings.quality"))
            PlayerMenuRow("Playback speed", selected = false, onClick = { menuFrom = menu; menu = Menu.SPEED }, index = 1, leading = AppIcons.speed, value = formatSpeed(player.speed), modifier = Modifier.testTag("player.settings.speed"))
            if (autoplay != null && onAutoplayChange != null) PlayerMenuRow(
                "Autoplay", selected = false, onClick = { onAutoplayChange(!autoplay) }, index = 2, leading = AppIcons.playlist, supporting = "Play the next video when this one ends",
                trailing = { androidx.compose.material3.Switch(autoplay, { onAutoplayChange(it) }, Modifier.testTag("video.autoplay")) },
                modifier = Modifier.testTag("player.settings.autoplay"),
            )
            if (repeat != null && onRepeatChange != null) PlayerMenuRow(
                "Repeat", selected = false, onClick = { onRepeatChange(!repeat) }, index = 3, leading = AppIcons.refresh, supporting = "Play this video again when it ends",
                trailing = { androidx.compose.material3.Switch(repeat, { onRepeatChange(it) }, Modifier.testTag("video.repeat")) },
                modifier = Modifier.testTag("player.settings.repeat"),
            )
            PlayerMenuRow("Sleep timer", selected = false, onClick = { menuFrom = menu; menu = Menu.SLEEP }, index = 4, leading = AppIcons.timer, value = if (sleep != null) "On" else "Off", modifier = Modifier.testTag("player.settings.sleep"))
            // Captions stay in the list without any: greyed, so the list is the same for every video.
            PlayerMenuRow(
                "Captions", selected = false, onClick = { menuFrom = menu; menu = Menu.CAPTIONS }, index = 5, leading = AppIcons.captions, enabled = captions.isNotEmpty(),
                value = if (captions.isEmpty()) "None for this video" else activeCaption?.label ?: "Off", modifier = Modifier.testTag("player.settings.captions"),
            )
            if (onCaptionStyleChange != null) PlayerMenuRow("Caption style", selected = false, onClick = { menuFrom = menu; menu = Menu.CAPTION_STYLE }, index = 6, leading = AppIcons.captions, value = "${captionStyle.size.label} · ${captionStyle.background.label}", modifier = Modifier.testTag("player.settings.captionStyle"))
            if (audioTracks.isNotEmpty()) PlayerMenuRow("Audio track", selected = false, onClick = { menuFrom = menu; menu = Menu.AUDIO }, index = 7, leading = AppIcons.audioTrack, modifier = Modifier.testTag("player.settings.audio"))
            if (boost != null && onBoostChange != null) PlayerMenuRow("Volume boost", selected = false, onClick = { menuFrom = menu; menu = Menu.BOOST }, index = 8, leading = AppIcons.volume, value = boost.label, modifier = Modifier.testTag("player.settings.boost"))
            val cast = host.cast
            val castTarget = cast?.connected?.collectAsState()?.value
            if (cast != null) PlayerMenuRow("Cast to TV", selected = false, onClick = { menuFrom = menu; menu = Menu.CAST }, index = 9, leading = AppIcons.cast, value = castTarget?.name, modifier = Modifier.testTag("player.settings.cast"))
            PlayerMenuRow("Stats for nerds", selected = false, onClick = { showStats = true; menu = null }, index = 10, leading = AppIcons.info, modifier = Modifier.testTag("player.settings.stats"))
        }
        Menu.BOOST -> if (boost != null && onBoostChange != null) PlayerMenuSheet("Volume boost", dismissMenu, onBack = backMenu, subtitle = boost.label) {
            Column(Modifier.padding(horizontal = Spacing.gutter), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ChoiceChipGrid(
                    options = com.greenaltambe.vela.core.settings.VolumeBoost.entries, isSelected = { it == boost }, label = { it.label }, onSelect = { onBoostChange(it) },
                    columns = 4, tag = { "boost.${it.name.lowercase()}" },
                )
                Text("Makes quiet videos louder than your phone's maximum.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // The warning only appears where it matters: at +6 dB and above, in the container colour Material uses for caution.
                androidx.compose.animation.AnimatedVisibility(boost.db >= 6) {
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.errorContainer).padding(Spacing.md).testTag("boost.warning"),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.info, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text("Loud videos can distort at this level. If the sound turns harsh, choose a lower step.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }
        Menu.SPEED -> PlayerMenuSheet("Playback speed", dismissMenu, onBack = backMenu, subtitle = formatSpeed(player.speed)) { SpeedMenuContent(player.speed) { session.setSpeed(it) } }
        Menu.SLEEP -> PlayerMenuSheet("Sleep timer", dismissMenu, onBack = backMenu, subtitle = if (sleep != null) "On" else "Off") {
            ChoiceChipGrid(
                options = SleepTimerPresets, isSelected = { sleep == it }, label = ::describeTimer, onSelect = { session.setSleepTimer(it); menu = null },
                columns = 3, tag = { "player.sleep.${describeTimer(it)}" }, modifier = Modifier.padding(horizontal = Spacing.gutter),
            )
            if (sleep != null) PlayerMenuRow("Turn off", selected = false, onClick = { session.setSleepTimer(null); menu = null }, index = 0)
        }
        null -> {}
    }
    if (showStats) AlertDialog(
        onDismissRequest = { showStats = false },
        title = { Text("Stats for nerds") },
        text = { Text(statsText(stats, sessionState), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("player.stats")) },
        confirmButton = { TextButton(onClick = { showStats = false }) { Text("Close") } },
    )
}

private enum class Menu { CAST, QUALITY, SPEED, SLEEP, CAPTIONS, CAPTION_STYLE, BOOST, AUDIO, SETTINGS }

private fun describeTimer(mode: SleepTimerMode) = when (mode) {
    is SleepTimerMode.After -> "${mode.duration.inWholeMinutes} min"
    SleepTimerMode.EndOfVideo -> "End of video"
}

private fun statsText(stats: PlaybackStats, state: SessionState): String = buildString {
    val ready = state as? SessionState.Ready
    appendLine("client: ${ready?.client ?: "-"}   plan: ${ready?.plan?.describe() ?: "-"}")
    appendLine("video: ${stats.videoResolution ?: "-"}  ${stats.videoCodec ?: "-"}  ${stats.videoBitrateBps.kbps()}")
    appendLine("audio: ${stats.audioCodec ?: "-"}  ${stats.audioBitrateBps.kbps()}")
    appendLine("bandwidth estimate: ${stats.bandwidthEstimateBps?.let { "${it / 100_000 / 10.0} Mbit/s" } ?: "-"}")
    appendLine("buffered ahead: ${stats.bufferedAheadMs / 1000.0} s")
    append("dropped frames: ${stats.droppedFrames}")
}

private fun Long?.kbps() = this?.let { "${it / 1000} kbit/s" } ?: "-"

/** Within this of the live edge a live stream counts as "live": ExoPlayer's normal offset on YouTube HLS measured 22 s on the phone, mpv starts 13-16 s behind. */
private const val LIVE_EDGE_MS = 40_000L

private fun Modifier.androidx_onPos(onBottom: (Float) -> Unit): Modifier =
    this.onGloballyPositioned { onBottom(it.positionInWindow().y + it.size.height) }

/** The "+10 s" / "−10 s" badge of a double-tap: pops in with a spring, and its arrow leans the way the jump goes. */
@Composable
private fun SeekBadge(forward: Boolean, seconds: Int, onMedia: Color, modifier: Modifier) {
    val motion = LocalMotion.current
    val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (motion.reduced) 1f else 0.5f) }
    LaunchedEffect(Unit) { if (!motion.reduced) pop.animateTo(1f, com.greenaltambe.vela.ui.look.VelaMotion.bouncy(motion)) }
    Row(
        modifier.padding(horizontal = Spacing.lg)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f); translationX = (1f - pop.value) * (if (forward) -24.dp.toPx() else 24.dp.toPx()) }
            .clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.55f)).padding(horizontal = Spacing.md, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (!forward) Icon(AppIcons.rewind, null, tint = onMedia)
        Text("${if (forward) "+" else "−"}$seconds s", color = onMedia, style = MaterialTheme.typography.bodyMedium)
        if (forward) Icon(AppIcons.forward, null, tint = onMedia)
    }
}

/** What a brightness / volume swipe shows: which one, how far, and a counter so every step restarts the hide timer. */
private data class LevelHud(val brightness: Boolean, val level: Float, val token: Int, val auto: Boolean = false)

/** A small pill by the edge being swiped: the name, a bar and the percentage. */
@Composable
private fun LevelIndicator(hud: LevelHud, onMedia: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.large).background(ExtraColors.mediaScrim.copy(alpha = 0.7f)).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("player.levelHud"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (!hud.brightness) Icon(if (hud.level <= 0f) AppIcons.mute else AppIcons.volume, null, Modifier.size(20.dp), tint = onMedia)
        Text(if (hud.brightness) "Brightness" else if (hud.level <= 0f) "Muted" else "Volume", color = onMedia, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        if (!hud.auto) androidx.compose.material3.LinearProgressIndicator(
            progress = { hud.level }, modifier = Modifier.width(96.dp), color = onMedia, trackColor = onMedia.copy(alpha = 0.3f),
        )
        // Past the bottom end the screen goes back to the system's own brightness (auto-brightness): the swipe's last step.
        Text(if (hud.auto) "Auto" else "${(hud.level * 100).toInt()}%", color = onMedia, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** The caption style sheet: a live preview on a dark picture, then size, background and whether the creator's colours and positions are used. Every change is saved at once. */
@Composable
internal fun CaptionStyleContent(style: com.greenaltambe.vela.core.settings.CaptionStyle, onChange: (com.greenaltambe.vela.core.settings.CaptionStyle) -> Unit) {
    val sample = remember {
        com.greenaltambe.vela.library.Cue(
            0, 1, "Captions look like this", listOf(listOf(
                com.greenaltambe.vela.library.CaptionRun("Captions", color = 0xFF9146FF.toInt(), bold = true), com.greenaltambe.vela.library.CaptionRun(" look like this"),
            )),
        )
    }
    Column(Modifier.padding(horizontal = Spacing.gutter), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(MaterialTheme.shapes.large)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.secondary))).testTag("caption.preview"),
            contentAlignment = Alignment.BottomCenter,
        ) { CaptionBubble(sample, style, fullscreen = false, placedInBox = false, Modifier.padding(bottom = Spacing.md)) }
                Text("Size", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        ChoiceChipGrid(
            options = com.greenaltambe.vela.core.settings.CaptionSize.entries, isSelected = { it == style.size }, label = { it.label }, onSelect = { onChange(style.copy(size = it)) },
            columns = 4, tag = { "caption.size.${it.name.lowercase()}" },
        )
                Text("Background", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        ChoiceChipGrid(
            options = com.greenaltambe.vela.core.settings.CaptionBackground.entries, isSelected = { it == style.background }, label = { it.label }, onSelect = { onChange(style.copy(background = it)) },
            columns = 3, tag = { "caption.background.${it.name.lowercase()}" },
        )
    }
    PlayerMenuRow(
        "Use the creator's style", selected = false, onClick = { onChange(style.copy(creatorStyle = !style.creatorStyle)) }, index = 2,
        supporting = "Colours, bold and position, such as a chat overlay in a corner", supportingLines = 3,
        trailing = { androidx.compose.material3.Switch(style.creatorStyle, { onChange(style.copy(creatorStyle = it)) }, Modifier.testTag("caption.creatorStyle")) },
    )
}


/** YouTube's autoplay mark: a small switch with a play triangle on its knob (knob at the end and the switch filled when on). Not the "next video" arrow. */
@Composable
private fun AutoplayGlyph(on: Boolean, tint: androidx.compose.ui.graphics.Color, description: String) {
    Box(
        Modifier.size(width = 30.dp, height = 18.dp)
            .semantics { contentDescription = description }
            .then(if (on) Modifier.background(tint, androidx.compose.foundation.shape.CircleShape) else Modifier.border(2.dp, tint, androidx.compose.foundation.shape.CircleShape))
            .padding(2.dp),
    ) {
        Icon(AppIcons.play, null, Modifier.size(12.dp).align(if (on) Alignment.CenterEnd else Alignment.CenterStart), tint = if (on) ExtraColors.mediaBackground else tint)
    }
}
