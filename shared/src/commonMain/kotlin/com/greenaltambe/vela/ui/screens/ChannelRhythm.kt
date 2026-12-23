package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import com.greenaltambe.vela.ui.theme.pageGround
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

/** The colour of a channel page's wash and bars: the scheme's own accent. (It was a blend of two accents picked by the channel: Sakura's pink and mint made grey.) */
val channelTint: Color @Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.greenaltambe.vela.ui.theme.Accent.seek

/**
 * The page's ground with a soft wash of the channel's colour, for a wide window: it lies behind the whole page as one surface, rising from nothing at the page's top
 * and gone again below the header. [pageTop] is where the page begins in the window; whatever covers the page, such as the pinned tabs, is painted with this too.
 */
@Composable
internal fun Modifier.channelGround(pageTop: () -> Float): Modifier {
    val tint = channelTint
    var top by remember { mutableFloatStateOf(0f) }
    return pageGround().onPlaced { top = it.positionInRoot().y }.drawBehind {
        val start = pageTop() - top
        val clear = tint.copy(alpha = 0f)
        drawRect(Brush.verticalGradient(0f to clear, 0.3f to tint.copy(alpha = 0.16f), 1f to clear, startY = start, endY = start + WASH_HEIGHT.toPx()))
    }
}

private val WASH_HEIGHT = 480.dp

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
    // In the column of a wide window it lies on the page, in line with the words above it; on a phone it is a card.
    val card = if (stacked) Modifier.padding(vertical = Spacing.sm) else Modifier.clip(MaterialTheme.shapes.extraLarge).background(cs.surfaceContainer).padding(horizontal = Spacing.md, vertical = Spacing.sm)
    val frame = modifier.fillMaxWidth().then(card).testTag("channel.rhythm")
        .semantics { contentDescription = "${rhythm.summary}. ${rhythm.last}." }
    // In a narrow column the words stand above the bars; on a phone they share a line.
    if (stacked) Column(frame, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { words(Modifier); bars() }
    else Row(frame, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { words(Modifier.weight(1f)); bars() }
}
