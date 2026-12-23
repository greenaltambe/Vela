package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** Looks like the search field and opens the page that has it: the place to start a search from a page that shows other things too. */
@Composable
fun VelaSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier, text: String = "Search videos") {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = VelaTheme.styles.field.searchHeight).clip(CircleShape).background(VelaTheme.surfaces.field).clickable(role = Role.Button, onClick = onClick).padding(horizontal = VelaTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.search, null, Modifier.size(VelaTheme.styles.row.icon), tint = c.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A text field: a low card with its [label] in small letters over what is typed, where it stays readable while there is text. [error] replaces [supporting] and turns the outline red.
 * Searching has its own field, `VelaSearchField`.
 */
@Composable
fun VelaTextField(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, placeholder: String? = null,
    supporting: String? = null, error: String? = null, icon: ImageVector? = null, enabled: Boolean = true, singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None, trailing: (@Composable () -> Unit)? = null, minLines: Int = 1, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, fieldTag: String? = null,
) {
    val s = VelaTheme.styles.field
    val space = VelaTheme.spacing
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // With nothing to read in it, the label takes the place of the text; it moves up for what is typed.
    val resting = value.isEmpty() && placeholder == null && !focused
    val outline = when { error != null -> c.error; focused -> c.primary; else -> Color.Transparent }
    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ALPHA), verticalArrangement = Arrangement.spacedBy(space.xs)) {
        BasicTextField(
            value, onValueChange, (if (fieldTag != null) Modifier.testTag(fieldTag) else Modifier).fillMaxWidth().semantics { contentDescription = label; if (error != null) error(error) }, enabled = enabled, singleLine = singleLine, minLines = minLines, maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface), cursorBrush = SolidColor(c.primary), interactionSource = interaction,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, visualTransformation = visualTransformation,
        ) { field ->
            Row(
                Modifier.clip(s.shape).background(VelaTheme.surfaces.field).border(s.outline, outline, s.shape).heightIn(min = s.minHeight).padding(start = space.md, end = if (trailing == null) space.md else space.xs),
                horizontalArrangement = Arrangement.spacedBy(space.smd), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, null, Modifier.size(VelaTheme.styles.button.icon), tint = c.onSurfaceVariant)
                Column(Modifier.weight(1f).padding(vertical = s.verticalPadding)) {
                    if (!resting) Text(label, style = MaterialTheme.typography.labelMedium, color = if (error != null) c.error else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box {
                        if (resting) Text(label, style = MaterialTheme.typography.bodyLarge, color = if (error != null) c.error else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        else if (value.isEmpty() && placeholder != null) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant.copy(alpha = HINT_ALPHA), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        field()
                    }
                }
                trailing?.invoke()
            }
        }
        (error ?: supporting)?.let { Text(it, Modifier.padding(horizontal = space.md), style = MaterialTheme.typography.bodySmall, color = if (error != null) c.error else c.onSurfaceVariant) }
    }
}

/**
 * A compact filter or choice. It is drawn small, and with touch the space around it can be pressed too. [opensMenu] adds the arrow of a chip that opens
 * a [VelaMenu] with its choices, such as the sort order. [quiet] shows "on" as a tick and an outline instead of the filled look, for a filter in a row
 * right under filled chips such as tabs.
 */
@Composable
fun VelaChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, opensMenu: Boolean = false, enabled: Boolean = true, /** Says what it does where it has only an [icon] and no word. */ iconLabel: String? = null, quiet: Boolean = false) {
    val s = VelaTheme.styles.chip
    val c = MaterialTheme.colorScheme
    val outlined = quiet && selected
    val shownIcon = if (outlined) AppIcons.check else icon
    // Kept for the chip that is not chosen too, so that choosing it does not make the control anew.
    val blends = !quiet && Accent.look != null
    val on = if (quiet) c.onSurface else Accent.onBrush
    val chip = @Composable { m: Modifier ->
        FilterChip(
            selected, onClick,
            { if (label.isEmpty() && icon != null) Icon(icon, iconLabel, Modifier.size(s.icon)) else Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            m.heightIn(min = s.height), enabled = enabled, shape = s.shape, border = if (outlined) androidx.compose.foundation.BorderStroke(1.dp, c.outline) else null, contentPadding = PaddingValues(horizontal = s.padding),
            leadingIcon = shownIcon?.takeIf { label.isNotEmpty() }?.let { i -> { Icon(i, null, Modifier.size(s.icon)) } },
            trailingIcon = if (opensMenu) ({ Icon(AppIcons.chevronDown, null, Modifier.size(s.icon)) }) else null,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = VelaTheme.surfaces.field, labelColor = c.onSurface, iconColor = c.onSurfaceVariant, disabledContainerColor = VelaTheme.surfaces.field.let { it.copy(alpha = it.alpha * DISABLED_ALPHA) },
                selectedContainerColor = if (quiet) c.surface else if (blends) androidx.compose.ui.graphics.Color.Transparent else c.primary, selectedLabelColor = on, selectedLeadingIconColor = on, selectedTrailingIconColor = on,
            ),
        )
    }
    if (blends) AccentGround(s.shape, modifier) { ground -> chip(if (selected) ground else Modifier) } else PlatformTarget { chip(modifier) }
}

