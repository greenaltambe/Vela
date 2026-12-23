package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.player.SwapIcon
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** How large the mini player is with the viewer's text size. With very large text it has the title only, and a smaller picture leaves that its room. */
@Immutable
class MiniPlayerSize(val height: Dp, val picture: DpSize, val showChannel: Boolean)

@Composable
fun rememberMiniPlayerSize(): MiniPlayerSize {
    val s = VelaTheme.styles.miniBar
    val density = LocalDensity.current
    val title = miniTitleStyle(); val channel = miniChannelStyle()
    return remember(s, density, title, channel) {
        with(density) {
            val large = density.fontScale > LARGE_TEXT
            val text = title.lineHeight.toDp() + if (large) 0.dp else channel.lineHeight.toDp()
            val full = s.height - s.padding * 2
            val picture = if (large) full * 0.8f else full
            MiniPlayerSize(maxOf(s.height, text + s.padding * 2), DpSize(picture * 16 / 9, picture), showChannel = !large)
        }
    }
}

@Composable private fun miniTitleStyle(): TextStyle = MaterialTheme.typography.titleSmall
@Composable private fun miniChannelStyle(): TextStyle = MaterialTheme.typography.bodySmall
private const val LARGE_TEXT = 1.5f

/** What a wide mini player can also do. [time] is read while it is drawn, so a tick touches nothing else. */
class MiniPlayerMore(val onPrevious: () -> Unit, val onNext: (() -> Unit)?, val onExpand: () -> Unit, val time: @Composable () -> Unit)

/**
 * What lies on the mini player's card: beside the room for the picture the title and the channel, then play and close, and the progress along the bottom.
 * A card at least [com.greenaltambe.vela.ui.theme.MiniBarStyle.roomy] wide has [more] as well, with the player's buttons in its middle.
 */
@Composable
fun VelaMiniPlayerContent(
    title: String, channel: String, playing: Boolean, progress: () -> Float, onOpen: () -> Unit, onToggle: () -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier, more: MiniPlayerMore? = null, size: MiniPlayerSize = rememberMiniPlayerSize(),
    atRest: () -> Boolean = { true },
) = BoxWithConstraints(modifier.fillMaxWidth().height(size.height).clickable(onClickLabel = "Open the video page", onClick = onOpen)) {
    val s = VelaTheme.styles.miniBar
    val cardWidth = maxWidth
    val wide = more?.takeIf { cardWidth >= s.roomy }
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxSize().padding(end = VelaTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(s.padding + size.picture.width + VelaTheme.spacing.smd))
        Column(Modifier.weight(1f)) {
            Text(title.colorEmoji(), Modifier.testTag("mini.title"), color = c.onSurface, style = miniTitleStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (size.showChannel && channel.isNotBlank()) Text(channel.colorEmoji(), Modifier.testTag("mini.channel"), c.onSurfaceVariant, style = miniChannelStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (wide != null) IconButton(wide.onPrevious, Modifier.testTag("mini.previous")) { Icon(AppIcons.skipPrevious, "Previous video") }
        IconButton(onToggle, Modifier.testTag("mini.toggle")) { SwapIcon(if (playing) AppIcons.pause else AppIcons.play, if (playing) "Pause" else "Play", LocalContentColor.current) }
        if (wide != null) {
            IconButton({ wide.onNext?.invoke() }, Modifier.testTag("mini.next"), enabled = wide.onNext != null) { Icon(AppIcons.skipNext, "Next video") }
            // As wide as the picture and the title together, so that the player's buttons are in the middle of the card.
            Row(Modifier.width((cardWidth - BUTTON * 3) / 2 - VelaTheme.spacing.xs), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = VelaTheme.spacing.sm)) { wide.time() }
                IconButton(wide.onExpand, Modifier.testTag("mini.expand")) { Icon(AppIcons.expand, "Open the video page") }
                IconButton(onClose, Modifier.testTag("mini.close")) { Icon(AppIcons.close, "Close player") }
            }
        } else IconButton(onClose, Modifier.testTag("mini.close")) { Icon(AppIcons.close, "Close player") }
    }
    PlayedLine(progress, Color.Transparent, Modifier.align(Alignment.BottomStart), atRest)
}

private val BUTTON = 48.dp

/** How much of a video has played: a flat line along the bottom of a minimised player. [progress] (0 to 1) and [visible] are read while drawing only.
 * It is the lowest thing there, so an outline goes under it, and it is gone as soon as the player is dragged open. */
@Composable
fun PlayedLine(progress: () -> Float, track: Color, modifier: Modifier = Modifier, visible: () -> Boolean = { true }) {
    val played = Accent.seekColors
    Spacer(
        modifier.fillMaxWidth().height(VelaTheme.styles.miniBar.progress).testTag("mini.progress")
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress(), 0f..1f) }
            .drawBehind { if (!visible()) return@drawBehind; drawRect(track); (size.width * progress()).let { w -> drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(played, 0f, w.coerceAtLeast(1f)), Offset.Zero, Size(w, size.height)) } },
    )
}
