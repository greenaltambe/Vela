package com.greenaltambe.vela.ui.player

import com.greenaltambe.vela.ui.components.colorEmoji
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ripple
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import com.greenaltambe.vela.ui.designsystem.PlayedLine
import com.greenaltambe.vela.ui.platform.LocalResizePointers
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.math.roundToInt
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import com.greenaltambe.vela.ui.theme.ExtraColors
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.MiniPlayerStyle
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The four places the floating window rests in. */
enum class PipCorner(val right: Boolean, val bottom: Boolean) {
    TOP_LEFT(false, false), TOP_RIGHT(true, false), BOTTOM_LEFT(false, true), BOTTOM_RIGHT(true, true),
}

/**
 * Where the floating video window is and how big. It rests in one [corner] (its anchor); while it is dragged it is [offX]/[offY] away from that
 * anchor, and when released it settles into the nearest corner with a spring. The width is the viewer's choice (its edges resize it), in dp; the height follows (16:9).
 * Places are in pixels of the area the player sheet fills; the sheet's layout reads them, so a drag never recomposes anything. [saved] is where and how
 * big it was last time, as [save] was given it.
 */
@Stable
class FloatingPip(private val scope: CoroutineScope, saved: String = "", private val save: (String) -> Unit = {}) {
    var corner by mutableStateOf(PipCorner.entries.firstOrNull { it.name == saved.substringBefore(':') } ?: PipCorner.BOTTOM_RIGHT)
        private set
    private var widthDp by mutableFloatStateOf(saved.substringAfter(':', "").toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 0f)
    private var offX by mutableFloatStateOf(0f)
    private var offY by mutableFloatStateOf(0f)
    private var settle: Job? = null

    /** The window's width in dp: the viewer's, else [default], always within [min]..[max]. */
    fun width(min: Float, max: Float, default: Float): Float = (if (widthDp > 0f) widthDp else default).coerceIn(min, maxOf(min, max))

    private fun anchor(c: PipCorner, w: Float, h: Float, bounds: Rect) =
        Offset(if (c.right) bounds.right - w else bounds.left, if (c.bottom) bounds.bottom - h else bounds.top)

    /** Top-left of the window now, kept inside [area]. [bounds] is the region its corners rest in (the area less a margin). */
    fun position(w: Float, h: Float, bounds: Rect, area: Rect): Offset {
        val a = anchor(corner, w, h, bounds)
        return Offset((a.x + offX).coerceIn(area.left, maxOf(area.left, area.right - w)), (a.y + offY).coerceIn(area.top, maxOf(area.top, area.bottom - h)))
    }

    /** The finger holds the window so that its top-left is at [topLeft]. */
    fun moveTo(topLeft: Offset, w: Float, h: Float, bounds: Rect) {
        settle?.cancel()
        val a = anchor(corner, w, h, bounds)
        offX = topLeft.x - a.x; offY = topLeft.y - a.y
    }

    /** The finger lifted: settle into the corner nearest to where the window is heading (its centre plus a little of its velocity). */
    fun release(vx: Float, vy: Float, w: Float, h: Float, bounds: Rect, area: Rect) {
        val cur = position(w, h, bounds, area)
        val cx = cur.x + w / 2 + vx * 0.12f
        val cy = cur.y + h / 2 + vy * 0.12f
        val c = when {
            cx > (area.left + area.right) / 2 && cy > (area.top + area.bottom) / 2 -> PipCorner.BOTTOM_RIGHT
            cx > (area.left + area.right) / 2 -> PipCorner.TOP_RIGHT
            cy > (area.top + area.bottom) / 2 -> PipCorner.BOTTOM_LEFT
            else -> PipCorner.TOP_LEFT
        }
        val a = anchor(c, w, h, bounds)
        corner = c
        save("${c.name}:${widthDp.roundToInt()}")
        val sx = cur.x - a.x; val sy = cur.y - a.y
        offX = sx; offY = sy
        settle?.cancel()
        settle = scope.launch {
            animate(0f, 1f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)) { t, _ -> offX = sx * (1f - t); offY = sy * (1f - t) }
            offX = 0f; offY = 0f
        }
    }

    fun resizeTo(dp: Float) { settle?.cancel(); widthDp = dp }
}

/** Which edges of the floating window a finger or the mouse has taken hold of; none of them inside it. */
class PipGrip(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    val none: Boolean get() = !left && !top && !right && !bottom
}

/** The edges within [edge] of [at] in a window [w] by [h]; a corner reaches [corner] far, as it is harder to hit. */
internal fun pipGrip(at: Offset, w: Float, h: Float, edge: Float, corner: Float): PipGrip {
    val l = at.x; val t = at.y; val r = w - at.x; val b = h - at.y
    val reach = if (minOf(l, r) < corner && minOf(t, b) < corner) corner else edge
    return PipGrip(left = l < reach, top = t < reach, right = r < reach, bottom = b < reach)
}

/**
 * Whether the minimised video is a floating window (true) or the bar (false): the viewer's per-device choice, and for Automatic the window on a
 * desktop (where the app has its own volume control, as a marker of a desktop) and the bar on a phone.
 */
@Composable
fun rememberFloatingMini(services: AppServices): Boolean {
    val revision by services.settings.revision.collectAsState()
    val desktop = LocalVelaPlatform.current.pointer
    return remember(revision, desktop) {
        when (services.settings.resolve(Settings.miniPlayerStyle)) {
            MiniPlayerStyle.FLOATING -> true
            MiniPlayerStyle.BAR -> false
            MiniPlayerStyle.AUTOMATIC -> desktop
        }
    }
}

