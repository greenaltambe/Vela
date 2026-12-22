package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
        if (title != null) VelaGroupTitle(title)
        CardSurface(Modifier, null) { Column(Modifier.fillMaxWidth(), content = content) }
    }
}

/**
 * One row of a card like [VelaCardGroup]'s, for a lazy list: each row of the group is an item of its own and draws its slice of the card, [index] of
 * [count], so a long page only composes what is on screen. The items have to touch each other.
 */
@Composable
fun VelaGroupItem(index: Int, count: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val card = VelaTheme.styles.card
    val outline = VelaTheme.surfaces.cardOutline
    val first = index == 0
    val last = index == count - 1
    val square = ZeroCornerSize
    val slice = (card.shape as? CornerBasedShape)?.let { s ->
        s.copy(topStart = if (first) s.topStart else square, topEnd = if (first) s.topEnd else square, bottomStart = if (last) s.bottomStart else square, bottomEnd = if (last) s.bottomEnd else square)
    } ?: card.shape
    Box(
        modifier.fillMaxWidth().clip(slice).background(VelaTheme.surfaces.card).drawWithCache {
            // The outline of the whole card, reaching past this slice where the card goes on; what is outside the slice is clipped away.
            val beyond = 100.dp.toPx()
            val top = if (first) 0f else -beyond
            val path = card.shape.createOutline(Size(size.width, size.height - top + (if (last) 0f else beyond)), layoutDirection, this)
            val stroke = Stroke(card.outline.toPx() * 2)
            onDrawWithContent { drawContent(); translate(top = top) { drawOutline(path, outline, style = stroke) } }
        },
        propagateMinConstraints = true,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content)
    }
}

/** The title over a group of rows; [VelaCardGroup] draws it itself, a lazy list puts it above its [VelaGroupItem]s. */
@Composable
fun VelaGroupTitle(title: String, modifier: Modifier = Modifier) = Text(
    title, modifier.padding(horizontal = VelaTheme.styles.row.padding, vertical = VelaTheme.spacing.sm).semantics { heading() },
    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun CardSurface(modifier: Modifier, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    val shape = VelaTheme.styles.card.shape
    val color = VelaTheme.surfaces.card
    val text = MaterialTheme.colorScheme.onSurface
    if (onClick == null) Surface(modifier.fillMaxWidth(), shape, color, text, border = VelaTheme.cardBorder, content = content)
    else Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = color, contentColor = text, border = VelaTheme.cardBorder, content = content)
}

/**
 * A row of a list: an optional [icon] (or [leading] picture), a [title] with a line under it, and something at the end. Grows with the text. [value] is
 * what a setting is set to; [selected] marks the row that is open or chosen. A row that is not [enabled] keeps its [supporting] line readable, which is the
 * place to say why.
 */
@Composable
fun VelaListItem(
    title: String, modifier: Modifier = Modifier, supporting: String? = null, icon: ImageVector? = null, onClick: (() -> Unit)? = null,
    enabled: Boolean = true, destructive: Boolean = false, leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
    value: String? = null, selected: Boolean = false, role: Role = Role.Button, below: (@Composable () -> Unit)? = null,
) {
    val marked = if (selected) modifier.background(MaterialTheme.colorScheme.secondaryContainer).semantics { this.selected = true } else modifier
    RowBody(
        title, (if (onClick != null) marked.clickable(enabled = enabled, role = role, onClick = onClick) else marked),
        supporting, icon, enabled, destructive, leading, trailing, value, below,
    )
}

/** A choice that is on or off. The whole row switches it, so a thumb does not have to hit the switch. */
@Composable
fun VelaSwitchRow(
    title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, supporting: String? = null, icon: ImageVector? = null, enabled: Boolean = true,
) {
    RowBody(
        title, modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange), supporting, icon, enabled,
        trailing = { Switch(checked, null, enabled = enabled) },
    )
}

/** The switch at the end of a row that does something else when it is pressed, or has more at its end. A row that only switches is a [VelaSwitchRow]. */
@Composable
fun VelaRowSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) = Switch(checked, onChange, modifier)

/** A row of a list to choose several things from, such as the channels of a group. */
@Composable
fun VelaCheckRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, supporting: String? = null, leading: (@Composable () -> Unit)? = null) =
    RowBody(title, modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChange), supporting, null, leading = leading, trailing = { androidx.compose.material3.Checkbox(checked, null) })

/** The name of a page that has to say it itself, where no bar does (a desktop's bar holds the app's name and the search), with what belongs to the whole page at its end. */
@Composable
fun VelaPageTitle(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) = Row(
    modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    trailing?.invoke()
}

@Composable
internal fun RowBody(
    title: String, modifier: Modifier, supporting: String?, icon: ImageVector?, enabled: Boolean = true, destructive: Boolean = false,
    leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, value: String? = null, below: (@Composable () -> Unit)? = null,
) {
    val s = VelaTheme.styles.row
    val c = MaterialTheme.colorScheme
    val faint = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA)
    Row(
        modifier.fillMaxWidth().heightIn(min = s.minHeight).padding(horizontal = s.padding, vertical = s.verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) Box(faint) { leading() }
        else if (icon != null) Icon(icon, null, faint.size(s.icon), tint = if (destructive) c.error else c.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, faint, style = MaterialTheme.typography.bodyLarge, color = if (destructive) c.error else c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!supporting.isNullOrBlank()) Text(supporting, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
            if (value != null) Text(value, faint, style = MaterialTheme.typography.labelLarge, color = c.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            below?.invoke()
        }
        if (trailing != null) Box(faint) { trailing() }
    }
}
