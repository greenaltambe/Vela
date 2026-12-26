package com.greenaltambe.vela.ui.look

import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Snackbar
import com.greenaltambe.vela.ui.theme.MotionTokens
import com.greenaltambe.vela.ui.theme.LocalMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Stable
import kotlinx.coroutines.delay

/**
 * The single source of animation numbers (brief section 6): durations 90/160/240/360 ms, three spring feels, two easings, all from
 * [MotionTokens]. Nothing else in the app spells a duration or a spring. With [MotionTokens.reduced] (Reduce motion or Performance
 * mode) durations shrink and the springs lose their bounce.
 */
object VelaMotion {
    enum class Level { PRESS, QUICK, STANDARD, SLOW }

    fun durationMs(m: MotionTokens, level: Level): Int =
        (m.durationsMs[level.ordinal] * if (m.reduced) m.reducedFactor else 1f).toInt().coerceAtLeast(1)

    fun <T> tween(m: MotionTokens, level: Level = Level.STANDARD, emphasized: Boolean = false): FiniteAnimationSpec<T> =
        tween(durationMs(m, level), easing = if (emphasized) FastOutSlowInEasing else androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))

    private fun <T> springOf(p: List<Float>, m: MotionTokens): FiniteAnimationSpec<T> =
        if (m.reduced) tween(durationMs(m, Level.QUICK)) else spring(dampingRatio = p[0], stiffness = p[1])

    fun <T> snappy(m: MotionTokens) = springOf<T>(m.snappy, m)
    fun <T> standard(m: MotionTokens) = springOf<T>(m.standard, m)
    fun <T> bouncy(m: MotionTokens) = springOf<T>(m.bouncy, m)

    /** Delay before list item [index] fades in on first load; 0 when motion is reduced, and capped so a long list never waits. */
    fun staggerDelayMs(m: MotionTokens, index: Int): Int = if (m.reduced) 0 else (index.coerceAtMost(MAX_STAGGERED) * m.staggerMs)

    const val MAX_STAGGERED = 8

    /**
     * The one page transition, for every page change (tabs, pushed pages, Back, the search page, the Settings detail pane): the new page fades
     * in while sliding [toward] it by a fifth of its width (at most [maxShiftPx]), the old one fades out a little faster sliding half as far the
     * other way. [toward]: 1 forward (a push, a later tab), -1 back (Back, an earlier tab), 0 the same place (a replace): a cross-fade only.
     * Reduced motion: always the cross-fade, with the shortened durations.
     */
    fun pageTransition(m: MotionTokens, toward: Int, maxShiftPx: Int): androidx.compose.animation.ContentTransform {
        val way = if (m.reduced) 0 else toward
        fun shift(width: Int) = minOf(width / 5, maxShiftPx)
        val enter = androidx.compose.animation.fadeIn(tween(m, Level.STANDARD)) +
            androidx.compose.animation.slideInHorizontally(tween(m, Level.STANDARD)) { w -> way * shift(w) }
        val exit = androidx.compose.animation.fadeOut(tween(m, Level.QUICK)) +
            androidx.compose.animation.slideOutHorizontally(tween(m, Level.STANDARD)) { w -> -way * shift(w) / 2 }
        return androidx.compose.animation.ContentTransform(enter, exit, sizeTransform = androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
    }

    /** The upper bound of [pageTransition]'s slide, so a wide desktop window does not throw pages a quarter of a screen. */
    val PAGE_SHIFT_MAX = 96.dp
    /** An icon under a finger, where nothing is drawn behind it. */
    const val ICON_PRESS_SCALE = 0.88f
}

/** Looping animations currently running anywhere; tests read it to prove Reduce motion and Performance mode leave none. */
object ActiveLoops {
    var count = 0
        private set
    fun started() { count++ }
    fun stopped() { count-- }
}

/** False while the app is in the background: loops stop so nothing animates (and draws frames) out of sight. */
val LocalAnimationsActive = compositionLocalOf { true }

/** Keys whose entrance already played in this session, so scrolling back never replays it ("first load only"). */
@Stable
class AppearedKeys { val seen = HashSet<Any>() }
val LocalAppeared = compositionLocalOf { AppearedKeys() }

/** A click target with Material's own press indication (the ripple of the theme). */
fun Modifier.pressable(enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier =
    this.clickable(enabled = enabled, role = role, onClick = onClick)

/**
 * A short fade + rise the first time an item with [key] appears (staggered by [index]); never again for that key. Instant under
 * Reduce motion / Performance mode (no animation object is created at all).
 */
@Composable
fun Modifier.appearOnce(key: Any, index: Int = 0): Modifier {
    val m = LocalMotion.current
    val seen = LocalAppeared.current.seen
    // Only the first screenful enters with a stagger; rows that scroll into view later just appear.
    val first = remember(key) { index < VelaMotion.MAX_STAGGERED && seen.add(key) }
    if (m.reduced || !first) return this
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        delay(VelaMotion.staggerDelayMs(m, index).toLong())
        progress.animateTo(1f, VelaMotion.tween(m, VelaMotion.Level.STANDARD))
    }
    return this.graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * 24f }
}

/**
 * A shimmer sweep for skeletons. A looping animation, so it exists only while the app is visible and motion is not reduced;
 * otherwise a flat block. [ActiveLoops] counts it.
 */
