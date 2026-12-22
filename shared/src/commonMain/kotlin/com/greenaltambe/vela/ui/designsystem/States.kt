package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** Where a list would be but is empty: why, and what to do about it when there is something. */
@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null, title: String? = null, icon: ImageVector = AppIcons.info, /** A second way on. The first is then the page's main button. */ other: VelaAction? = null) =
    StateBody(icon, MaterialTheme.colorScheme.onSurfaceVariant, title, message, modifier.testTag("empty")) {
        if (actionLabel != null && onAction != null) VelaButton(actionLabel, onAction, Modifier.testTag("empty.action"), if (other != null) ButtonKind.PRIMARY else ButtonKind.SECONDARY)
        if (other != null) VelaButton(other.label, other.onClick, other.tagged(), ButtonKind.TEXT, other.icon, other.enabled)
    }

/** Where a page or a list could not be loaded: what went wrong in plain words, a way to try again, and [other], somewhere else to go meanwhile. `ErrorRow` is the small version, between other content. */
@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier, title: String = "Something went wrong", other: VelaAction? = null) =
    StateBody(AppIcons.info, MaterialTheme.colorScheme.error, title, message, modifier.testTag("error").semantics { liveRegion = LiveRegionMode.Polite }) {
        if (onRetry != null) VelaButton("Retry", onRetry, Modifier.testTag("error.retry"), ButtonKind.SECONDARY, AppIcons.refresh)
        if (other != null) VelaButton(other.label, other.onClick, if (other.tag != null) Modifier.testTag(other.tag) else Modifier, ButtonKind.TEXT, other.icon, other.enabled)
    }

/** A failed load or a problem in place, between other content: what went wrong, and a way to try again where there is one. */
@Composable
fun ErrorRow(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) = androidx.compose.foundation.layout.Row(
    modifier.fillMaxWidth().clip(VelaTheme.styles.card.shape).background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = VelaTheme.spacing.md, vertical = VelaTheme.spacing.sm).testTag("error").semantics { liveRegion = LiveRegionMode.Polite },
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm),
) {
    Icon(AppIcons.info, null, tint = MaterialTheme.colorScheme.onErrorContainer)
    Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
    if (onRetry != null) VelaButton("Retry", onRetry, Modifier.testTag("error.retry"), ButtonKind.SECONDARY)
}

/** While something loads and its shape is not known yet. A list of videos shows placeholders instead. */
@Composable
fun LoadingState(modifier: Modifier = Modifier, message: String? = null) = Column(
    modifier.fillMaxWidth().padding(VelaTheme.spacing.lg).testTag("loading").semantics(mergeDescendants = true) { contentDescription = message ?: "Loading" },
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm),
) {
    LoadingSpinner()
    if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

/** One quiet line about something that did not work while the page goes on, such as channels that could not be checked, with an [action] at its end. */
@Composable
fun VelaNotice(message: String, modifier: Modifier = Modifier, action: VelaAction? = null, /** Something is being done: a spinner stands before the words. */ busy: Boolean = false) = androidx.compose.foundation.layout.Row(
    modifier.fillMaxWidth().clip(VelaTheme.styles.field.shape).background(VelaTheme.surfaces.field).padding(start = VelaTheme.spacing.smd, end = if (action == null) VelaTheme.spacing.smd else VelaTheme.spacing.xs)
        .semantics { liveRegion = LiveRegionMode.Polite },
    verticalAlignment = Alignment.CenterVertically,
) {
    if (busy) LoadingSpinner(Modifier.padding(end = VelaTheme.spacing.sm).size(VelaTheme.styles.row.icon))
    Text(message, Modifier.weight(1f).padding(vertical = VelaTheme.spacing.smd), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (action != null) VelaButton(action.label, action.onClick, action.tagged(), ButtonKind.TEXT, action.icon, action.enabled)
}

/** A line across a list with a few words in it: where something ends, such as what is new. */
@Composable
fun VelaDividerLabel(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) = androidx.compose.foundation.layout.Row(
    modifier.fillMaxWidth().padding(vertical = VelaTheme.spacing.sm), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
) {
    val line = @Composable { m: Modifier -> androidx.compose.material3.HorizontalDivider(m, color = MaterialTheme.colorScheme.outlineVariant) }
    line(Modifier.weight(1f))
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.size(VelaTheme.styles.chip.icon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    line(Modifier.weight(1f))
}

@Composable
private fun StateBody(icon: ImageVector, tint: Color, title: String?, message: String, modifier: Modifier, action: @Composable () -> Unit) = Column(
    modifier.fillMaxWidth().padding(vertical = VelaTheme.spacing.lg, horizontal = VelaTheme.spacing.md),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm),
) {
    Icon(icon, null, Modifier.size(VelaTheme.spacing.xl), tint = tint)
    if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = if (title != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
    action()
}
