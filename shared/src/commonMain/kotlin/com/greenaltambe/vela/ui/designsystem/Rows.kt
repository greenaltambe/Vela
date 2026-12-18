package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.ui.theme.VelaTheme

/** How faint something that cannot be used is: Material's own number. */
internal const val DISABLED_ALPHA = 0.38f

/** A lightly tinted, outlined block on the page. For settings, summaries and notices; videos lie on the page without one. */
@Composable
fun VelaCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val s = VelaTheme.styles.card
    CardSurface(modifier, onClick) { Column(Modifier.fillMaxWidth().padding(s.padding), verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm), content = content) }
}

/** Rows that belong together in one card, such as a group of settings, with an optional [title] above it. */
@Composable
fun VelaCardGroup(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) Text(
            title, Modifier.padding(horizontal = VelaTheme.styles.row.padding, vertical = VelaTheme.spacing.sm).semantics { heading() },
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CardSurface(Modifier, null) { Column(Modifier.fillMaxWidth().padding(vertical = VelaTheme.spacing.xs), content = content) }
    }
}

@Composable
private fun CardSurface(modifier: Modifier, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    val shape = VelaTheme.styles.card.shape
    val color = VelaTheme.surfaces.card
    val text = MaterialTheme.colorScheme.onSurface
    if (onClick == null) Surface(modifier.fillMaxWidth(), shape, color, text, border = VelaTheme.cardBorder, content = content)
    else Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = color, contentColor = text, border = VelaTheme.cardBorder, content = content)
}

/** A row of a list: an optional [icon] (or [leading] picture), a [title] with a line under it, and something at the end. Grows with the text. */
@Composable
fun VelaListItem(
    title: String, modifier: Modifier = Modifier, supporting: String? = null, icon: ImageVector? = null, onClick: (() -> Unit)? = null,
    enabled: Boolean = true, destructive: Boolean = false, leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    RowBody(
        title, (if (onClick != null) modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else modifier),
        supporting, icon, enabled, destructive, leading, trailing,
    )
}

/** A choice that is on or off. The whole row switches it, so a thumb does not have to hit the switch. */
@Composable
fun VelaSwitchRow(
    title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, supporting: String? = null, icon: ImageVector? = null, enabled: Boolean = true,
) {
    RowBody(
        title, modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange), supporting, icon, enabled,
        trailing = { Switch(checked, null) },
    )
}

@Composable
internal fun RowBody(
    title: String, modifier: Modifier, supporting: String?, icon: ImageVector?, enabled: Boolean = true, destructive: Boolean = false,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val s = VelaTheme.styles.row
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = s.minHeight).padding(horizontal = s.padding, vertical = s.verticalPadding).alpha(if (enabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) leading()
        else if (icon != null) Icon(icon, null, Modifier.size(s.icon), tint = if (destructive) c.error else c.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (destructive) c.error else c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!supporting.isNullOrBlank()) Text(supporting, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}
