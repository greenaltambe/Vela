package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onSizeChanged
import com.greenaltambe.vela.ui.components.LocalPlayerGestureLock
import com.greenaltambe.vela.ui.components.PlayerGestureLock
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.nav.frostedArea
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.library.formatTimestamp
import androidx.compose.foundation.border
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.screens.VideoScreen
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Unified, persistent video player overlay (Sheet).
 * Coordinates seamless GPU morphing between:
 * - Collapsed (Miniplayer bar or PiP card, progress == 0f)
 * - Expanded (Full video screen, progress == 1f)
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerSheet(
    services: AppServices,
    navigator: Navigator,
    sheetState: PlayerSheetState,
    modifier: Modifier = Modifier,
    /** Where the bar has set aside room for the card; the card sits there, so it follows the bar (shrinking, placement, gap). */
    miniSlot: com.greenaltambe.vela.ui.nav.MiniSlot? = null,
    /** Translucent bars: the mini player's card shows the page under it, blurred where there is a [backdrop] to take it from. */
    frosted: Boolean = false,
    backdrop: com.greenaltambe.vela.ui.nav.BarBackdrop? = null,
    /** Any press on the sheet, also one that a button in it takes. */
    onPress: () -> Unit = {},
) {
    val pressed by androidx.compose.runtime.rememberUpdatedState(onPress)
    val video = sheetState.currentVideo ?: return
    val host = com.greenaltambe.vela.ui.nav.LocalTabPlayer.current?.host ?: services.player ?: return
    // Only what changes the mini player's look is read in composition (playing or not); the position is read when the bar is drawn, so a tick every
    // half second does not recompose the whole sheet.
    val controllerFlow = host.controllerState.collectAsState()
    val miniPlaying by remember(controllerFlow) { androidx.compose.runtime.derivedStateOf { controllerFlow.value.status == PlaybackStatus.PLAYING } }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // The viewer's choice (per device) of how the video looks minimised: the bar on the navigation, or a floating window they can drag and resize.
    val floating = rememberFloatingMini(services)
    val pip = sheetState.pip
    val pipStyle = VelaTheme.styles.floatingVideo
    val cardStyle = VelaTheme.styles.miniBar
    val cardSize = com.greenaltambe.vela.ui.designsystem.rememberMiniPlayerSize()
    val restShape = if (floating) pipStyle.shape else cardStyle.shape
    val restShadow = if (floating) pipStyle.shadow else cardStyle.shadow
    val windowControls = LocalWindowControls.current
    val windowInfo = LocalWindowInfo.current
    val isFullscreen = windowControls?.isFullscreen == true

    // Intercept back button when sheet is expanded
    PlatformBackHandler(enabled = sheetState.isExpanded && !isFullscreen) {
        sheetState.collapse()
    }

    // Opening the mini player (swipe up or tap) while the phone is sideways goes straight to fullscreen: the cramped landscape page is never wanted there.
    val landscapeNow = androidx.compose.runtime.rememberUpdatedState(windowInfo.containerSize.width > windowInfo.containerSize.height)
    val desktopWindow = com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer // a desktop window is always wider than tall; that is not "phone turned sideways"
    val controlsNow = androidx.compose.runtime.rememberUpdatedState(windowControls)
    LaunchedEffect(sheetState) {
        var wasOpen = sheetState.progress > 0.5f
        androidx.compose.runtime.snapshotFlow { sheetState.progress }.collect { p ->
            if (p > 0.99f && !wasOpen && landscapeNow.value && controlsNow.value?.isFullscreen == false && !desktopWindow) controlsNow.value?.toggleFullscreen()
            if (p > 0.99f) wasOpen = true else if (p < 0.5f) wasOpen = false
        }
    }

    // The area the sheet fills, not the window: on desktop a tab strip sits above the app, so the window is taller than the page.
    var areaSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val winW = (if (areaSize.width > 0) areaSize.width else windowInfo.containerSize.width).toFloat().coerceAtLeast(100f)
    val winH = (if (areaSize.height > 0) areaSize.height else windowInfo.containerSize.height).toFloat().coerceAtLeast(100f)
    androidx.compose.runtime.SideEffect { sheetState.windowHeightPx = winH; sheetState.windowWidthPx = winW }
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val haptics = rememberPlayerHaptics()
    val bottomInsetPx = WindowInsets.safeDrawing.getBottom(density).toFloat()
    val topInsetPx = (if (com.greenaltambe.vela.ui.LocalStatusBarTaken.current) 0 else WindowInsets.safeDrawing.getTop(density)).toFloat()

    // Progress is NOT read here: reading it in composition recomposed this sheet and the whole video page on every animation frame. It is read
    // in the layout / draw lambdas below (and through the coarse flags), so a frame only re-measures and redraws.
    val cardHeightPx = with(density) { cardSize.height.toPx() }
    val cardMarginPx = with(density) { cardStyle.margin.toPx() }

    // The mini player is a card above the navigation bar: the shell sets aside its room (a strip over the page) and tells us where it is, so the
    // sheet needs to know nothing of the bar, with a side bar or without. Before the first layout it lies along the bottom edge.
    val sizeClass = com.greenaltambe.vela.ui.layout.LocalWindowSize.current
    // On a wide window the open page sits beside the rail (the same strip's left and width, and what folding the bar frees); in fullscreen, or on a phone, it covers the window.
    val beside = sizeClass != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT && !isFullscreen && !com.greenaltambe.vela.ui.layout.LocalPhoneSideways.current
    var rootLeftPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var rootTopPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val slot = miniSlot
    // The strip the shell keeps beside the rail (or the whole window on a phone): where the open page sits, and where the floating window may roam.
    val slotLeftNow = { if (slot != null && slot.isSet) slot.left - rootLeftPx else 0f }
    val slotWidthNow = { if (slot != null && slot.isSet) slot.width else winW }
    // Floating window: its size and place come from [pip]; at most 60% of the strip wide.
    val pipMarginPx = with(density) { pipStyle.margin.toPx() }
    val pipWNow = { with(density) { pip.width(pipStyle.minWidth.value, minOf((slotWidthNow() * 0.6f).toDp(), pipStyle.maxWidth).value, pipStyle.width.value).dp.toPx() } }
    val pipHNow = { pipWNow() * 9f / 16f }
    val pipArea = { Rect(slotLeftNow(), 0f, slotLeftNow() + slotWidthNow(), winH) }
    val pipBounds = { Rect(slotLeftNow() + pipMarginPx, topInsetPx + pipMarginPx, slotLeftNow() + slotWidthNow() - pipMarginPx, winH - bottomInsetPx - pipMarginPx) }
    val pipPosNow = { pip.position(pipWNow(), pipHNow(), pipBounds(), pipArea()) }

    val cardLeftNow = { if (floating) pipPosNow().x else slotLeftNow() + cardMarginPx }
    val cardTopNow = { if (floating) pipPosNow().y else if (slot != null && slot.isSet) slot.top - rootTopPx else winH - bottomInsetPx - cardHeightPx - cardMarginPx }
    val cardWidthNow = { if (floating) pipWNow() else slotWidthNow() - cardMarginPx * 2 }
    val cardHeightNow = { if (floating) pipHNow() else cardHeightPx }
    val expandedXNow = { if (beside) slotLeftNow() - (slot?.reclaimed ?: 0f) else 0f }
    val expandedWNow = { if (beside) slotWidthNow() + (slot?.reclaimed ?: 0f) else winW }

    // Each is a function of the progress `p` (0 collapsed .. 1 expanded); called from layout/draw lambdas only. The same morph for the bar and the window.
    val sheetXAt = { p: Float -> cardLeftNow() * (1f - p) + expandedXNow() * p }
    val sheetYAt = { p: Float -> cardTopNow() * (1f - p) }
    val sheetWAt = { p: Float -> cardWidthNow() + (expandedWNow() - cardWidthNow()) * p }
    val sheetHAt = { p: Float -> cardHeightNow() + (winH - cardHeightNow()) * p }
    val progressNow = { sheetState.progress.coerceIn(0f, 1f) }
    val backgroundExpanded = MaterialTheme.colorScheme.background
    val backgroundCollapsed = VelaTheme.surfaces.floating
    val translucentMini = frosted && !floating
    val cardPicture = with(density) { val w = cardSize.picture.width.toPx(); val h = cardSize.picture.height.toPx(); val x = cardStyle.padding.toPx(); val y = (cardHeightPx - h) / 2; Rect(x, y, x + w, y + h) }
    val playedNow = { controllerFlow.value.let { c -> if (c.durationMs > 0) (c.positionMs.toFloat() / c.durationMs).coerceIn(0f, 1f) else 0f } }
    val atRest = { progressNow() <= AT_REST }
    val togglePlay = { if (miniPlaying) host.session.pause() else host.session.play() }
    // Coarse flag: composition only changes when it flips, not on every frame in between.
    val showCardControls by remember(sheetState) { derivedStateOf { sheetState.progress < 0.6f } }

    // Gesture handler attached ONLY to the sheet container (never to full screen when collapsed)
    val controlsForGesture = androidx.compose.runtime.rememberUpdatedState(windowControls)
    // The seek bar tells every other gesture of the player to keep out while a finger is on it (see PlayerGestureLock).
    val gestureLock = remember { PlayerGestureLock() }
    var sheetRoot by remember { mutableStateOf(Offset.Zero) }
    var areaRoot by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(winW, winH, isFullscreen, floating) { sheetState.dragged = false } // the gesture below starts over with these, without its end
    val gestureModifier = Modifier.onGloballyPositioned { sheetRoot = it.positionInRoot() }.pointerInput(winW, winH, isFullscreen, floating) {
        var startProgress = 0f
        var startWindowY = 0f
        var isDragging = false
        val tracker = VelocityTracker()
        val swipeTracker = VelocityTracker()

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val currentP = sheetState.progress
            // The finger is on / right beside the seek bar (it locks at once, before this parent sees the touch): this is not a sheet drag. NOTE: a
            // consumed DOWN is not a reason to drop it: the picture's own tap detector consumes every down, and swiping that picture must still work.
            if (gestureLock.isLocked(down.uptimeMillis) || gestureLock.onBar(sheetRoot + down.position, with(density) { PlayerGestureLock.BAND_DP.dp.toPx() })) return@awaitEachGesture

            // The floating window (page closed): drag it anywhere and it settles into the nearest corner; start on the grip to resize it. A tap is the overlay's.
            if (floating && currentP < 0.15f && !isFullscreen) {
                if (sheetState.slideY > 50f) return@awaitEachGesture
                val w = pipWNow(); val h = pipHNow()
                val grab = down.position
                // Dragging an edge or a corner makes it bigger or smaller (the sides opposite stay put), dragging anywhere else moves it.
                val grip = with(density) { pipGrip(grab, w, h, pipStyle.edge.toPx(), pipStyle.corner.toPx()) }
                val origin = { sheetRoot - areaRoot }
                val start = origin()
                val keepsRight = grip.left || (!grip.right && pip.corner.right)
                val keepsBottom = grip.top || (!grip.bottom && pip.corner.bottom)
                val fixed = start + Offset(if (keepsRight) w else 0f, if (keepsBottom) h else 0f)
                val pipTracker = VelocityTracker()
                var started = false
                val slop = with(density) { 6.dp.toPx() }
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!started && change.isConsumed) break
                    val pointer = origin() + change.position
                    if (!change.pressed) {
                        if (started) {
                            val v = if (grip.none) pipTracker.calculateVelocity() else androidx.compose.ui.unit.Velocity.Zero
                            pip.release(v.x, v.y, pipWNow(), pipHNow(), pipBounds(), pipArea())
                        }
                        break
                    }
                    if (!started && (change.position - grab).getDistance() > slop) started = true
                    if (started) {
                        change.consume()
                        if (grip.none) { pipTracker.addPosition(change.uptimeMillis, pointer); pip.moveTo(pointer - grab, pipWNow(), pipHNow(), pipBounds()) }
                        else {
                            // The edge keeps the distance to the pointer it was taken hold of at.
                            val atX = pointer.x + (if (grip.right) w - grab.x else -grab.x); val atY = pointer.y + (if (grip.bottom) h - grab.y else -grab.y)
                            val byX = abs(atX - fixed.x); val byY = abs(atY - fixed.y) * 16f / 9f
                            pip.resizeTo(with(density) { (if (!grip.top && !grip.bottom) byX else if (!grip.left && !grip.right) byY else (byX + byY) / 2f).toDp().value })
                            val nw = pipWNow(); val nh = pipHNow()
                            pip.moveTo(Offset(if (keepsRight) fixed.x - nw else fixed.x, if (keepsBottom) fixed.y - nh else fixed.y), nw, nh, pipBounds())
                        }
                    }
                }
                return@awaitEachGesture
            }

            // Fullscreen has its own gestures (swipe down leaves it); the sheet must not also drag the page down under it.
            val canDrag = if (isFullscreen) {
                false
            } else if (currentP > 0.6f) {
                // Expanded: drag down from the picture, or just under it.
                sheetState.openPicture.let { down.position.x >= it.left && down.position.x <= it.right && down.position.y <= it.bottom + with(density) { 32.dp.toPx() } }
            } else {
                // Collapsed card: anywhere on the card
                true
            }

            if (!canDrag || sheetState.slideY > 50f) return@awaitEachGesture

            fun currentSheetY(): Float = cardTopNow() * (1f - sheetState.progress)

            startProgress = currentP
            // Swiping the collapsed bar away: sideways or down. The finger's place is measured as if the bar were not moving (it moves with the finger).
            var swiping = false
            val startRawX = down.position.x + sheetState.swipeX.value
            val startRawY = down.position.y + sheetState.swipeY.value
            swipeTracker.resetTracking()
            startWindowY = down.position.y + currentSheetY()
            isDragging = false
            tracker.resetTracking()
            tracker.addPosition(down.uptimeMillis, Offset(down.position.x, startWindowY))

            // Moves slightly faster than fingers (1 / 0.82 = 1.22x finger speed)
            val dragRangePx = (cardTopNow() - topInsetPx).coerceAtLeast(100f) * 0.82f
            val touchSlop = with(density) { 8.dp.toPx() }

            var lastTotal = 0f
            var settles = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                val nowWindowY = change.position.y + currentSheetY()
                val rawX = change.position.x + sheetState.swipeX.value
                val rawY = change.position.y + sheetState.swipeY.value
                val swipeDx = rawX - startRawX
                val swipeDy = rawY - startRawY

                // Something else took the gesture before it became a drag (a child consumed it, the seek bar got a finger): drop it.
                if (!isDragging && (change.isConsumed || gestureLock.isLocked(change.uptimeMillis))) break
                if (isDragging && gestureLock.active) break

                if (!change.pressed) {
                    if (swiping) {
                        val v = swipeTracker.calculateVelocity()
                        val dxEnd = rawX - startRawX; val dyEnd = rawY - startRawY
                        val leaving = sheetState.releaseSwipe(
                            dxEnd, dyEnd, v.x, v.y, thresholdX = winW * 0.3f, thresholdY = with(density) { 56.dp.toPx() },
                            onClosed = { closed -> toasts.show("Player closed") { sheetState.reopen(closed) } },
                        )
                        if (leaving) haptics.click()
                        break
                    }
                    if (isDragging) {
                        val vY = tracker.calculateVelocity().y
                        // On the open video page, a firm swipe UP on the picture turns it fullscreen (landscape). Down still minimises (below).
                        val swipedUp = startProgress > 0.9f && !gestureLock.isLocked(change.uptimeMillis) && (lastTotal < -with(density) { 72.dp.toPx() } || vY < -1500f)
                        if (swipedUp && controlsForGesture.value?.isFullscreen == false) controlsForGesture.value?.toggleFullscreen()
                        else { settles = true; sheetState.settle(vY) }
                    }
                    break
                }

                if (!isDragging && !swiping && startProgress < 0.15f && (abs(swipeDx) > touchSlop || swipeDy > touchSlop)) {
                    // Down or sideways takes the bar away; up is the existing drag that opens it.
                    if (abs(swipeDx) > abs(swipeDy) || swipeDy > 0f) swiping = true
                }
                if (swiping) {
                    change.consume()
                    swipeTracker.addPosition(change.uptimeMillis, Offset(rawX, rawY))
                    scope.launch { sheetState.dragSwipe(swipeDx, swipeDy) }
                    continue
                }

                tracker.addPosition(change.uptimeMillis, Offset(change.position.x, nowWindowY))
                val totalDragY = nowWindowY - startWindowY
                lastTotal = totalDragY

                if (!isDragging && abs(totalDragY) > touchSlop) {
                    isDragging = true
                }

                if (isDragging) {
                    change.consume()
                    val newP = (startProgress - totalDragY / dragRangePx).coerceIn(0f, 1f)
                    sheetState.dragged = true
                    scope.launch { sheetState.snapProgress(newP) }
                }
            }
            if (!settles) sheetState.dragged = false
        }
    }

    // Outer Box: pure transparent wrapper with NO touch consumption
    Box(modifier.fillMaxSize().onSizeChanged { areaSize = it }.onGloballyPositioned { rootTopPx = it.positionInWindow().y; areaRoot = it.positionInRoot() }) {
        // Morphing Sheet Box: exactly sized and positioned, only absorbs touches within its bounds
        Box(
            Modifier
                .offset { val p = progressNow(); IntOffset((sheetXAt(p) + sheetState.swipeX.value).roundToInt(), (sheetYAt(p) + sheetState.slideY + sheetState.swipeY.value).roundToInt()) }
                .layout { measurable, _ ->
                    val p = progressNow()
                    val w = sheetWAt(p).roundToInt().coerceAtLeast(0)
                    val h = sheetHAt(p).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    clip = true; alpha = sheetState.swipeAlpha()
                    // The card and the floating window have rounded corners and a shadow that fade as they open into the page.
                    val q = 1f - progressNow()
                    shape = RoundedCornerShape(restShape.topStart.toPx(size, this) * q)
                    // A see-through card has none: it would show through as a dark edge.
                    shadowElevation = if (translucentMini) 0f else restShadow.toPx() * q
                    ambientShadowColor = com.greenaltambe.vela.ui.theme.FloatingShadowColor; spotShadowColor = com.greenaltambe.vela.ui.theme.FloatingShadowColor
                }
                .drawBehind { if (progressNow() > 0.4f) drawRect(backgroundExpanded) else if (!translucentMini || progressNow() > FROSTED_UNTIL) drawRect(backgroundCollapsed) }
                .pointerInput(Unit) {
                    awaitPointerEventScope { while (true) if (awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).type == androidx.compose.ui.input.pointer.PointerEventType.Press) pressed() }
                }
                .then(gestureModifier)
                // Collapsed, the sheet is the mini player: named as such for the tests and for accessibility tooling.
                .then(if (sheetState.isCollapsed) Modifier.testTag(com.greenaltambe.vela.ui.look.ComponentIds.MINI_PLAYER) else Modifier)
        ) {
            // The card's own background while the bars are see-through. Once it starts to open it is solid: blurring something that grows is slow.
            if (translucentMini && showCardControls) Box(Modifier.matchParentSize().graphicsLayer { alpha = if (progressNow() <= FROSTED_UNTIL) 1f else 0f }.frostedArea(backdrop, backgroundCollapsed))
            // LAYER 0: The persistent VideoScreen with the live video surface
            androidx.compose.runtime.CompositionLocalProvider(LocalPlayerGestureLock provides gestureLock) {
                androidx.compose.runtime.key(navigator.pageRefresh) { VideoScreen(
                    services = services,
                    navigator = navigator,
                    video = video,
                    startSeconds = sheetState.startSeconds,
                    sheetProgress = progressNow,
                    onBack = { sheetState.collapse() },
                    onExpand = { sheetState.expand() },
                    modifier = Modifier.fillMaxSize(),
                    pageWidthPx = expandedWNow(),
                    pageHeightPx = winH,
                    miniPicture = { if (floating) Rect(0f, 0f, pipWNow(), pipHNow()) else cardPicture },
                    miniCorner = if (floating) 0.dp else cardStyle.pictureRadius, skips = sheetState.skips,
                ) }
            }

            if (showCardControls) Box(Modifier.matchParentSize().graphicsLayer { val gone = if (floating) 0.6f else WORDS_UNTIL; alpha = ((gone - progressNow()) / gone).coerceIn(0f, 1f) }) {
                if (floating) FloatingPipOverlay(
                    video = video, playing = miniPlaying, progress = playedNow, hasNext = sheetState.skips.hasNext,
                    onExpand = { sheetState.expand() }, onToggle = togglePlay, onClose = { sheetState.dismiss() }, onPrevious = sheetState::skipPrevious, onNext = sheetState::skipNext, atRest = atRest,
                ) else {
                    // In a dark theme the shadow does not show, and over a light page the edge helps too. The progress line lies on it.
                    Box(Modifier.matchParentSize().border(VelaTheme.cardBorder, cardStyle.shape))
                    com.greenaltambe.vela.ui.designsystem.VelaMiniPlayerContent(
                        video.title, video.channelName, miniPlaying, playedNow, onOpen = { sheetState.expand() }, onToggle = togglePlay, onClose = { sheetState.dismiss() }, size = cardSize, atRest = atRest,
                        more = com.greenaltambe.vela.ui.designsystem.MiniPlayerMore(sheetState::skipPrevious, if (sheetState.skips.hasNext) sheetState::skipNext else null, { sheetState.expand() }) { MiniTime(controllerFlow) },
                    )
                }
            }
        }
    }
}

/** How far the card may have opened and still be see-through. */
private const val FROSTED_UNTIL = 0.02f

/** The progress line belongs to the closed card: it is gone with the first movement. */
private const val AT_REST = 0.005f

/** The card's words and buttons are gone before the growing picture reaches them. */
private const val WORDS_UNTIL = 0.1f

/** The position and the length, on a wide mini player. Its own composable, so that a tick recomposes nothing else. */
@Composable
private fun MiniTime(controller: androidx.compose.runtime.State<com.greenaltambe.vela.player.PlayerState>) {
    val text by remember(controller) { derivedStateOf { controller.value.let { c -> if (c.durationMs <= 0) "" else "${formatTimestamp(c.positionMs / 1000)} / ${formatTimestamp(c.durationMs / 1000)}" } } }
    Text(text, Modifier.testTag("mini.time"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
}