/**
 * What is drawn over the floating window's picture. At rest only the thin progress line; on hover (always on a touch screen, or while paused) also the
 * buttons and the title. A tap anywhere else opens the video page. Moving and resizing are the sheet's own gesture (it needs the moving window's
 * coordinates); here the edges only change the mouse pointer.
 */
@Composable
fun FloatingPipOverlay(
    video: VideoSummary, playing: Boolean, progress: () -> Float, hasNext: Boolean,
    onExpand: () -> Unit, onToggle: () -> Unit, onClose: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, atRest: () -> Boolean = { true },
) {
    val s = VelaTheme.styles.floatingVideo
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val touchScreen = !LocalVelaPlatform.current.pointer
    val white = ExtraColors.onMedia
    val scrim = ExtraColors.mediaScrim
    // What is pressed is at least [FloatingVideoStyle.target] wide; what that adds around the drawn button comes off the distances.
    val extra = (s.target - s.button).coerceAtLeast(0.dp) / 2
    BoxWithConstraints(modifier.fillMaxSize().hoverable(hover)) {
        val roomy = maxWidth >= s.roomy
        val tall = maxHeight >= s.play + s.target * 2 + s.gap
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onExpand() }.testTag("pip.surface"))
        ResizeEdges()
        AnimatedVisibility(hovered || !playing || touchScreen, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to scrim.copy(alpha = 0.4f), 0.35f to scrim.copy(alpha = 0.15f), 0.6f to scrim.copy(alpha = 0.15f), 1f to scrim.copy(alpha = 0.65f)))) {
                Row(Modifier.align(Alignment.TopEnd).padding(s.inset - extra), horizontalArrangement = Arrangement.spacedBy((Spacing.xs - extra * 2).coerceAtLeast(0.dp))) {
                    PipButton(AppIcons.expand, "Open the video page", onExpand, "pip.expand")
                    PipButton(AppIcons.close, "Close player", onClose, "pip.close")
                }
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy((s.gap - extra).coerceAtLeast(0.dp)), verticalAlignment = Alignment.CenterVertically) {
                    if (roomy) PipButton(AppIcons.skipPrevious, "Previous video", onPrevious, "pip.previous")
                    Box(Modifier.size(s.play).clip(CircleShape).background(scrim.copy(alpha = 0.5f)).clickable(onClick = onToggle, role = Role.Button).testTag("pip.toggle"), contentAlignment = Alignment.Center) {
                        SwapIcon(if (playing) AppIcons.pause else AppIcons.play, if (playing) "Pause" else "Play", white)
                    }
                    if (roomy) PipButton(AppIcons.skipNext, "Next video", onNext, "pip.next", enabled = hasNext)
                }
                if (tall) Column(Modifier.align(Alignment.BottomStart).padding(start = Spacing.smd, end = Spacing.smd, bottom = Spacing.smd)) {
                    Text(video.title.colorEmoji(), Modifier.testTag("pip.title"), style = MaterialTheme.typography.labelLarge, color = white, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (video.channelName.isNotBlank()) Text(video.channelName.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = white.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Box(Modifier.fillMaxSize().border(1.dp, white.copy(alpha = 0.18f), s.shape))
        PlayedLine(progress, white.copy(alpha = 0.25f), Modifier.align(Alignment.BottomStart), atRest)
    }
}

/** A round button on the picture, dark enough to be seen on any frame of it. */
@Composable
private fun PipButton(icon: ImageVector, label: String, onClick: () -> Unit, tag: String, enabled: Boolean = true) {
    val s = VelaTheme.styles.floatingVideo
    val presses = remember { MutableInteractionSource() }
    Box(Modifier.size(maxOf(s.target, s.button)).clickable(presses, null, enabled, label, Role.Button, onClick).testTag(tag), contentAlignment = Alignment.Center) {
        Box(Modifier.size(s.button).clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.5f)).indication(presses, ripple()), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(VelaTheme.styles.button.icon), tint = ExtraColors.onMedia.copy(alpha = if (enabled) 1f else 0.4f))
        }
    }
}

/** The mouse pointer over the edges says that they resize. */
@Composable
private fun BoxScope.ResizeEdges() {
    val pointers = LocalResizePointers.current ?: return
    val s = VelaTheme.styles.floatingVideo
    @Composable fun edge(at: Alignment, size: Modifier, icon: PointerIcon) = Box(size.align(at).pointerHoverIcon(icon))
    edge(Alignment.CenterStart, Modifier.fillMaxHeight().width(s.edge), pointers.horizontal); edge(Alignment.CenterEnd, Modifier.fillMaxHeight().width(s.edge), pointers.horizontal)
    edge(Alignment.TopCenter, Modifier.fillMaxWidth().height(s.edge), pointers.vertical); edge(Alignment.BottomCenter, Modifier.fillMaxWidth().height(s.edge), pointers.vertical)
    edge(Alignment.TopStart, Modifier.size(s.corner), pointers.falling); edge(Alignment.BottomEnd, Modifier.size(s.corner), pointers.falling)
    edge(Alignment.TopEnd, Modifier.size(s.corner), pointers.rising); edge(Alignment.BottomStart, Modifier.size(s.corner), pointers.rising)
}
