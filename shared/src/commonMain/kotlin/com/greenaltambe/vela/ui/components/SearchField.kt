package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.theme.AppIcons

/**
 * The search field: a Material filled text field in a pill, the search icon at its start (it submits), a clear button at its end. The keyboard's
 * search key (Enter) submits. Text that arrives from outside (the current query when the field opens, a suggestion filled in) has the cursor
 * after it, ready to type on.
 */
@Composable
fun VelaSearchField(
    value: String, onValueChange: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "Search videos", focusRequester: FocusRequester? = null,
    /** A slimmer field (desktop: 48 dp instead of 56). */
    compact: Boolean = false,
    tag: String = "search",
) {
    // The field keeps its own cursor; a plain string value would leave it at the start of text it did not type itself.
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    TextField(
        shown, { typed = it; if (it.text != value) onValueChange(it.text) },
        modifier = modifier.heightIn(min = if (compact) 48.dp else 56.dp).let { if (focusRequester != null) it.focusRequester(focusRequester) else it }.testTag("$tag.field"),
        singleLine = true, shape = CircleShape,
        placeholder = { Text(placeholder, maxLines = 1) },
        leadingIcon = { IconButton(onClick = onSubmit, enabled = value.isNotBlank(), modifier = Modifier.testTag("$tag.submit")) { Icon(AppIcons.search, "Search") } },
        trailingIcon = if (value.isNotEmpty()) ({ IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(40.dp).testTag("$tag.clear")) { Icon(AppIcons.close, "Clear") } }) else null,
        colors = TextFieldDefaults.colors(focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, disabledIndicatorColor = androidx.compose.ui.graphics.Color.Transparent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
    )
}
