package com.greenaltambe.vela.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import com.greenaltambe.vela.core.settings.Setting
import com.greenaltambe.vela.core.settings.SettingControl
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.control
import com.greenaltambe.vela.core.settings.description
import com.greenaltambe.vela.core.settings.isOverridden
import com.greenaltambe.vela.core.settings.problemWith
import com.greenaltambe.vela.core.settings.rawValue
import com.greenaltambe.vela.core.settings.resetToDefault
import com.greenaltambe.vela.core.settings.setRaw
import com.greenaltambe.vela.core.settings.title
import com.greenaltambe.vela.core.settings.unavailableReason
import com.greenaltambe.vela.core.settings.unit
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaChoiceSheet
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaSegmentsRow
import com.greenaltambe.vela.ui.designsystem.VelaSliderRow
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.ui.designsystem.VelaTextField
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.theme.AppIcons

/**
 * One generated row per setting, from the schema alone (the control comes from [control]): a switch row, two or three short options as segmented
 * buttons, any longer list as a picker row that opens a sheet, a slider with its value and unit, a text value that opens a dialog. It lies in a group
 * of a settings page. Every change raises an undo toast; the title and the one-line description come from the copy table. A setting whose
 * dependency is not met is greyed out and says what it needs.
 */
@Composable
fun SettingItem(settings: SettingsResolver, setting: Setting<*>, revision: Int, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    val toasts = LocalUndoToasts.current
    val raw = remember(revision, setting) { settings.rawValue(setting) }
    val overridden = remember(revision, setting) { settings.isOverridden(setting) }
    val missing = remember(revision, setting) { settings.unavailableReason(setting) }
    val enabled = missing == null
    val tag = "setting.${setting.key}"
    val title = setting.title
    val supporting = missing ?: setting.description

    fun word(value: String) = setting.choices.firstOrNull { it.raw == value }?.label ?: if (value == "true") "On" else if (value == "false") "Off" else value
    /** Writes [value] and offers Undo, which restores the previous stored value (or "not set"). */
    fun write(value: String) {
        if (value == raw) return
        val before = if (overridden) raw else null
        if (settings.setRaw(setting, value)) toasts.show("$title → ${word(value)}") { if (before == null) settings.resetToDefault(setting) else settings.setRaw(setting, before) }
    }
    fun reset() {
        if (!overridden) return
        val before = raw
        settings.resetToDefault(setting)
        toasts.show("$title reset") { settings.setRaw(setting, before) }
    }
    var open by remember { mutableStateOf(false) }

    Box(modifier.fillMaxWidth().then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier).testTag(tag)) {
        when (setting.control()) {
            SettingControl.TOGGLE -> VelaSwitchRow(title, raw == "true", { write(it.toString()) }, Modifier.testTag("$tag.switch"), supporting, enabled = enabled)
            SettingControl.CHOICE -> {
                val segmented = setting.choices.size in 2..3 && setting.choices.maxOf { it.label.length } * setting.choices.size <= 36
                if (segmented) VelaSegmentsRow(
                    title, setting.choices.map { it.label }, setting.choices.indexOfFirst { it.raw == raw }, { write(setting.choices[it].raw) }, supporting = supporting, enabled = enabled, tag = "$tag.pills",
                ) else VelaListItem(
                    title, supporting = supporting, value = word(raw), enabled = enabled, onClick = { open = true }, trailing = { Icon(AppIcons.chevronDown, null) },
                )
                if (open) VelaChoiceSheet(
                    title, setting.choices.map { c -> VelaAction(c.label, selected = c.raw == raw, tag = "$tag.option.${c.raw}") { write(c.raw) } }, { open = false }, Modifier.testTag("$tag.sheet"),
                    last = if (overridden) VelaAction("Reset to default", AppIcons.refresh, tag = "$tag.default") { reset() } else null, searchTag = "$tag.search",
                )
            }
            SettingControl.SLIDER -> {
                val range = setting.range!!
                VelaSliderRow(
                    title, raw.toFloatOrNull() ?: range.min.toFloat(), range.min.toFloat()..range.max.toFloat(), { write(it.toString()) }, { formatNumber(it.toDouble()) + setting.unit },
                    step = range.step?.toFloat(), supporting = supporting, enabled = enabled, onReset = if (overridden) ::reset else null, tag = tag,
                )
            }
            SettingControl.TEXT -> {
                VelaListItem(title, supporting = supporting, value = raw.ifBlank { "Not set" }, enabled = enabled, onClick = { open = true }, trailing = { Icon(AppIcons.edit, null) })
                if (open) SettingTextDialog(setting, raw, overridden, onSave = { write(it) }, onReset = { reset() }, onDismiss = { open = false })
            }
        }
    }
}

/** 12 or 0.25, not 12.0 or 0.2500. */
internal fun formatNumber(v: Double): String = if (v == kotlin.math.round(v)) v.toLong().toString() else "%.2f".format(v).trimEnd('0').trimEnd('.')

/** A text setting's value in a dialog: one write when saved, not one per keystroke. A value that does not fit stays in the dialog, which says why. */
@Composable
private fun SettingTextDialog(setting: Setting<*>, raw: String, overridden: Boolean, onSave: (String) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    val tag = "setting.${setting.key}"
    var draft by remember { mutableStateOf(raw) }
    var problem by remember { mutableStateOf<String?>(null) }
    val uri = setting.key.endsWith("server", ignoreCase = true) || setting.key.endsWith("url", ignoreCase = true)
    VelaDialog(
        setting.title, onDismiss,
        VelaAction("Save", tag = "$tag.save") {
            val value = draft.trim()
            problem = if (value == raw) null else setting.problemWith(value)
            if (problem == null) { onSave(value); onDismiss() }
        },
        text = setting.description.ifBlank { null },
    ) {
        VelaTextField(
            draft, { draft = it; problem = null }, "Value", error = problem, singleLine = false, maxLines = 4, fieldTag = "$tag.field",
            keyboardOptions = KeyboardOptions(keyboardType = if (uri) KeyboardType.Uri else KeyboardType.Text),
        )
        if (overridden) VelaButton("Reset to default", { onReset(); onDismiss() }, Modifier.testTag("$tag.default"), ButtonKind.TEXT)
    }
}
