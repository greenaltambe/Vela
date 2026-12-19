package com.greenaltambe.vela.ui.screens

import androidx.compose.ui.semantics.contentDescription
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.greenaltambe.vela.ui.theme.LocalMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import com.greenaltambe.vela.ui.components.PrimaryButton
import com.greenaltambe.vela.ui.components.SecondaryButton
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.core.http.ApiResult
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.modules.Modules
import com.greenaltambe.vela.modules.sponsorblock.Segment
import com.greenaltambe.vela.modules.sponsorblock.SegmentCategory
import com.greenaltambe.vela.modules.sponsorblock.SkipNotice
import com.greenaltambe.vela.modules.sponsorblock.SubmitOutcome
import com.greenaltambe.vela.ui.components.SectionHeader
import kotlinx.coroutines.launch

/**
 * Over the picture, bottom-right (the player places it): the Skip button of a "prompt" segment, or the notice of an automatic skip with Undo. Never both: there is room for one.
 * Both are quiet pills in the player's own language: a translucent scrim, a thin ring in the palette gradient, a squeeze and a buzz on press, and a
 * slide in from the edge.
 */
@Composable
fun SponsorBlockOverlay(prompt: Segment?, notice: SkipNotice?, onAccept: () -> Unit, onUndo: (SkipNotice) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(contentAlignment = Alignment.CenterEnd) {
        // In the row of buttons of a small picture it is as low as the words beside it, and says less where its name does not fit.
        val low = maxHeight <= LOW_ROOM
        val room = maxWidth
        AnimatedVisibility(prompt != null, enter = slideInHorizontally { it / 2 } + fadeIn(), exit = slideOutHorizontally { it / 2 } + fadeOut()) {
            // Keep the last prompt while the exit plays.
            val shown = remember { mutableStateOf(prompt) }
            if (prompt != null) shown.value = prompt
            shown.value?.let { seg ->
                val label = SegmentCategory.fromId(seg.category)?.label ?: seg.category
                SkipPill(if (seg.isPoint) "Jump to highlight" else "Skip ${label.lowercase()}", AppIcons.skipNext, onAccept, low, room, short = if (seg.isPoint) "Highlight" else "Skip", modifier = Modifier.testTag("sponsorblock.prompt"))
            }
        }
        AnimatedVisibility(notice != null && prompt == null, enter = slideInHorizontally { it / 2 } + fadeIn(), exit = slideOutHorizontally { it / 2 } + fadeOut()) {
            val shown = remember { mutableStateOf(notice) }
            if (notice != null) shown.value = notice
            shown.value?.let { n ->
                SkipPill("Skipped ${n.label.lowercase()}", null, { onUndo(n) }, low, room, short = "Skipped", modifier = Modifier.testTag("sponsorblock.notice"), action = "Undo", actionTag = "sponsorblock.undo")
            }
        }
    }
}

/** One pill of the overlay. A tap anywhere on it acts; with an [action] the pill reads "message, Undo" and the action word is the accent. */
@Composable
private fun SkipPill(message: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit, low: Boolean, room: androidx.compose.ui.unit.Dp, short: String, modifier: Modifier = Modifier, action: String? = null, actionTag: String? = null) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = LocalMotion.current
    val haptics = com.greenaltambe.vela.ui.player.rememberPlayerHaptics()
    val scale by animateFloatAsState(if (pressed && !motion.reduced) 0.93f else 1f, com.greenaltambe.vela.ui.look.VelaMotion.bouncy(motion), label = "skipPillScale")
    val word = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Everything in the pill but the message: the paddings, then the icon or the action with its gap.
    val rest = Spacing.md * 2 + Spacing.xs + (if (icon != null) ICON else 0.dp) + (if (action != null) Spacing.xs + with(density) { measurer.measure(action, word).size.width.toDp() } else 0.dp)
    val text = if (with(density) { measurer.measure(message, word).size.width.toDp() } + rest <= room) message else short
    // With very large text the word matters more than its icon.
    val bare = action == null && with(density) { measurer.measure(text, word).size.width.toDp() } + rest > room
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(ExtraColors.mediaScrim.copy(alpha = 0.72f))
            .border(1.dp, ExtraColors.onMedia.copy(alpha = 0.3f), CircleShape)
            .semantics(mergeDescendants = true) { contentDescription = if (action != null) "$message, $action" else message }
            .clickable(interactionSource = source, indication = null, role = androidx.compose.ui.semantics.Role.Button) { haptics.confirm(); onClick() }
            .heightIn(min = if (low) 32.dp else 40.dp).padding(start = if (icon != null) Spacing.sm else Spacing.md, end = if (bare) Spacing.sm else Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        if (icon != null && !bare) Icon(icon, null, Modifier.size(ICON), tint = ExtraColors.onMedia)
        Text(text, Modifier.weight(1f, fill = false), style = word, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = ExtraColors.onMedia)
        if (action != null) Text(action, Modifier.padding(start = Spacing.xs).testTag(actionTag.orEmpty()), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, color = Accent.colors.last())
    }
}

