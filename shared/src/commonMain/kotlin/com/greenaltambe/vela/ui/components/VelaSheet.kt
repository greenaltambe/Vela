@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.components

import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.AppIcons

/** Where the pointer last pressed, in window pixels: desktop sheets open there (next to the button that was clicked) instead of at a screen edge. */
object SheetAnchor { var last: androidx.compose.ui.unit.IntOffset? = null }

/** A card's wish to have its three-dot menu opened, from a right click anywhere on it. The menu itself follows [count]. */
class CardMenuRequest { var count by mutableStateOf(0) }

val LocalCardMenuRequest = compositionLocalOf<CardMenuRequest?> { null }

/** A right click on the card asks [request] for its menu. The click goes no further. */
fun Modifier.opensMenu(request: CardMenuRequest): Modifier = pointerInput(request) { onRightClick { request.count++ } }

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.onRightClick(action: () -> Unit) = awaitPointerEventScope {
    while (true) {
        val e = awaitPointerEvent(PointerEventPass.Initial)
        if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; action() }
    }
}

/** Holding this, or a right click on it, does [action], such as opening its menu; a plain press still does what it did. For what has no three dots of its own. [label] says it to screen readers. */
fun Modifier.onHold(label: String, action: () -> Unit): Modifier = composed {
    val latest by androidx.compose.runtime.rememberUpdatedState(action)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    semantics { onLongClick(label) { latest(); true } }
        .pointerInput(Unit) { onRightClick { latest() } }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // Null when the finger still rests where it came down by then.
                val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                    true
                }
                if (ended == null) {
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    latest()
                    // Letting go is not a press.
                    do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                }
            }
        }
}

/** Remembers where the pointer last pressed (see [SheetAnchor]). Observes only: nothing is consumed. */
fun Modifier.trackSheetAnchor(): Modifier = composed {
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    this.onGloballyPositioned { origin = it.positionInWindow() }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.type == PointerEventType.Press) e.changes.firstOrNull()?.position?.let { p -> SheetAnchor.last = androidx.compose.ui.unit.IntOffset((origin.x + p.x).toInt(), (origin.y + p.y).toInt()) }
            }
        }
    }
}

/** True inside a sheet that is drawn as a side panel (landscape, wide windows): menu rows there are compact and need no entrance animation. */
val LocalSheetPanel = compositionLocalOf { false }

/** Whether a sheet is a side panel in a window of this size: when the window is wider than tall (a phone turned sideways, a desktop window). */
fun sheetIsPanel(widthPx: Int, heightPx: Int): Boolean = widthPx > heightPx

/** The most height a list inside a sheet should take: [max], and never more than about half of the window (a landscape phone is under 400 dp tall). */
@Composable
fun sheetListMaxHeight(max: Dp = 420.dp, /** Of the window. */ share: Float = 0.55f): Dp {
    val h = LocalWindowInfo.current.containerSize.height
    val half = with(LocalDensity.current) { (h * share).toDp() }
    return if (h <= 0) max else minOf(max, half.coerceAtLeast(160.dp))
}

/**
 * The app's one sheet. Portrait: Material's modal bottom sheet with the extra-large top corners, a tonal container, Material's drag handle and no
 * half-open stop (a half-height first stop hid the bottom of long sheets until dragged). Landscape and wide windows (wider than tall): a side panel on
 * the end edge, full height, 320-400 dp wide, with a visible Close button, so the video stays in view and the sheet never covers the whole screen.
 * Every sheet in the app goes through here so they look and move alike. [title] names the panel for screen readers.
 */
