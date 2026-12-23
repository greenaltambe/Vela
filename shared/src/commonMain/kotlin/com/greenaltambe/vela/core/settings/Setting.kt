package com.greenaltambe.vela.core.settings

interface SettingCodec<T> {
    fun encode(value: T): String
    fun decode(raw: String): T?
}

object SettingCodecs {
    val boolean = object : SettingCodec<Boolean> {
        override fun encode(value: Boolean) = value.toString()
        override fun decode(raw: String) = raw.toBooleanStrictOrNull()
    }

    val string = object : SettingCodec<String> {
        override fun encode(value: String) = value
        override fun decode(raw: String) = raw
    }

    val float = object : SettingCodec<Float> {
        override fun encode(value: Float) = value.toString()
        override fun decode(raw: String) = raw.toFloatOrNull()
    }

    /** [gone] says what takes the place of a value that no longer exists but may still be stored, synced or in a backup. */
    fun <E : Enum<E>> enum(entries: List<E>, gone: Map<String, E> = emptyMap()) = object : SettingCodec<E> {
        override fun encode(value: E) = value.name
        override fun decode(raw: String) = entries.firstOrNull { it.name == raw } ?: gone[raw]
    }
}

/** Groups settings on the settings screen; declared in display order. */
enum class SettingSection(val title: String) {
    APPEARANCE("Appearance"),
    PLAYBACK("Playback"),
    FEED("Feed"),
    LIBRARY("Library and history"),
    DOWNLOADS("Downloads"),
    MODULES("Modules"),
    ACCOUNT("Account"),
    ADVANCED("Advanced"),
}

/** One selectable value of an enumerated setting; [raw] is what the codec stores. */
class SettingChoice(val raw: String, val label: String)

/** The two apps. A setting that only one of them reads names it in [Setting.onlyOn]. */
enum class SettingPlatform { ANDROID, DESKTOP }

/** Allowed numeric span for a slider-style setting. */
class SettingRange(val min: Double, val max: Double, val step: Double? = null) {
    init { require(min < max) { "Empty range $min..$max" } }
}

/**
 * A setting that only does something while [on] has a fitting value: pure black needs a dark theme. The row is then greyed out and shows [reason];
 * the value itself is kept, so switching [on] back restores the choice. [on] has to be declared above the setting that names it.
 */
class SettingDependency<T>(val on: Setting<T>, val reason: String, val met: (T) -> Boolean)

/** One option, declared once. UI, backup/restore, validation and search all read from this. */
class Setting<T>(
    val key: String,
    val default: T,
    val scope: SettingScope,
    val label: String,
    val keywords: List<String>,
    val codec: SettingCodec<T>,
    val section: SettingSection,
    /** Options for enumerated settings; empty when the value isn't a pick-one. */
    val choices: List<SettingChoice> = emptyList(),
    /** Bounds for numeric settings; null when unbounded or not numeric. */
    val range: SettingRange? = null,
    /** One or two sentences for the (i) tooltip where the setting is not obvious; empty when the label says it all. */
    val info: String = "",
    /** What has to be set for this one to matter; null when it always does. */
    val dependsOn: SettingDependency<*>? = null,
    /** For typed text: what is wrong with a value, in words for the viewer, or null when it is fine. Choices and [range] are checked anyway. */
    val problem: (T) -> String? = { null },
    /** The app that reads it, where the other does not: the other hides the row. The value is still kept, synced and backed up there. Null: both. */
    val onlyOn: SettingPlatform? = null,
)
