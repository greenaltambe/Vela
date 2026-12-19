package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.ui.components.ScrubMarker
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.VelaTheme

/** The soft shade that keeps white icons readable: dark at the top and bottom edge, where the icons are, and hardly there in the middle. */
@Composable
internal fun PlayerShade(modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.player
    val ink = ExtraColors.mediaBackground
    Box(modifier.fillMaxSize().drawBehind {
        drawRect(ink, alpha = 0.2f)
        val top = s.topShade.toPx(); val bottom = s.bottomShade.toPx()
        drawRect(Brush.verticalGradient(listOf(ink.copy(alpha = 0.6f), Color.Transparent), endY = top), size = Size(size.width, minOf(top, size.height)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, ink.copy(alpha = 0.73f)), startY = size.height - bottom, endY = size.height), Offset(0f, (size.height - bottom).coerceAtLeast(0f)), Size(size.width, minOf(bottom, size.height)))
    })
}

/** What is left of the controls while they are hidden: how far the video is, as a thin line along the lower edge of the picture. */
@Composable
internal fun PlayerHiddenLine(at: Float, markers: List<ScrubMarker>, modifier: Modifier = Modifier) {
    val played = Accent.seekColors
    val track = ExtraColors.onMedia.copy(alpha = 0.35f)
    Canvas(modifier.fillMaxWidth().height(VelaTheme.styles.player.hiddenLine).testTag("player.hiddenLine")) {
        drawRect(track)
        drawRect(Brush.horizontalGradient(played), size = Size(size.width * at.coerceIn(0f, 1f), size.height))
        for (m in markers) drawRect(m.color, Offset(size.width * m.start, 0f), Size(size.width * (m.end - m.start), size.height))
    }
}

/** A player button that is a word, such as the speed. As high as the others, and wider when the word is. */
@Composable
internal fun PlayerWordButton(text: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val size = VelaTheme.styles.player.button
    Box(
        modifier.height(size).widthIn(min = size).clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).padding(horizontal = VelaTheme.spacing.xs), contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = ExtraColors.onMedia, maxLines = 1, softWrap = false) }
}

/** The room around the words of [PlayerTime] inside what can be pressed. Whoever places the line takes it off the margin, so the words themselves are in line with the icons. */
internal val TIME_ROOM = 6.dp

/** Where the video is, as one line of text: the time (a tap counts down instead), then the chapter, which opens the chapters. */
@Composable
internal fun PlayerTime(time: String, onTime: () -> Unit, chapter: String?, onChapter: () -> Unit, modifier: Modifier = Modifier) = Line(modifier) {
    Word(time, ExtraColors.onMedia, Modifier.testTag("player.time"), "Show the time left", onTime)
    if (chapter != null) Row(
        Modifier.weight(1f, fill = false).fillMaxHeight().clip(CircleShape).clickable(onClickLabel = "Open chapters", role = Role.Button, onClick = onChapter).padding(horizontal = TIME_ROOM).testTag("player.chapterTitle"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(chapter, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, color = quiet(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(AppIcons.chevronRight, null, Modifier.size(16.dp), tint = ExtraColors.onMedia)
    }
}

/** The same place for a live video: "Live" and how many watch, or the way back to live with how far behind it is. */
@Composable
internal fun PlayerLive(behindMs: Long?, watching: String?, onLive: () -> Unit, modifier: Modifier = Modifier) = Line(modifier) {
    val behind = behindMs != null
    Row(
        Modifier.fillMaxHeight().clip(CircleShape).then(if (behind) Modifier.clickable(role = Role.Button, onClick = onLive).testTag("player.goLive") else Modifier).padding(horizontal = TIME_ROOM),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(if (behind) quiet() else Accent.seekColors.first(), CircleShape))
        Text(if (behind) "Go to live" else "Live", Modifier.testTag("player.time"), style = MaterialTheme.typography.labelLarge, color = ExtraColors.onMedia, maxLines = 1, softWrap = false)
    }
    val more = if (behindMs != null) "${formatTimestamp(behindMs / 1000)} behind" else watching
    if (more != null) Text(more, Modifier.weight(1f, fill = false).padding(horizontal = TIME_ROOM), style = MaterialTheme.typography.labelLarge, color = quiet(), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun quiet() = ExtraColors.onMedia.copy(alpha = 0.78f)

@Composable
private fun Line(modifier: Modifier, height: Dp = VelaTheme.styles.player.button, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) =
    Row(modifier.height(height), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun Word(text: String, color: Color, modifier: Modifier, label: String, onClick: () -> Unit) = Box(
    Modifier.fillMaxHeight().clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).padding(horizontal = TIME_ROOM), contentAlignment = Alignment.Center,
) { Text(text, modifier, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = color, maxLines = 1, softWrap = false) }