@Composable
fun VelaSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val size = LocalWindowInfo.current.containerSize
    if (!sheetIsPanel(size.width, size.height)) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            modifier = modifier,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
            containerColor = VelaTheme.surfaces.floating,
            contentColor = MaterialTheme.colorScheme.onSurface,
            dragHandle = { SheetHandle() },
            content = content,
        )
        return
    }
    if (LocalVelaPlatform.current.pointer) { AnchoredCard(onDismiss, modifier, title, content); return }
    val density = LocalDensity.current
    val panelWidth = with(density) { (size.width * 0.38f).toDp() }.coerceIn(320.dp, 400.dp)
    val motion = LocalMotion.current
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        ) {
            AnimatedVisibility(
                visible, Modifier.align(Alignment.CenterEnd),
                enter = if (motion.reduced) fadeIn() else slideInHorizontally { it } + fadeIn(),
            ) {
                // A fixed radius (the theme's extra-large corner can be much bigger and cut into the title); content keeps that much room above and below.
                val panelShape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                Box(
                    modifier.width(panelWidth).fillMaxHeight()
                        .clip(panelShape)
                        .background(VelaTheme.surfaces.floating)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End))
                        .imePadding()
                        .semantics { if (title != null) paneTitle = title },
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalSheetPanel provides true) {
                        // The rounded start corners clip what is drawn there, so the content keeps a corner's radius of room above and below.
                        Column(Modifier.fillMaxSize().padding(top = 28.dp, bottom = 28.dp), content = content)
                    }
                    IconButton(onDismiss, Modifier.align(Alignment.TopEnd).size(48.dp).testTag("sheet.close")) { Icon(AppIcons.close, "Close") }
                }
            }
        }
    }
}

/**
 * The pull bar of every sheet, and of the panels inside a page. The room above it and below it is the sheet's inner padding, the same as at the sides, so the content
 * under it starts without a top margin of its own. Material's own has 22 dp on both sides, which is more height than a menu can spare.
 */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.sheet
    Box(modifier.fillMaxWidth().padding(vertical = s.padding), contentAlignment = Alignment.Center) {
        Box(Modifier.size(s.handle).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), VelaTheme.styles.button.shape).testTag("sheet.handle"))
    }
}

/**
 * Desktop: a floating card next to where the pointer last pressed, so a menu opens under the mouse instead of at the far edge. It opens upward when
 * the click was in the lower half (the player's buttons), downward otherwise, and is kept inside the window. Esc or a click outside closes it.
 */
@Composable
private fun AnchoredCard(onDismiss: () -> Unit, modifier: Modifier, title: String?, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val gap = with(density) { 8.dp.roundToPx() }
    val maxHeight = with(density) { (window.height * 0.8f).toDp() }
    val anchor = SheetAnchor.last
    val provider = remember(anchor, window) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val at = anchor ?: IntOffset(windowSize.width / 2, windowSize.height / 2)
                val x = (at.x - popupContentSize.width / 2).coerceIn(gap, (windowSize.width - popupContentSize.width - gap).coerceAtLeast(gap))
                val above = at.y > windowSize.height / 2
                val y = (if (above) at.y - popupContentSize.height - gap else at.y + gap).coerceIn(gap, (windowSize.height - popupContentSize.height - gap).coerceAtLeast(gap))
                return IntOffset(x, y)
            }
        }
    }
    val motion = LocalMotion.current
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    Popup(provider, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        AnimatedVisibility(visible, enter = if (motion.reduced) fadeIn() else fadeIn() + scaleIn(initialScale = 0.96f)) {
            androidx.compose.material3.Surface(
                modifier.width(360.dp).heightIn(max = maxHeight).semantics { if (title != null) paneTitle = title },
                shape = MaterialTheme.shapes.large, color = VelaTheme.surfaces.floating, contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 12.dp, tonalElevation = 0.dp,
            ) {
                Box {
                    androidx.compose.runtime.CompositionLocalProvider(LocalSheetPanel provides true) {
                        // The content brings the rest of the room under it, so the last row is as far from the edge as from the sides.
                        Column(Modifier.padding(top = Spacing.lg, bottom = Spacing.sm), content = content)
                    }
                    IconButton(onDismiss, Modifier.align(Alignment.TopEnd).size(48.dp).testTag("sheet.close")) { Icon(AppIcons.close, "Close") }
                }
            }
        }
    }
}