@Composable
fun Modifier.shimmer(): Modifier {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val hi = MaterialTheme.colorScheme.surfaceContainerLow
    val m = LocalMotion.current
    if (m.reduced || !LocalAnimationsActive.current) return this.background(base)
    androidx.compose.runtime.DisposableEffect(Unit) { ActiveLoops.started(); onDispose { ActiveLoops.stopped() } }
    val t = rememberInfiniteTransition(label = "shimmer")
    val x = t.animateFloat(-1f, 2f, infiniteRepeatable(tween(VelaMotion.durationMs(m, VelaMotion.Level.SLOW) * 4, easing = LinearEasing), RepeatMode.Restart), label = "shimmerX")
    // The sweep is read while drawing: 60 or 120 frames a second redraw the block and recompose nothing.
    return this.background(base).drawBehind {
        val at = x.value * 600f
        drawRect(Brush.linearGradient(listOf(base, hi, base), start = androidx.compose.ui.geometry.Offset(at, 0f), end = androidx.compose.ui.geometry.Offset(at + 400f, 200f)))
    }
}

/** One toast: [message] and an optional Undo. [onGone] runs once when the toast ends without it: its time is up, it was closed, or another took its place. */
class UndoToast(val message: String, val onUndo: (() -> Unit)?, val action: String = "Undo", private val onGone: (() -> Unit)? = null) {
    private var ended = false
    fun undo() { if (!ended) { ended = true; onUndo?.invoke() } }
    fun gone() { if (!ended) { ended = true; onGone?.invoke() } }
}

/** Where undo toasts are raised from: `LocalUndoToasts.current.show("Corners → Round", undo)`. */
@Stable
class UndoToasts {
    var current by mutableStateOf<UndoToast?>(null)
        private set
    /** [action] is the word on its button, for a toast that offers something other than Undo. */
    fun show(message: String, action: String = "Undo", onGone: (() -> Unit)? = null, onUndo: (() -> Unit)? = null) = replace(UndoToast(message, onUndo, action, onGone))
    fun dismiss() = replace(null)
    private fun replace(next: UndoToast?) { val last = current; current = next; last?.gone() }

    private val removals = HashMap<String, DeferredRemoval<*>>()
    /** The removals of the page [page]. They belong to the app, not to the page: one still waiting for its Undo is carried out after the page was left. */
    @Suppress("UNCHECKED_CAST")
    fun <K> removals(page: String): DeferredRemoval<K> = removals.getOrPut(page) { DeferredRemoval<K>(this) } as DeferredRemoval<K>
}

/**
 * Removing rows with a way back: the rows are hidden at once and an Undo toast shows; the real delete runs when the toast is gone, unless Undo
 * was pressed. Get one from [UndoToasts.removals].
 */
@Stable
class DeferredRemoval<K>(private val toasts: UndoToasts) {
    val hidden = androidx.compose.runtime.mutableStateListOf<K>()
    /** Counts the removals carried out: a page that reads its rows once reads them again when it moves. */
    var carriedOut by mutableStateOf(0)
        private set

    fun remove(keys: List<K>, message: String, onUndo: () -> Unit = {}, commit: () -> Unit) {
        hidden.addAll(keys)
        toasts.show(message, onGone = { commit(); carriedOut++; hidden.removeAll(keys.toSet()) }) { onUndo(); hidden.removeAll(keys.toSet()) }
    }
}
val LocalUndoToasts = compositionLocalOf { UndoToasts() }

/**
 * Draws the current toast as a Material snackbar (message and an Undo action) and dismisses it after [seconds]; Undo runs once and dismisses.
 * [showHost] false when the screen draws it itself with [UndoSnackbarHost] where it should sit (the app shell: above the mini player and the bar).
 */
@Composable
fun UndoHost(toasts: UndoToasts, modifier: Modifier = Modifier, seconds: Int = 5, showHost: Boolean = true, content: @Composable () -> Unit) {
    Box(modifier) {
        CompositionLocalProvider(LocalUndoToasts provides toasts) { content() }
        if (showHost) UndoSnackbarHost(toasts, Modifier.align(Alignment.BottomCenter), seconds)
    }
}

@Composable
fun UndoSnackbarHost(toasts: UndoToasts, modifier: Modifier = Modifier, seconds: Int = 5) {
    val host = remember { SnackbarHostState() }
    val toast = toasts.current
    LaunchedEffect(toast) {
        if (toast == null) { host.currentSnackbarData?.dismiss(); return@LaunchedEffect }
        val result = withTimeoutOrNull(seconds * 1000L) { host.showSnackbar(toast.message, actionLabel = if (toast.onUndo != null) toast.action else null, duration = SnackbarDuration.Indefinite) }
        if (result == SnackbarResult.ActionPerformed) toast.undo()
        if (toasts.current === toast) toasts.dismiss()
    }
    SnackbarHost(host, modifier) { data ->
        Snackbar(
            Modifier.testTag("undo.toast"),
            // A cross at the end dismisses the toast at once (and with it the chance to Undo), instead of waiting for the timer.
            dismissAction = { androidx.compose.material3.IconButton(onClick = { data.dismiss() }, modifier = Modifier.testTag("undo.dismiss")) { androidx.compose.material3.Icon(com.greenaltambe.vela.ui.theme.AppIcons.close, "Dismiss", tint = androidx.compose.material3.SnackbarDefaults.dismissActionContentColor) } },
            action = data.visuals.actionLabel?.let { label -> { TextButton(onClick = { data.performAction() }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.SnackbarDefaults.actionColor), modifier = Modifier.testTag("undo.action")) { Text(label) } } },
        ) { Text(data.visuals.message, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}