private val ICON = 20.dp
private val LOW_ROOM = 48.dp

/**
 * Marking a sponsor segment and suggesting a DeArrow thumbnail. Everything is explicit: nothing is sent until the
 * viewer has seen what will be sent and confirmed it.
 */
@Composable
fun ContributeSection(
    modules: Modules,
    videoId: String,
    positionMs: Long,
    durationMs: Long,
    status: String?,
    onStatus: (String?) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var start by remember(videoId) { mutableStateOf<Long?>(null) }
    var end by remember(videoId) { mutableStateOf<Long?>(null) }
    var category by remember(videoId) { mutableStateOf(SegmentCategory.SPONSOR) }
    var menu by remember { mutableStateOf(false) }
    var confirmSegment by remember { mutableStateOf(false) }
    var confirmFrame by remember { mutableStateOf(false) }

    // Stays on the page, not in a sheet over it: the start and the end are marked while the video runs.
    Column(Modifier.fillMaxWidth().clip(VelaTheme.styles.card.shape).background(VelaTheme.surfaces.sheetGroup).testTag("contribute")) {
        Row(Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Text("Contribute", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.close, "Close", onClose, Modifier.testTag("contribute.close"))
        }
        Column(Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("SponsorBlock segment", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    VelaButton("Mark start" + (start?.let { " (${formatTimestamp(it / 1000)})" } ?: ""), { start = positionMs }, Modifier.weight(1f).testTag("contribute.markStart"), ButtonKind.SECONDARY)
                    VelaButton("Mark end" + (end?.let { " (${formatTimestamp(it / 1000)})" } ?: ""), { end = positionMs }, Modifier.weight(1f).testTag("contribute.markEnd"), ButtonKind.SECONDARY)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        VelaButton(category.label, { menu = true }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY)
                        VelaMenu(menu, { menu = false }, SegmentCategory.entries.map { c -> VelaAction(c.label, selected = c == category) { category = c } })
                    }
                    val s = start; val e = end
                    val valid = s != null && (category == SegmentCategory.POI_HIGHLIGHT || (e != null && e > s))
                    VelaButton("Review", { confirmSegment = true }, Modifier.weight(1f).testTag("contribute.review"), enabled = valid)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("DeArrow thumbnail", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VelaButton("Use the frame at ${formatTimestamp(positionMs / 1000)}", { confirmFrame = true }, Modifier.fillMaxWidth().testTag("contribute.frame"), ButtonKind.SECONDARY, enabled = durationMs > 0)
            }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("contribute.status")) }
        }
    }

    if (confirmSegment) {
        val s = start ?: 0L
        val e = if (category == SegmentCategory.POI_HIGHLIGHT) s else (end ?: s)
        VelaDialog(
            "Submit this segment?", { confirmSegment = false },
            VelaAction("Send", tag = "contribute.confirmSegment") {
            confirmSegment = false
            scope.launch {
                onStatus("Sending...")
                onStatus(when (val r = modules.sponsorBlock.submit(category, s, e, durationMs)) {
                    SubmitOutcome.Sent -> "Segment sent. Thank you."
                    is SubmitOutcome.Failed -> "Not sent: ${r.message}"
                })
            }
            },
            text = "${category.label}: ${formatTimestamp(s / 1000)}${if (category == SegmentCategory.POI_HIGHLIGHT) "" else " to ${formatTimestamp(e / 1000)}"}\n\nIt is sent to the SponsorBlock server, where other users review it. Check the times first.",
        )
    }
    if (confirmFrame) {
        VelaDialog(
            "Suggest this frame?", { confirmFrame = false },
            VelaAction("Send", tag = "contribute.confirmFrame") {
            confirmFrame = false
            scope.launch {
                onStatus("Sending...")
                onStatus(when (val r = modules.dearrow.submitThumbnail(videoId, positionMs, durationMs, modules.sponsorBlock.userId())) {
                    is ApiResult.Ok -> "Thumbnail suggestion sent."
                    is ApiResult.Failed -> "Not sent: ${r.message}"
                })
            }
            },
            text = "The frame at ${formatTimestamp(positionMs / 1000)} is suggested to DeArrow as this video's thumbnail. Others vote on it.",
        )
    }
}
