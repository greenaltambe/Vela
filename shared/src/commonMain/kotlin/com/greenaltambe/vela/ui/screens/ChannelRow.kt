package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.VelaTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.greenaltambe.vela.ui.theme.Spacing

/** Lines the channel name may use before it is cut with an ellipsis. */
const val CHANNEL_NAME_MAX_LINES = 2

/**
 * The channel row of the video page: avatar, name (up to [CHANNEL_NAME_MAX_LINES] lines) with the subscriber count under it, and ONE small
 * control at the end ([actions]: Subscribe, or the subscribed pill). It is always a single row; the name gets all the width the control does not
 * need: where it would be cut, [actions] are asked for their tight form. If even two lines are not enough the name ends in an ellipsis; its full text is in the content description and the row still opens the
 * channel page, which shows the whole name. Laid out by measuring, so it follows the window width and the font scale.
 */
@Composable
fun ChannelRow(
    name: String,
    subscribersText: String?,
    avatar: @Composable () -> Unit,
    actions: @Composable (tight: Boolean) -> Unit,
    /** [actions] in full and only for its width: it is never shown. */ probe: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    /** Fills the line, with the control at its end; otherwise it is only as wide as what is in it. */ wide: Boolean = true,
) {
    val nameStyle = MaterialTheme.typography.titleSmall
    val subsStyle = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val gap = Spacing.sm
    val avatarSize = VelaTheme.styles.videoPage.avatar
    val reach = VelaTheme.styles.video.pressPadding
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    SubcomposeLayout(modifier) { constraints ->
        val maxW = constraints.maxWidth
        val gapPx = gap.roundToPx(); val by = reach.roundToPx()
        val loose = Constraints(maxWidth = maxW)
        fun room(end: Int) = (maxW - end - gapPx).coerceAtLeast(0)
        fun cut(end: Int) = measurer.measure(
            name, nameStyle, maxLines = CHANNEL_NAME_MAX_LINES, overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = (room(end) - avatarSize.roundToPx() - gapPx).coerceAtLeast(0)),
        ).hasVisualOverflow
        // Only a long name needs the width of the full control to decide; that one is measured and never shown.
        val tight = cut(maxW / 2) && cut(subcompose("probe", probe).maxOfOrNull { it.measure(loose).width } ?: 0)
        val actionsP = subcompose("actions") { actions(tight) }.map { it.measure(loose) }
        val actionsW = actionsP.maxOfOrNull { it.width } ?: 0
        val actionsH = actionsP.maxOfOrNull { it.height } ?: 0
        // Only who it is by is pressed and lights up, not the control beside it. The highlight reaches a little past the picture and the words, the same on every side.
        val who = subcompose("who") {
            Row(
                Modifier.clip(VelaTheme.styles.video.pressShape).clickable(role = Role.Button, onClick = onOpen).semantics { contentDescription = name }.testTag("video.channelRow")
                    .heightIn(min = VelaTheme.styles.target).padding(reach),
                horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically,
            ) {
                avatar()
                Column {
                    Text(name, Modifier.testTag("video.channel"), style = nameStyle, maxLines = CHANNEL_NAME_MAX_LINES, overflow = TextOverflow.Ellipsis)
                    if (subscribersText != null) Text(subscribersText, Modifier.testTag("video.subscribers"), style = subsStyle, color = muted, maxLines = 1)
                }
            }
        }.first().measure(Constraints(maxWidth = room(actionsW) + 2 * by))
        val whoW = who.width - 2 * by; val whoH = who.height - 2 * by
        val height = maxOf(whoH, actionsH)
        val width = if (wide) maxW else minOf(maxW, whoW + gapPx + actionsW)
        layout(width, height) {
            who.place(-by, (height - who.height) / 2)
            actionsP.forEach { it.place(width - actionsW, (height - actionsH) / 2) }
        }
    }
}
