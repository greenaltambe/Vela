package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import com.greenaltambe.vela.ui.components.metrics
import com.greenaltambe.vela.ui.theme.LocalProgressStyle
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionGroup
import com.greenaltambe.vela.ui.designsystem.VelaChoiceTiles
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
    /** Full screen with a panel open next to the picture: fewer buttons, and the title and the rest are in the panel. */
    beside: Boolean = false,
    /** Desktop window: whether the picture has the whole width, and the button that changes it. Null: no button. */
    wide: Boolean = false,
    onToggleWide: (() -> Unit)? = null,
    /** Desktop: a button that opens the panel with the comments and chapters. Null: no button. */
    onOpenPanel: (() -> Unit)? = null,
    /** How many watch a live video, ready to show. */
    watching: String? = null,
    onBack: (() -> Unit)? = null,
    /** Closes the video (stops it and leaves the page); shown as a cross beside the back arrow in a desktop window. Null: no cross. */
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
    /** Whether [overlay] shows anything now. The upright player then gives it the chapter's place. */
    overlayShown: Boolean = false,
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
    val captions by session.captions.collectAsState()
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
    // The settings, when open: the titles of the list they begin with (none for the first page).
    var menu by remember { mutableStateOf<List<String>?>(null) }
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
    val playingNow by androidx.compose.runtime.rememberUpdatedState(playing)
    var flash by remember { mutableStateOf<SeekFlash?>(null) }
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(flash) { if (flash != null) { delay(650); flash = null } }
    androidx.compose.runtime.DisposableEffect(video.id) { onDispose { if (holding) session.holdSpeed(null) } }

    // Where the picture is in the window: the desktop menu stands over its lower right corner, and a narrow picture has fewer buttons.
    var place by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val styles = VelaTheme.styles.player
    // The roomy arrangement of a picture that has the screen to itself.
    val full = fullscreen && !beside
    val cutout = if (fullscreen && !desktop) WindowInsets.displayCutout.asPaddingValues() else PaddingValues(0.dp)
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    val startEdge = maxOf(styles.edge(full), cutout.calculateStartPadding(direction) + Spacing.sm)
    val endEdge = if (beside) styles.edge(full) else maxOf(styles.edge(full), cutout.calculateEndPadding(direction) + Spacing.sm)
    /** The empty part of a button around its icon: rows reach this much past the edge, so that the icons stand on it. */
    val around = (styles.button - styles.icon) / 2
    // A small picture has no room between the round buttons and the row below them, so there the skip button stands in that row, beside full screen.
    val overRow = !desktop && !full
    var timeWidth by remember { mutableStateOf(0) }
    val aboveControls = if (desktop) styles.line(full) + Spacing.md else styles.row(full) + styles.button + Spacing.xs
    val boxModifier = if (fullscreen || wide) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(16f / 9f)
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
    Box(boxModifier.then(cornerClip).then(hoverModifier).then(cursorModifier).background(ExtraColors.mediaBackground).onGloballyPositioned { place = it.boundsInWindow() }.testTag("player.view")) {
        // The poster fills the box until the video has played: after that it only shows in the bars beside a letterboxed picture (fullscreen on a wide
        // screen), where it looked like part of the home screen bleeding through.
        var hasPlayed by remember(video.id) { mutableStateOf(false) }
        LaunchedEffect(playing) { if (playing) hasPlayed = true }
        val posterFit = if (wide) ContentScale.Fit else ContentScale.Crop
        if (video.thumbnailUrl != null && !hasPlayed) AsyncImage(video.thumbnailUrl, null, Modifier.fillMaxSize(), contentScale = posterFit)
        var fillScreen by remember { mutableStateOf(false) }
        var zoomNote by remember { mutableStateOf<Pair<String, Int>?>(null) }
        LaunchedEffect(zoomNote?.second) { if (zoomNote != null) { kotlinx.coroutines.delay(1000); zoomNote = null } }
        host.Surface(Modifier.fillMaxSize(), fillScreen)

        // The poster stands in until this video has a picture of its own.
        if (!active || (player.status == PlaybackStatus.IDLE)) {
            Box(Modifier.fillMaxSize().background(ExtraColors.mediaBackground).testTag("player.poster")) {
                video.thumbnailUrl?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = posterFit) }
            }
        }

        // Subtitles, drawn here from the track's WebVTT (the same on every platform), above the controls' bottom row while they show.
        val fetch = com.greenaltambe.vela.ui.platform.LocalTextFetcher.current
        val cues by androidx.compose.runtime.produceState(emptyList<com.greenaltambe.vela.library.Cue>(), activeCaption, fetch) {
            val track = activeCaption
            value = if (track == null || fetch == null) emptyList() else fetch(track.url)?.let { com.greenaltambe.vela.library.Vtt.parse(it) }.orEmpty()
        }
        val shownCues = if (active && cues.isNotEmpty()) remember(cues, position / 100) { com.greenaltambe.vela.library.Vtt.active(cues, position) } else emptyList()
        if (shownCues.isNotEmpty()) CaptionOverlay(shownCues, captionStyle, fullscreen, bottomInset = if (overlayShown && (overRow || showControls)) aboveControls + (if (overRow) 0.dp else OVERLAY_ROOM) else if (showControls) aboveControls + Spacing.sm else Spacing.md, modifier = Modifier.matchParentSize())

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
                        // With a mouse the controls follow the pointer, and a click on the picture pauses and plays.
                        onTap = {
                            if (desktop && activeNow) { if (playingNow) session.pause() else session.play() } else controlsVisible = !controlsVisible
                            touches++
                        },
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

        val seekAt = if (live && behind != null && duration > 0) (1f - behind.toFloat() / duration).coerceIn(0f, 1f) else if (live) 1f else if (duration > 0) position.toFloat() / duration else 0f
        val seekMarkers = if (duration > 0 && !live) markers.map { ScrubMarker(it.startMs.toFloat() / duration, it.endMs.toFloat() / duration, it.color) } else emptyList()
        // Over a film that fills the screen nothing at all is left.
        if (controlsEnabled && !showControls && !fullscreen && active) PlayerHiddenLine(seekAt, seekMarkers, Modifier.align(Alignment.BottomCenter))

        // ---- the buttons, each once; below they are put where each mode has them ----
        val icon = Modifier.size(styles.icon)
        fun open(vararg page: String) { touch(); menu = page.toList() }
        // A button that cannot be used is left out.
        val captionsButton: @Composable () -> Unit = {
            if (captions.isNotEmpty()) ControlButton(
                { touch(); session.toggleCaptions() }, haptic = if (activeCaption != null) HapticKind.TOGGLE_OFF else HapticKind.TOGGLE_ON,
                onLongClick = { open(PlayerPages.CAPTIONS) }, onSecondaryClick = { open(PlayerPages.CAPTIONS) }, modifier = Modifier.testTag("player.captions"),
            ) { SwapIcon(AppIcons.captions, if (activeCaption != null) "Captions on" else "Captions off", if (activeCaption != null) ExtraColors.activeOnMedia else onMedia, icon) }
        }
        val gearButton: @Composable () -> Unit = { ControlButton({ open() }, modifier = Modifier.testTag("player.settings")) { Icon(AppIcons.settings, "Player settings", icon, tint = onMedia) } }
        val speedButton: @Composable () -> Unit = { PlayerWordButton(formatSpeed(player.speed), "Speed", { open(PlayerPages.SPEED) }, Modifier.testTag("player.speed")) }
        val fullscreenButton: @Composable () -> Unit = {
            if (window != null) ControlButton({ touch(); window.toggleFullscreen() }, modifier = Modifier.testTag("player.fullscreen")) {
                SwapIcon(if (window.isFullscreen) AppIcons.fullscreenExit else AppIcons.fullscreen, if (window.isFullscreen) "Exit fullscreen" else "Fullscreen", onMedia, icon)
            }
        }
        val skipButton: @Composable (Boolean, (() -> Unit)?) -> Unit = { forward, go ->
            ControlButton({ touch(); go?.invoke() }, enabled = go != null, modifier = Modifier.testTag(if (forward) "player.next" else "player.previous")) {
                Icon(if (forward) AppIcons.skipNext else AppIcons.skipPrevious, if (forward) "Next video" else "Previous video", if (desktop) icon else Modifier.size(styles.icon * 1.25f), tint = onMedia.copy(alpha = if (go != null) 1f else 0.4f))
            }
        }
        val playIcon = if (playing) AppIcons.pause else AppIcons.play
        val playHaptic = if (playing) HapticKind.TOGGLE_OFF else HapticKind.TOGGLE_ON
        val togglePlay = { touch(); if (playing) session.pause() else session.play() }
        val shown = preview?.let { (it * duration).toLong() } ?: position
        // How wide the picture is for the one line of a desktop. Large text makes the time wider, so the rest has less.
        val room = with(density) { place.width.toDp() - 150.dp * (density.fontScale - 1f).coerceAtLeast(0f) }
        val timeLine: @Composable (Modifier) -> Unit = { m ->
            if (live) PlayerLive(behind?.takeIf { it >= LIVE_EDGE_MS }, watching, { touch(); session.goLive() }, m)
            else PlayerTime(
                "${if (showRemaining) "-" + formatTimestamp(((duration - shown).coerceAtLeast(0)) / 1000) else formatTimestamp(shown / 1000)} / ${formatTimestamp(duration / 1000)}",
                { touch(); haptics.tick(); showRemaining = !showRemaining }, if (if (desktop) room < 560.dp else beside || overlayShown && !full) null else currentChapter(chapters, shown)?.title, { touch(); if (onOpenChapters != null) onOpenChapters() else chaptersOpen = true }, m,
            )
        }
        val dragging = preview != null
        val quick = com.greenaltambe.vela.ui.look.VelaMotion.tween<Float>(LocalMotion.current, com.greenaltambe.vela.ui.look.VelaMotion.Level.QUICK)

        AnimatedVisibility(showControls, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                if (failed == null) PlayerShade()
                // While the line is dragged everything but it goes away, so that nothing is over the picture of where you are going.
                val away: @Composable (Modifier, @Composable () -> Unit) -> Unit = { m, content -> AnimatedVisibility(!dragging, m, enter = fadeIn(quick), exit = fadeOut(quick)) { content() } }

                // Top: the way out, the title in full screen, and with touch the captions and the gear.
                away(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = startEdge - around, end = endEdge - around, top = styles.top + cutout.calculateTopPadding() + (if (full) Spacing.xs else 0.dp))) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null && !beside && !(desktop && fullscreen)) ControlButton({ touch(); onBack() }, modifier = Modifier.testTag("player.back")) { Icon(AppIcons.chevronDown, "Minimise video", icon, tint = onMedia) }
                        if (onClose != null && desktop && !fullscreen) ControlButton({ touch(); onClose() }, modifier = Modifier.testTag("player.close")) { Icon(AppIcons.close, "Close video", icon, tint = onMedia) }
                        if (full) Column(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                                .then(if (onTitleClick != null) Modifier.clickable(onClickLabel = "Open description", role = androidx.compose.ui.semantics.Role.Button) { touch(); onTitleClick() } else Modifier)
                                // The padding is inside the clip: the rounded corners of the tap area never cut into the text.
                                .padding(horizontal = if (desktop) around else Spacing.sm, vertical = Spacing.xs)
                                .testTag("player.fullscreen-title"),
                        ) {
                            Text(video.title, color = onMedia, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (video.channelName.isNotBlank()) Text(video.channelName, color = onMedia.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else Box(Modifier.weight(1f))
                        if (!desktop && failed == null) { if (!beside) captionsButton(); gearButton() }
                    }
                }

                // The middle, for a thumb: previous, play, next (seeking is the double tap). While buffering the spinner stands there, and after a failure the message.
                if (!desktop && active && !buffering && failed == null) away(Modifier.align(Alignment.Center)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (full) styles.fullBetween else styles.between), verticalAlignment = Alignment.CenterVertically) {
                        skipButton(false, onPrevious)
                        PlayerIconButton(togglePlay, Modifier.testTag("player.playPause"), size = if (full) styles.fullPlay else styles.play, haptic = playHaptic, background = ExtraColors.mediaBackground.copy(alpha = 0.45f)) {
                            SwapIcon(playIcon, if (playing) "Pause" else "Play", onMedia, Modifier.size(styles.playIcon))
                        }
                        skipButton(true, onNext)
                    }
                }

                // Bottom. The time lies under the line's reach and the buttons over it, so a press on a button is never taken for the line.
                val endButtons = if (failed != null) 1 else if (full) 3 else 1
                if (!desktop && failed == null) away(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = startEdge - TIME_ROOM, end = endEdge - around + styles.button * endButtons, bottom = styles.row(full))) { timeLine(Modifier.wrapContentWidth(Alignment.Start).onSizeChanged { timeWidth = it.width }) }
                if (failed == null) Scrubber(
                    value = seekAt,
                    onPreview = { preview = it; touches++ },
                    onCommit = { f -> touch(); haptics.confirm(); session.seekTo((f * duration).toLong()) },
                    enabled = duration > 0,
                    buffered = if (duration > 0) ((position + stats.bufferedAheadMs).toFloat() / duration).coerceIn(0f, 1f) else null,
                    markers = seekMarkers,
                    ticks = if (duration > 0) chapters.drop(1).map { (it.startSeconds * 1000f / duration) } else emptyList(),
                    animate = playing,
                    chapters = chapters,
                    durationMs = duration,
                    videoThumbnailUrl = video.thumbnailUrl,
                    storyboard = storyboard,
                    previewLabel = { f -> formatTimestamp((f * duration / 1000).toLong()) },
                    description = "Seek",
                    valueDescription = "${formatTimestamp(shown / 1000)} of ${formatTimestamp(duration / 1000)}",
                    trackColor = onMedia.copy(alpha = 0.35f), bufferedColor = onMedia.copy(alpha = 0.3f), tickColor = onMedia,
                    target = styles.lineTarget,
                    // The line itself starts and ends on the edge; its thumb has room beyond it.
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = styles.lineTarget / 2 - styles.line(full))
                        .padding(start = startEdge - LocalProgressStyle.current.metrics().endInset, end = endEdge - LocalProgressStyle.current.metrics().endInset).testTag("player.seek"),
                )
                val rowPlace = Modifier.align(Alignment.BottomEnd).padding(start = startEdge - around, end = endEdge - around, bottom = styles.row(full))
                if (!desktop) { if (failed == null || fullscreen) away(rowPlace) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (full && failed == null) {
                            if (onOpenComments != null) ControlButton({ touch(); onOpenComments() }, modifier = Modifier.testTag("player.comments")) { Icon(AppIcons.comment, "Comments", icon, tint = onMedia) }
                            speedButton()
                        }
                        fullscreenButton()
                    }
                } } else away(rowPlace.fillMaxWidth()) {
                    // With a mouse everything is in one line: playing on the left, settings on the right. A narrow picture loses the slider first, then the rest by use.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (failed == null) {
                            if (room >= 480.dp) skipButton(false, onPrevious)
                            ControlButton(togglePlay, enabled = active, haptic = playHaptic, modifier = Modifier.testTag("player.playPause")) { SwapIcon(playIcon, if (playing) "Pause" else "Play", onMedia, Modifier.size(styles.icon * 1.2f)) }
                            if (room >= 480.dp) skipButton(true, onNext)
                            ControlButton({ touch(); session.toggleMute() }, haptic = if (muted) HapticKind.TOGGLE_ON else HapticKind.TOGGLE_OFF, modifier = Modifier.testTag("player.mute")) {
                                SwapIcon(if (muted) AppIcons.mute else AppIcons.volume, if (muted) "Unmute" else "Mute", onMedia, icon)
                            }
                            val level = if (muted) 0f else volume
                            if (room >= 600.dp) Scrubber(
                                value = level, onPreview = { touches++ }, onCommit = { touch(); session.setVolume(it) }, modifier = Modifier.width(styles.volume + 20.dp).testTag("player.volume"),
                                description = "Volume", valueDescription = "${(level * 100).toInt()} percent", trackColor = onMedia.copy(alpha = 0.35f), fill = listOf(onMedia, onMedia), preview = false,
                                style = com.greenaltambe.vela.core.settings.ProgressStyle.LINE, lockGestures = false, target = styles.button,
                            )
                        }
                        Box(Modifier.weight(1f).padding(start = Spacing.xs)) { if (failed == null) timeLine(Modifier) }
                        if (failed == null) {
                            captionsButton()
                            if (room >= 540.dp) speedButton()
                            gearButton()
                        }
                        if (onOpenPanel != null) ControlButton({ touch(); onOpenPanel() }, modifier = Modifier.testTag("player.panel")) { Icon(AppIcons.panel, "Comments and chapters", icon, tint = onMedia) }
                        if (onToggleWide != null) ControlButton({ touch(); onToggleWide() }, modifier = Modifier.testTag("player.wide")) { Icon(AppIcons.wide, if (wide) "Leave the wide view" else "Wide view", icon, tint = if (wide) ExtraColors.activeOnMedia else onMedia) }
                        fullscreenButton()
                    }
                }
            }
        }

        // The skip prompt and the "skipped, Undo" notice outlive the controls, so they have a place of their own, which no button and no icon ever shares: above the
        // row of buttons at the right, and in a small picture in that row, between the time and the full screen button. While the line is dragged the picture of
        // where you are going has that room.
        if (controlsEnabled && preview == null) Box(
            Modifier.align(Alignment.BottomEnd).then(
                if (!overRow) Modifier.padding(start = startEdge, end = endEdge, bottom = aboveControls)
                else Modifier.padding(
                    start = startEdge + (if (showControls) with(density) { timeWidth.toDp() } else 0.dp), end = endEdge + (if (showControls && window != null) styles.icon + Spacing.smd else 0.dp), bottom = styles.row(full),
                ).height(styles.button),
            ).testTag("player.overlay"),
            contentAlignment = Alignment.CenterEnd,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides onMedia) { overlay() }
        }

        menu?.let { start ->
            val settings = @Composable {
                PlayerSettings(
                    host, PlayerOptions(autoplay, onAutoplayChange, repeat, onRepeatChange, captionStyle, onCaptionStyleChange, boost, onBoostChange), start,
                    // Over the end of the line, in line with it.
                    corner = with(density) { androidx.compose.ui.unit.IntOffset((place.right - endEdge.toPx()).toInt(), (place.bottom - (styles.line(full) + Spacing.md).toPx()).toInt()) },
                    beside = fullscreen, margins = PaddingValues(start = startEdge, end = maxOf(20.dp, if (beside) 0.dp else cutout.calculateEndPadding(direction) + Spacing.sm), top = Spacing.sm + cutout.calculateTopPadding(), bottom = Spacing.sm),
                    onStats = { showStats = true }, onDismiss = { menu = null },
                )
            }
            if (fullscreen) com.greenaltambe.vela.ui.theme.DarkTheme(settings) else settings()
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
    if (showStats) AlertDialog(
        onDismissRequest = { showStats = false },
        title = { Text("Stats for nerds") },
        text = { Text(statsText(stats, sessionState), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("player.stats")) },
        confirmButton = { TextButton(onClick = { showStats = false }) { Text("Close") } },
    )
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
    val sheet = VelaTheme.styles.sheet
    Column(verticalArrangement = Arrangement.spacedBy(sheet.gap)) {
        Box(
            Modifier.fillMaxWidth().height(72.dp).clip(sheet.groupShape)
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.onSurfaceVariant))).testTag("caption.preview"),
            contentAlignment = Alignment.Center,
        ) { CaptionBubble(sample, style, fullscreen = false, placedInBox = false, Modifier) }
        ChoiceTitle("Size")
        VelaChoiceTiles(com.greenaltambe.vela.core.settings.CaptionSize.entries.map { v -> VelaAction(v.label, selected = v == style.size, tag = "caption.size.${v.name.lowercase()}") { onChange(style.copy(size = v)) } }, columns = 4)
        ChoiceTitle("Background")
        VelaChoiceTiles(com.greenaltambe.vela.core.settings.CaptionBackground.entries.map { v -> VelaAction(v.label, selected = v == style.background, tag = "caption.background.${v.name.lowercase()}") { onChange(style.copy(background = v)) } }, columns = 3)
        VelaActionGroup(listOf(VelaAction("Use the creator's style", supporting = "Colours, bold and position", checked = style.creatorStyle, tag = "caption.creatorStyle") { onChange(style.copy(creatorStyle = !style.creatorStyle)) }))
    }
}

/** The name over a line of choices inside a menu. */
@Composable
private fun ChoiceTitle(text: String) =
    Text(text, Modifier.padding(start = Spacing.xs, top = Spacing.xs), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The height of a skip button with the room over it, which captions keep free. */
private val OVERLAY_ROOM = 48.dp