/**
 * Two or three short choices next to each other, the chosen one filled; under each other when the words do not fit, as with very large text. More or longer
 * ones go in a [VelaChoiceSheet]. [tag] names choice i as "tag.i".
 */
@Composable
fun VelaSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tag: String? = null) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(options, style, density) { with(density) { options.maxOf { measurer.measure(it, style).size.width }.toDp() } }
    fun choice(i: Int) = if (tag != null) Modifier.testTag("$tag.$i") else Modifier
    BoxWithConstraints((if (tag != null) modifier.testTag(tag) else modifier).fillMaxWidth()) {
        // Next to the words, a segment has its own padding and the check mark of the chosen one.
        if ((widest + 56.dp) * options.size <= maxWidth) PlatformTarget {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, label ->
                    SegmentedButton(i == selected, { onSelect(i) }, SegmentedButtonDefaults.itemShape(i, options.size), choice(i), enabled = enabled) { Text(label, style = style, maxLines = 1) }
                }
            }
        } else Column {
            options.forEachIndexed { i, label ->
                Row(
                    choice(i).fillMaxWidth().selectable(i == selected, enabled = enabled, role = Role.RadioButton) { onSelect(i) }.heightIn(min = VelaTheme.styles.target),
                    horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(i == selected, null, enabled = enabled)
                    Text(label, Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

/** A title with a [VelaSegments] under it, as a row of a group. */
@Composable
fun VelaSegmentsRow(
    title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, supporting: String? = null, enabled: Boolean = true, tag: String? = null,
) = RowBody(title, modifier, supporting, null, enabled, below = { VelaSegments(options, selected, onSelect, Modifier.padding(top = VelaTheme.spacing.sm), enabled, tag) })

/**
 * A number to slide, as a row of a group: the [value] in words ([label]) at the end of the title line and the slider under it. [onChange] comes once, when
 * the finger lifts. [step] is the distance between the values it stops at. [onReset] puts the default back; without one there is nothing to reset, and the
 * button keeps its place so the row does not jump. [tag] names the parts "tag.value", "tag.slider" and "tag.reset".
 */
@Composable
fun VelaSliderRow(
    title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, label: (Float) -> String, modifier: Modifier = Modifier,
    step: Float? = null, supporting: String? = null, enabled: Boolean = true, onReset: (() -> Unit)? = null, tag: String = "slider",
) {
    val s = VelaTheme.styles.row
    var dragging by remember(value) { mutableStateOf<Float?>(null) }
    fun snap(v: Float) = (if (step == null) v else range.start + kotlin.math.round((v - range.start) / step) * step).coerceIn(range)
    val shown = dragging?.let(::snap) ?: value
    // Tick marks only when there are few steps; a long range snaps to its step without a dot for each.
    val steps = step?.let { kotlin.math.round((range.endInclusive - range.start) / it).toInt() - 1 }?.takeIf { it in 1..9 } ?: 0
    val faint = if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA)
    Column(modifier.fillMaxWidth().padding(horizontal = s.padding, vertical = s.verticalPadding)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(title, faint.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(label(shown), faint.testTag("$tag.value"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
            VelaIconButton(AppIcons.refresh, "Reset $title", { onReset?.invoke() }, Modifier.alpha(if (onReset != null) 1f else 0f).testTag("$tag.reset"), enabled = onReset != null && enabled)
        }
        if (!supporting.isNullOrBlank()) Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5, overflow = TextOverflow.Ellipsis)
        Slider(
            (dragging ?: value).coerceIn(range), { dragging = it }, enabled = enabled, valueRange = range, steps = steps,
            onValueChangeFinished = { dragging?.let { onChange(snap(it)) }; dragging = null },
            modifier = Modifier.semantics { contentDescription = title; stateDescription = label(shown) }.testTag("$tag.slider"),
        )
    }
}

/** An example in an empty field is fainter than its label, so that it does not read as something typed. */
private const val HINT_ALPHA = 0.7f
