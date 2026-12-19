package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.theme.Spacing
import kotlin.math.roundToInt

/** How often a channel posts, read from the upload dates of the videos the page has already loaded. */
class ChannelRhythm(
    /** Uploads per week for the last [WEEKS] weeks, the oldest first. */
    val weeks: List<Int>,
    /** "About one a week". */
    val summary: String,
    /** "Last one 3 days ago". */
    val last: String,
)

const val RHYTHM_WEEKS = 12
/** Fewer dated videos than this say nothing about a rhythm, so none is shown. */
const val RHYTHM_MIN_VIDEOS = 10
private const val DAY = 86_400_000L

/** The rhythm of the uploads at [uploads] (epoch milliseconds), or null when there are too few to tell. */
fun channelRhythm(uploads: List<Long>, now: Long): ChannelRhythm? {
    if (uploads.size < RHYTHM_MIN_VIDEOS) return null
    val weeks = IntArray(RHYTHM_WEEKS)
    for (t in uploads) {
        val ago = ((now - t) / (7 * DAY)).toInt()
        if (t <= now && ago in 0 until RHYTHM_WEEKS) weeks[RHYTHM_WEEKS - 1 - ago]++
    }
    val n = weeks.sum()
    val perWeek = n / RHYTHM_WEEKS.toDouble()
    val summary = when {
        n == 0 -> "Quiet for $RHYTHM_WEEKS weeks"
        perWeek >= 1.5 -> "About ${perWeek.roundToInt()} a week"
        perWeek >= 0.8 -> "About one a week"
        else -> (perWeek * 4.345).roundToInt().coerceAtLeast(1).let { if (it == 1) "About one a month" else "About $it a month" }
    }
    val days = ((now - uploads.max()) / DAY).toInt().coerceAtLeast(0)
    val last = when (days) { 0 -> "Last one today"; 1 -> "Last one yesterday"; in 2..60 -> "Last one $days days ago"; else -> "Last one ${days / 30} months ago" }
    return ChannelRhythm(weeks.toList(), summary, last)
}

/** A colour for a channel, a blend of two theme colours picked by its id: a channel keeps the same one, and the page stays in the app's palette. */
@Composable
fun channelTint(channelId: String): Color {
    val cs = MaterialTheme.colorScheme
    val h = channelId.fold(7) { a, c -> a * 31 + c.code }.let { (it and 0x7fffffff) % 1000 } / 1000f
    return lerp(cs.primary, cs.tertiary, h)
}

/** The summary line and twelve small bars, one for each week. */
@Composable
fun ChannelRhythmCard(rhythm: ChannelRhythm, tint: Color, modifier: Modifier = Modifier, stacked: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    val top = (rhythm.weeks.max()).coerceAtLeast(1)
    val words: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(rhythm.summary, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            Text(rhythm.last, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
    val bars: @Composable () -> Unit = {
        Row(Modifier.height(32.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            rhythm.weeks.forEachIndexed { i, n ->
                Column(Modifier.width(6.dp).height((4 + 28f * n / top).dp).clip(CircleShape).background(if (i == rhythm.weeks.lastIndex) tint else tint.copy(alpha = 0.4f))) {}
            }
        }
    }
    val frame = modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(cs.surfaceContainer).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("channel.rhythm")
        .semantics { contentDescription = "${rhythm.summary}. ${rhythm.last}." }
    // In a narrow column the words stand above the bars; on a phone they share a line.
    if (stacked) Column(frame, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { words(Modifier); bars() }
    else Row(frame, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { words(Modifier.weight(1f)); bars() }
}
