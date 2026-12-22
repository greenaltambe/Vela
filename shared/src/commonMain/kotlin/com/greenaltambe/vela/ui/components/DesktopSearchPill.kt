package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

private fun Modifier.grown(): Modifier = this.requiredWidthIn(min = 560.dp, max = 640.dp)

/**
 * The desktop's search: the pill of the top bar is the field itself. A click or "/" grows it in place and puts the cursor in it; under it stand the recent
 * searches while nothing is typed and the suggestions while something is. Up and Down move through the list, Enter searches, Escape closes it.
 * [text] is what was searched, when a results page is open.
 */
@Composable
fun DesktopSearchPill(
    text: String, focusRequester: FocusRequester, onFocusChange: (Boolean) -> Unit, recent: () -> List<String>, suggest: suspend (String) -> List<String>,
    onSubmit: (String) -> Unit, onRemoveRecent: (String) -> Unit, onClearRecent: () -> Unit, modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var value by remember(text) { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    var focused by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(-1) }
    var revision by remember { mutableStateOf(0) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(value.text) {
        picked = -1
        suggestions = emptyList()
        val q = value.text.trim()
        if (q.length < 2 || q == text.trim()) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        suggestions = suggest(q)
    }
    val blank = value.text.isBlank() || value.text.trim() == text.trim()
    val rows = remember(blank, suggestions, revision, focused) { if (!focused) emptyList() else if (blank) recent().take(8) else suggestions.take(8) }
    fun go(q: String) { if (q.isBlank()) return; focusManager.clearFocus(); onSubmit(q.trim()) }
    val density = LocalDensity.current
    var width by remember { mutableStateOf(0) }
    var height by remember { mutableStateOf(0) }
    // Opening it grows the pill in place, over the bar's empty room on both sides.
    Box(if (focused) modifier.grown() else modifier) {
        BasicTextField(
            value, { value = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface), cursorBrush = SolidColor(cs.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { go(if (picked in rows.indices) rows[picked] else value.text) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).semantics { contentDescription = "Search" }.testTag("nav.searchField")
                .onFocusChanged { focused = it.isFocused; onFocusChange(it.isFocused) }
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionDown -> { if (rows.isNotEmpty()) picked = (picked + 1).coerceAtMost(rows.lastIndex); true }
                        Key.DirectionUp -> { if (rows.isNotEmpty()) picked = (picked - 1).coerceAtLeast(-1); true }
                        Key.Escape -> { focusManager.clearFocus(); true }
                        else -> false
                    }
                },
        ) { field ->
            Row(
                Modifier.fillMaxWidth().onSizeChanged { width = it.width; height = it.height }.height(40.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .border(VelaTheme.styles.field.outline, if (focused) cs.primary else Color.Transparent, CircleShape).padding(start = Spacing.md).testTag("nav.searchBar"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.search, "Search", tint = cs.onSurfaceVariant)
                Box(Modifier.weight(1f).padding(start = Spacing.smd)) {
                    if (value.text.isEmpty()) Text("Search", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, maxLines = 1)
                    field()
                }
                if (focused && value.text.isNotEmpty()) VelaIconButton(AppIcons.close, "Clear", { value = TextFieldValue("") }, Modifier.testTag("nav.searchClear"))
                else if (!focused) Box(
                    Modifier.padding(end = Spacing.md).border(1.dp, cs.outlineVariant, MaterialTheme.shapes.extraSmall).padding(horizontal = 7.dp, vertical = 1.dp)
                        .semantics { contentDescription = "Press slash to search" }.testTag("nav.searchHint"),
                ) { Text("/", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant) }
            }
        }
        if (focused && rows.isNotEmpty()) Popup(alignment = Alignment.TopStart, offset = IntOffset(0, height + with(density) { Spacing.xs.roundToPx() }), properties = PopupProperties(focusable = false)) {
            Surface(Modifier.width(with(density) { width.toDp() }).testTag("nav.searchPanel"), shape = MaterialTheme.shapes.extraLarge, color = VelaTheme.surfaces.floating, shadowElevation = VelaTheme.styles.menu.shadow, border = VelaTheme.cardBorder) {
                Column(Modifier.padding(vertical = Spacing.xs)) {
                    if (blank) Row(Modifier.fillMaxWidth().padding(start = Spacing.md, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        TextButton(onClick = { onClearRecent(); revision++ }, modifier = Modifier.testTag("nav.searchClearAll")) { Text("Clear all", maxLines = 1) }
                    }
                    rows.forEachIndexed { i, q ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = Spacing.xs).clip(MaterialTheme.shapes.medium).background(if (i == picked) cs.surfaceContainerHighest else Color.Transparent)
                                .clickable { go(q) }.heightIn(min = 40.dp).padding(start = Spacing.sm).testTag("nav.searchRow"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            Icon(if (blank) AppIcons.history else AppIcons.search, null, tint = cs.onSurfaceVariant)
                            Text(q, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                            Row {
                                com.greenaltambe.vela.ui.search.SearchFillButton(q, { value = TextFieldValue("$it ", TextRange(it.length + 1)) }, Modifier.testTag("nav.searchFill"))
                                if (blank) VelaIconButton(AppIcons.close, "Remove \"$q\" from history", { onRemoveRecent(q); revision++ }, Modifier.testTag("nav.searchRemove"))
                            }
                        }
                    }
                    Text("Enter to search, Esc to close", Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}
