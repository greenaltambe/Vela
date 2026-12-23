package com.greenaltambe.vela.ui.components

import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

/**
 * A row that scrolls sideways. A finger does it everywhere; on desktop, where a mouse wheel only goes up and down, the row can also be dragged
 * with the mouse, follows a sideways swipe (a vertical wheel or swipe scrolls the page, not the row), and shows round arrows at its ends while there is more to see that way.
 */
@Composable
fun HScrollRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(Spacing.sm),
    /** Room before the first and after the last item; with a row that runs through the screen's side gutters it is the gutter, so items start in line with the page. */
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    /** A swipe settles on a card (the next one peeks in at the edge), instead of coasting to any position. */
    snap: Boolean = false,
    state: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val desktop = LocalVelaPlatform.current.pointer
    val scope = rememberCoroutineScope()
    Box(modifier) {
        LazyRow(
            Modifier.fillMaxWidth().then(if (desktop) Modifier.sideScrollByPointer(state, scope, 60f) else Modifier),
            userScrollEnabled = !desktop,
            state = state, horizontalArrangement = horizontalArrangement, contentPadding = contentPadding, content = content,
            flingBehavior = if (snap) androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state) else androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(),
        )
        if (desktop) {
            fun page(forward: Boolean) = scope.launch { state.animateScrollBy((if (forward) 1 else -1) * state.layoutInfo.viewportSize.width * 0.8f) }
            // A row that bleeds to the window's edges has its ends outside the page: the arrows sit inside the padding the row keeps there.
            val ltr = androidx.compose.ui.unit.LayoutDirection.Ltr
            val startInset = contentPadding.calculateStartPadding(ltr); val endInset = contentPadding.calculateEndPadding(ltr)
            if (state.canScrollBackward) RowArrow(AppIcons.chevronLeft, "Scroll left", Modifier.align(Alignment.CenterStart).padding(start = startInset)) { page(false) }
            if (state.canScrollForward) RowArrow(AppIcons.chevronRight, "Scroll right", Modifier.align(Alignment.CenterEnd).padding(end = endInset)) { page(true) }
        }
    }
}

/**
 * A horizontal scrollable Row container (e.g. for action pill buttons).
 * On Android, supports smooth touch drag and fling with edge fade indicators.
 * On Desktop, supports mouse dragging, direct mouse-wheel scrolling without trapping the wheel, and floating Left/Right chevron arrow buttons with gradient scrims.
 */
@Composable
fun HScrollableRow(
    modifier: Modifier = Modifier,
    rowModifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(Spacing.sm),
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val desktop = LocalVelaPlatform.current.pointer
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (desktop) Modifier.sideScrollByPointer(scrollState, scope, 45f) else Modifier)
                .horizontalScroll(scrollState, enabled = !desktop)
                .padding(vertical = Spacing.xs)
                .then(rowModifier),
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = verticalAlignment,
            content = content
        )

        if (desktop) {
            val stepPx = with(density) { 200.dp.toPx() }
            AnimatedVisibility(
                visible = scrollState.canScrollBackward,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(end = Spacing.md, start = Spacing.xs),
                    contentAlignment = Alignment.CenterStart
                ) {
                    RowArrow(AppIcons.chevronLeft, "Scroll left") {
                        scope.launch { scrollState.animateScrollBy(-stepPx) }
                    }
                }
            }

            AnimatedVisibility(
                visible = scrollState.canScrollForward,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                        .padding(start = Spacing.md, end = Spacing.xs),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    RowArrow(AppIcons.chevronRight, "Scroll right") {
                        scope.launch { scrollState.animateScrollBy(stepPx) }
                    }
                }
            }
        } else {
            AnimatedVisibility(
                visible = scrollState.canScrollBackward,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(20.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background,
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            AnimatedVisibility(
                visible = scrollState.canScrollForward,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .width(20.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun RowArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.padding(horizontal = Spacing.xs).size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface)
    }
}


/**
 * Desktop: moves a sideways row with the pointer, and only sideways. A touchpad's two-finger swipe to the side (or shift + wheel, which some
 * systems report as a vertical wheel with Shift held) scrolls the row; a mouse drag does too. A plain vertical wheel or swipe is left untouched, so it
 * scrolls the page even with the pointer over the row. The row's own scrolling is switched off ([userScrollEnabled] false / horizontalScroll disabled)
 * so nothing else reacts to the wheel; this is the only way it moves with a pointer. [perNotch] is how far one wheel unit goes.
 */
internal fun Modifier.sideScrollByPointer(state: androidx.compose.foundation.gestures.ScrollableState, scope: kotlinx.coroutines.CoroutineScope, perNotch: Float): Modifier = this
    .pointerInput(state) { detectDragGestures { change, drag -> change.consume(); scope.launch { state.scrollBy(-drag.x) } } }
    .pointerInput(state) {
        // A swipe arrives as many small steps. They are added up and the row glides after them, instead of jumping once for each.
        var left = 0f
        var glide: Job? = null
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.first()
                val delta = change.scrollDelta
                val dx = when {
                    abs(delta.x) > abs(delta.y) -> delta.x
                    event.keyboardModifiers.isShiftPressed -> delta.y
                    else -> 0f
                }
                val moves = dx != 0f && ((dx > 0f && state.canScrollForward) || (dx < 0f && state.canScrollBackward))
                if (!moves) continue
                event.changes.forEach { it.consume() }
                if (left * dx < 0f) left = 0f // turned around: the way back starts at once
                left += dx * perNotch
                if (glide?.isActive == true) continue
                glide = scope.launch {
                    try {
                        state.scroll {
                            var last = withFrameNanos { it }
                            while (abs(left) > 0.5f) {
                                val now = withFrameNanos { it }
                                val step = left * (1f - exp(-(now - last) / GLIDE_NANOS))
                                last = now
                                left -= step
                                if (step != 0f && scrollBy(step) == 0f) break // the end of the row
                            }
                        }
                    } finally { left = 0f } // also when a drag or an arrow takes over
                }
            }
        }
    }

/** How quickly a row catches up with a swipe: after this long about a third of the way is left. */
private const val GLIDE_NANOS = 45_000_000f
