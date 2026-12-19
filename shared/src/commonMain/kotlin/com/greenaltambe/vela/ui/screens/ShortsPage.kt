package com.greenaltambe.vela.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.designsystem.PlatformTarget
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaRoundButton
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.nav.ShortsFrom
import com.greenaltambe.vela.ui.player.HapticKind
import com.greenaltambe.vela.ui.player.PlayerIconButton
import com.greenaltambe.vela.ui.player.SwapIcon
import com.greenaltambe.vela.ui.player.rememberPlayerHaptics
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.math.abs

/** Where the parts of a Short stand: a phone held upright, a phone held sideways, or a wide window. */
internal enum class ShortsLayout { UPRIGHT, SIDEWAYS, WIDE }

/** Rounds the corners of a picture by painting [ground], the colour around it, over them. A video surface of its own, as on Android, cannot be clipped. */
internal fun Modifier.cornersIn(ground: Color, corner: Dp, top: Boolean): Modifier = drawWithCache {
    val r = CornerRadius(corner.toPx())
    val around = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addRoundRect(RoundRect(Rect(Offset.Zero, size), if (top) r else CornerRadius.Zero, if (top) r else CornerRadius.Zero, r, r))
    }
    onDrawWithContent { drawContent(); if (corner > 0.dp) drawPath(around, ground) }
}

/** A soft dark ground under the words, or at the [top] under the controls, so that they can be read on a bright picture. */
@Composable
internal fun ShortsShade(height: Dp, modifier: Modifier = Modifier, top: Boolean = false) {
    val ink = ExtraColors.mediaScrim
    val colors = listOf(ink.copy(alpha = 0f), ink.copy(alpha = if (top) 0.5f else 0.72f))
    Box(modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(if (top) colors.reversed() else colors)))
}

/** One button beside a Short. [count] stands under it where there is a number. On the picture it is a plain white icon; beside it, in a wide window, it is a round button. */
@Composable
internal fun ShortsAction(layout: ShortsLayout, icon: ImageVector, label: String, count: String?, on: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val s = VelaTheme.styles.shorts
    if (layout == ShortsLayout.WIDE) return Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        VelaRoundButton(icon, label, onClick, Modifier.testTag(tag).semantics { selected = on; if (count != null) stateDescription = count }, selected = on)
        if (count != null) Text(count, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
    val haptics = rememberPlayerHaptics()
    val size = if (layout == ShortsLayout.UPRIGHT) s.icon else s.smallIcon
    Column(
        modifier.clip(VelaTheme.styles.button.shape).clickable(role = Role.Button) { haptics.perform(HapticKind.CLICK); onClick() }.testTag(tag)
            .semantics(mergeDescendants = true) { contentDescription = label; selected = on; if (count != null) stateDescription = count }
            .defaultMinSize(s.button.width, s.button.height),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            // A dark twin just under it: white alone would be lost on a white picture.
            Icon(icon, null, Modifier.offset(y = 1.dp).size(size), tint = ExtraColors.mediaScrim.copy(alpha = 0.45f))
            SwapIcon(icon, null, ExtraColors.onMedia, Modifier.size(size))
        }
        // Grows with the text size only so far: at twice the size it would not fit beside the picture's edge.
        val d = LocalDensity.current
        if (count != null) CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, COUNT_SCALE))) { Text(count, Modifier.clearAndSetSemantics { }, style = onPicture(MaterialTheme.typography.labelMedium).copy(fontWeight = FontWeight.SemiBold), color = ExtraColors.onMedia, maxLines = 1, softWrap = false) }
    }
}

private const val COUNT_SCALE = 1.3f

/** Words on a picture have a soft shadow of their own. */
@Composable
private fun onPicture(style: androidx.compose.ui.text.TextStyle) = style.copy(shadow = Shadow(ExtraColors.mediaScrim.copy(alpha = 0.6f), Offset(0f, 1f), blurRadius = 6f))

