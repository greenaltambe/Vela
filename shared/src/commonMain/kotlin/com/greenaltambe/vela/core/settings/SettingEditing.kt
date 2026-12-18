package com.greenaltambe.vela.core.settings

/** How a setting is edited. Derived from the schema alone: nothing is declared per setting. */
enum class SettingControl { TOGGLE, CHOICE, SLIDER, TEXT }

fun Setting<*>.control(): SettingControl = when {
    default is Boolean -> SettingControl.TOGGLE
    choices.isNotEmpty() -> SettingControl.CHOICE
    range != null -> SettingControl.SLIDER
    else -> SettingControl.TEXT
}

@Suppress("UNCHECKED_CAST")
private fun Setting<*>.untyped() = this as Setting<Any?>

/** The current value (global layer, falling back to the default) in the codec's string form. */
fun SettingsResolver.rawValue(setting: Setting<*>): String = setting.untyped().let { it.codec.encode(resolve(it)) }

fun SettingsResolver.isOverridden(setting: Setting<*>, layer: SettingLayer = SettingLayer.Global): Boolean = hasValue(setting, layer)

/**
 * What is wrong with [raw] as a value of this setting, in words for the viewer, or null when it fits: it has to decode, be one of the choices, lie
 * in the range and pass the setting's own check. Editing and restoring a backup both ask here.
 */
fun Setting<*>.problemWith(raw: String): String? {
    val s = untyped()
    val value = s.codec.decode(raw) ?: return "This is not a value Vela understands."
    if (s.choices.isNotEmpty() && s.choices.none { it.raw == raw }) return "This is not one of the choices."
    s.range?.let { r -> val n = raw.toDoubleOrNull(); if (n == null || n < r.min || n > r.max) return "This has to be a number from ${r.min} to ${r.max}." }
    return s.problem(value)
}

/** Sets the global value from its string form. False, and nothing written, if [problemWith] objects to it. */
fun SettingsResolver.setRaw(setting: Setting<*>, raw: String): Boolean {
    val s = setting.untyped()
    if (s.problemWith(raw) != null) return false
    set(s, s.codec.decode(raw))
    return true
}

/** Why [setting] does nothing right now (what it depends on is not set), or null when it applies. A dependency can itself depend on something. */
fun SettingsResolver.unavailableReason(setting: Setting<*>): String? {
    @Suppress("UNCHECKED_CAST") val d = setting.dependsOn as SettingDependency<Any?>? ?: return null
    return unavailableReason(d.on) ?: d.reason.takeUnless { d.met(resolve(d.on)) }
}

fun SettingsResolver.resetToDefault(setting: Setting<*>) = clear(setting, SettingLayer.Global)

/** Settings grouped by section in display order; with a non-blank [query], only those [Settings.search] finds. */
fun settingsBySection(query: String = "", all: List<Setting<*>> = Settings.all): List<Pair<SettingSection, List<Setting<*>>>> {
    val shown = if (query.isBlank()) all else Settings.search(query, all)
    return SettingSection.entries.mapNotNull { section -> shown.filter { it.section == section }.takeIf { it.isNotEmpty() }?.let { section to it } }
}
