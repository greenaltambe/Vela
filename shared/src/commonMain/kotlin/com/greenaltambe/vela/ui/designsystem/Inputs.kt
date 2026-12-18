package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * A text field with its [label] above it, where it stays readable while there is text. [error] replaces [supporting] and turns the outline red.
 * Searching has its own field, `VelaSearchField`.
 */
@Composable
fun VelaTextField(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, placeholder: String? = null,
    supporting: String? = null, error: String? = null, icon: ImageVector? = null, enabled: Boolean = true, singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None, trailing: (@Composable () -> Unit)? = null,
) {
    val s = VelaTheme.styles.field
    val space = VelaTheme.spacing
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val outline = when { error != null -> c.error; focused -> c.primary; else -> Color.Transparent }
    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ALPHA), verticalArrangement = Arrangement.spacedBy(space.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (error != null) c.error else c.onSurface)
        BasicTextField(
            value, onValueChange, Modifier.fillMaxWidth().semantics { contentDescription = label; if (error != null) error(error) }, enabled = enabled, singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary), interactionSource = interaction,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, visualTransformation = visualTransformation,
        ) { field ->
            Row(
                Modifier.clip(s.shape).background(VelaTheme.surfaces.field).border(2.dp, outline, s.shape).heightIn(min = s.minHeight).padding(horizontal = space.md, vertical = space.sm),
                horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, null, Modifier.size(VelaTheme.styles.button.icon), tint = c.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder != null) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    field()
                }
                trailing?.invoke()
            }
        }
        (error ?: supporting)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (error != null) c.error else c.onSurfaceVariant) }
    }
}

/**
 * A compact filter or choice. It is drawn small, and with touch the space around it can be pressed too. [opensMenu] adds the arrow of a chip that opens
 * a [VelaMenu] with its choices, such as the sort order.
 */
@Composable
fun VelaChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, opensMenu: Boolean = false, enabled: Boolean = true) {
    val s = VelaTheme.styles.chip
    val c = MaterialTheme.colorScheme
    PlatformTarget {
        FilterChip(
            selected, onClick, { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier.heightIn(min = s.height), enabled = enabled, shape = s.shape, border = null, contentPadding = PaddingValues(horizontal = s.padding),
            leadingIcon = icon?.let { i -> { Icon(i, null, Modifier.size(s.icon)) } },
            trailingIcon = if (opensMenu) ({ Icon(AppIcons.chevronDown, null, Modifier.size(s.icon)) }) else null,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = VelaTheme.surfaces.field, labelColor = c.onSurface, iconColor = c.onSurfaceVariant, disabledContainerColor = VelaTheme.surfaces.field.copy(alpha = DISABLED_ALPHA),
                selectedContainerColor = c.primary, selectedLabelColor = c.onPrimary, selectedLeadingIconColor = c.onPrimary, selectedTrailingIconColor = c.onPrimary,
            ),
        )
    }
}