/** Who a Short is by and what it is called. [onSubscribe] is null where the viewer follows the channel already. */
@Composable
internal fun ShortsWords(video: VideoSummary, onChannel: () -> Unit, onSubscribe: (() -> Unit)?, onAbout: () -> Unit, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.shorts
    val space = VelaTheme.spacing
    val large = LocalDensity.current.fontScale >= LARGE_TEXT
    val subscribe: @Composable () -> Unit = {
        AnimatedVisibility(onSubscribe != null, enter = fadeIn(), exit = fadeOut()) {
            PlatformTarget {
                Surface({ onSubscribe?.invoke() }, Modifier.testTag("shorts.subscribe"), shape = VelaTheme.styles.button.shape, color = ExtraColors.onMedia, contentColor = ExtraColors.mediaBackground) {
                    Box(Modifier.heightIn(min = s.subscribe).padding(horizontal = PILL_SIDE), contentAlignment = Alignment.Center) { Text("Subscribe", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
    Column(modifier) {
        if (video.channelName.isNotBlank()) {
            Row(Modifier.heightIn(min = VelaTheme.styles.target), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.smd)) {
                Row(
                    Modifier.weight(1f, fill = false).clip(VelaTheme.styles.button.shape).clickable(onClickLabel = "Open the channel", onClick = onChannel).testTag("shorts.channel"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.sm),
                ) {
                    Avatar(video.channelName, size = s.avatar, url = video.channelAvatarUrl)
                    Text(video.channelName.colorEmoji(), Modifier.weight(1f, fill = false).padding(end = space.xs), color = ExtraColors.onMedia, style = onPicture(MaterialTheme.typography.titleSmall), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!large) subscribe()
            }
            if (large) subscribe()
        }
        if (video.title.isNotBlank()) Text(
            video.title.colorEmoji(), Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClickLabel = "Read more about it", onClick = onAbout).padding(vertical = 2.dp).testTag("shorts.title"),
            color = ExtraColors.onMedia, style = onPicture(MaterialTheme.typography.titleSmall), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val LARGE_TEXT = 1.5f
private val PILL_SIDE = 14.dp

/**
 * How far a Short is: a thin line at the foot of the picture. Held, or drawn along sideways, it grows a knob and [onHold] says where it is (null once let go, after [onSeek]).
 * A swipe up that begins on it still goes to the next Short, and a tap is the picture's.
 */
@Composable
internal fun ShortsLine(position: Float, held: Float?, onHold: (Float?) -> Unit, onSeek: (Float) -> Unit, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.shorts
    val motion = LocalMotion.current
    val haptics = rememberPlayerHaptics()
    val on = held != null
    val thick by animateDpAsState(if (on) s.heldLine else s.line, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "line")
    val side by animateDpAsState(if (on) s.edge else 0.dp, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "line side")
    val foot by animateDpAsState(if (on) s.heldFoot else 0.dp, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "line foot")
    val knob by animateDpAsState(if (on) s.knob else 0.dp, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "line knob")
    val ink = Accent.seek
    val white = ExtraColors.onMedia
    val shown = (held ?: position).coerceIn(0f, 1f)
    val at by rememberUpdatedState(position)
    val hold by rememberUpdatedState(onHold)
    val seek by rememberUpdatedState(onSeek)
    val tap by rememberUpdatedState(onTap)
    Box(
        modifier.fillMaxWidth().height(s.lineTarget + s.heldFoot).testTag("shorts.progress").semantics {
            contentDescription = "Position"
            progressBarRangeInfo = ProgressBarRangeInfo(position.coerceIn(0f, 1f), 0f..1f)
            setProgress { seek(it.coerceIn(0f, 1f)); true }
        },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().height(s.lineTarget + foot).drawBehind {
            val y = size.height - foot.toPx() - thick.toPx() / 2
            val from = side.toPx(); val width = size.width - 2 * from
            // At rest it lies flush on the picture's edge; held, it is a rounded bar.
            val r = CornerRadius(if (foot > 0.dp) thick.toPx() / 2 else 0f)
            drawRoundRect(white.copy(alpha = 0.35f), Offset(from, y - thick.toPx() / 2), Size(width, thick.toPx()), r)
            drawRoundRect(ink, Offset(from, y - thick.toPx() / 2), Size(width * shown, thick.toPx()), r)
            if (knob > 0.dp) drawCircle(white, knob.toPx() / 2, Offset(from + width * shown, y))
        }.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()   // the picture under it must not take this for a long press
                val mouse = down.type == PointerType.Mouse
                var x = down.position.x
                var start = at
                var go = mouse
                if (mouse) start = (x / size.width).coerceIn(0f, 1f)
                else {
                    // Held still for a moment, or moved sideways: the line is meant. Moved up or down: the next Short is.
                    var sum = Offset.Zero
                    val left = withTimeoutOrNull(HOLD_MS) {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                            if (!c.pressed) { c.consume(); tap(); return@withTimeoutOrNull false }
                            if (c.isConsumed) return@withTimeoutOrNull false
                            sum += c.positionChange()
                            if (abs(sum.y) > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                            if (abs(sum.x) > viewConfiguration.touchSlop) { x = c.position.x; c.consume(); return@withTimeoutOrNull true }
                        }
                        @Suppress("UNREACHABLE_CODE") false
                    }
                    go = left != false
                }
                if (!go) return@awaitEachGesture
                haptics.perform(HapticKind.CLICK)
                var now = start
                hold(now)
                try {
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        c.consume()
                        now = (start + (c.position.x - x) / size.width).coerceIn(0f, 1f)
                        if (!c.pressed) break
                        hold(now)
                    }
                    seek(now)
                } finally { hold(null) }
            }
        })
    }
}

private const val HOLD_MS = 180L

/** The time while the line is held: where it is, of how long the Short is. */
@Composable
internal fun ShortsTime(fraction: Float, durationMs: Long, modifier: Modifier = Modifier) = Text(
    "${formatTimestamp((fraction * durationMs / 1000).toLong())} / ${formatTimestamp(durationMs / 1000)}", modifier.testTag("shorts.time"),
    color = ExtraColors.onMedia, style = onPicture(MaterialTheme.typography.titleLargeEmphasized), maxLines = 1,
)

/** The mark of a Short the viewer stopped. Pressing it, like pressing anywhere, goes on. */
@Composable
internal fun ShortsPlayDisc(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = VelaTheme.styles.player
    PlayerIconButton(onClick, modifier.testTag("shorts.play"), size = p.fullPlay, background = ExtraColors.mediaBackground.copy(alpha = 0.45f)) { SwapIcon(AppIcons.play, "Play", ExtraColors.onMedia, Modifier.size(p.playIcon)) }
}

/** The name of the kind of failure, which is for the diagnostics. */
private val CODE = Regex("^[A-Z_]+: ")

/** In the place of a Short that cannot be played. */
@Composable
internal fun ShortsFailed(reason: String, hint: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val space = VelaTheme.spacing
    Column(modifier.padding(horizontal = space.lg).testTag("shorts.failed"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(space.sm)) {
        Icon(AppIcons.info, null, Modifier.size(VelaTheme.styles.shorts.avatar), tint = ExtraColors.onMedia)
        Text("This Short cannot be played", color = ExtraColors.onMedia, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text("${reason.replace(CODE, "").trim().trimEnd('.')}. $hint", color = ExtraColors.onMedia.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis)
        VelaButton("Try again", onRetry, Modifier.testTag("shorts.retry"))
    }
}

/** In the place of the bottom bar when the Short was opened from a list: the way back to it, what it is called, and what a swipe up brings. */
@Composable
internal fun ShortsWayBack(from: ShortsFrom, next: String?, onBack: () -> Unit, modifier: Modifier = Modifier, size: Dp = VelaTheme.styles.shorts.back, floating: Boolean = true, color: Color = ExtraColors.onMedia) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd)) {
        VelaRoundButton(AppIcons.back, "Back to ${from.name}", onBack, Modifier.testTag("shorts.back"), size = size, floating = floating)
        Column(Modifier.weight(1f, fill = false)) {
            Text(from.name, Modifier.testTag("shorts.from"), color = color, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (next != null) Text("Next: $next", Modifier.testTag("shorts.next"), color = color.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
