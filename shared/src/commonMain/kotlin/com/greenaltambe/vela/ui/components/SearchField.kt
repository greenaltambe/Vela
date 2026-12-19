package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * The search field, the same everywhere: a pill in the chips' quiet colour, as high as a button, with the search icon at its start (it submits) and a clear button at
 * its end. The keyboard's search key (Enter) submits. Text that arrives from outside (the current query when the field opens, a suggestion filled in) has the cursor
 * after it, ready to type on.
 */
@Composable
fun VelaSearchField(
    value: String, onValueChange: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "Search videos", focusRequester: FocusRequester? = null, tag: String = "search",
) {
    // The field keeps its own cursor; a plain string value would leave it at the start of text it did not type itself.
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    val s = VelaTheme.styles.field
    val pill = VelaTheme.styles.button.shape
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        shown, { typed = it; if (it.text != value) onValueChange(it.text) },
        modifier = modifier.let { if (focusRequester != null) it.focusRequester(focusRequester) else it }.semantics { contentDescription = placeholder }.testTag("$tag.field"),
        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary), interactionSource = interaction,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
    ) { field ->
        Row(Modifier.fillMaxWidth().clip(pill).background(VelaTheme.surfaces.field).border(s.outline, if (focused) c.primary else Color.Transparent, pill).heightIn(min = s.searchHeight), verticalAlignment = Alignment.CenterVertically) {
            End(AppIcons.search, "Search", value.isNotBlank(), onSubmit, "$tag.submit")
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                field()
            }
            if (value.isNotEmpty()) End(AppIcons.close, "Clear", true, { onValueChange("") }, "$tag.clear") else Spacer(Modifier.width(VelaTheme.spacing.md))
        }
    }
}

/** The icon at one end of the pill: a round place as high as the pill, so that the icon has the same room on three sides. */
@Composable
private fun End(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, tag: String) =
    Box(Modifier.size(VelaTheme.styles.field.searchHeight).clip(VelaTheme.styles.button.shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(VelaTheme.styles.button.icon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
