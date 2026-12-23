package com.greenaltambe.vela.core.settings

/** Where a button of the navigation is. [BOTTOM] is the bar that holds the pages: the bottom bar of a phone, the side bar of a wide window. */
enum class NavPlace { BOTTOM, TOP, OFF }

/** Which buttons the two bars hold, in order. A button in neither is off. */
data class NavLayout(val bottom: List<NavTab>, val top: List<NavTab>) {
    val shown: List<NavTab> get() = bottom + top

    fun placeOf(tab: NavTab): NavPlace = when (tab) { in bottom -> NavPlace.BOTTOM; in top -> NavPlace.TOP; else -> NavPlace.OFF }

    fun without(tabs: Collection<NavTab>): NavLayout = if (shown.none { it in tabs }) this else NavLayout(bottom - tabs.toSet(), top - tabs.toSet())
}

/** What a change of the layout came to: the new [layout], or null and a [refusal] in words for the viewer. */
class NavChange private constructor(val layout: NavLayout?, val refusal: String?) {
    companion object {
        fun to(layout: NavLayout) = NavChange(layout, null)
        fun refused(why: String) = NavChange(null, why)
    }
}

/**
 * The buttons a device has and what may be where. Phones and tablets share one layout, computers another. On a computer the search field is always in the
 * top bar, so Search is no button there; on a phone Explore is a part of Search.
 */
enum class NavRules(val buttons: List<NavTab>, val default: NavLayout, val bottomMax: Int) {
    PHONE(
        listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY, NavTab.SEARCH, NavTab.NOTIFICATIONS, NavTab.DOWNLOADS),
        NavLayout(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY, NavTab.SEARCH), listOf(NavTab.NOTIFICATIONS)), 5,
    ),
    DESKTOP(
        listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY, NavTab.NOTIFICATIONS, NavTab.DOWNLOADS),
        NavLayout(listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY), listOf(NavTab.NOTIFICATIONS)), Int.MAX_VALUE,
    );

    /**
     * Puts [tab] into another bar, or into none. [hidden] are buttons that are listed but not shown (Shorts while they are off throughout the app): they take
     * no room. With [beforeLast] a button that is new at the bottom goes before the last one, which is set apart there. [bar] is the bottom's name for messages.
     */
    fun place(layout: NavLayout, tab: NavTab, to: NavPlace, hidden: Set<NavTab> = emptySet(), beforeLast: Boolean = false, bar: String = "bottom bar"): NavChange {
        if (layout.placeOf(tab) == to) return NavChange.to(layout)
        val rest = layout.without(listOf(tab))
        if (to != NavPlace.BOTTOM && rest.bottom.none { it in CORE }) return NavChange.refused("${tab.title} has to stay: Home, Subscriptions or Library must be in the $bar.")
        return when (to) {
            NavPlace.OFF -> NavChange.to(rest)
            NavPlace.TOP -> {
                val room = if (rest.top.size < TOP_MAX) rest else rest.without(rest.top.filter { it in hidden })
                if (room.top.size >= TOP_MAX) NavChange.refused("The top bar is full. Move one of its two buttons first.") else NavChange.to(room.copy(top = room.top + tab))
            }
            NavPlace.BOTTOM -> {
                val room = if (rest.bottom.size < bottomMax) rest else rest.without(rest.bottom.filter { it in hidden })
                if (room.bottom.size >= bottomMax) return NavChange.refused("The $bar is full. Move one of its five buttons first.")
                val at = if (beforeLast && room.bottom.isNotEmpty()) room.bottom.lastIndex else room.bottom.size
                NavChange.to(room.copy(bottom = room.bottom.toMutableList().apply { add(at, tab) }))
            }
        }
    }

    /** Moves [tab] one place towards the start or the end of its own bar, past buttons that are not shown. */
    fun move(layout: NavLayout, tab: NavTab, later: Boolean, hidden: Set<NavTab> = emptySet()): NavLayout {
        fun moved(list: List<NavTab>): List<NavTab> {
            val from = list.indexOf(tab)
            val range = if (later) from + 1..list.lastIndex else from - 1 downTo 0
            val to = range.firstOrNull { list[it] !in hidden } ?: return list
            return list.toMutableList().apply { add(to, removeAt(from)) }
        }
        return if (tab in layout.bottom) layout.copy(bottom = moved(layout.bottom)) else if (tab in layout.top) layout.copy(top = moved(layout.top)) else layout
    }

    /** Shows Shorts again: where the button was, else after Home, else wherever there is room. */
    fun withShorts(layout: NavLayout, beforeLast: Boolean, bar: String): NavChange {
        if (NavTab.SHORTS in layout.shown) return NavChange.to(layout)
        val below = place(layout, NavTab.SHORTS, NavPlace.BOTTOM, beforeLast = beforeLast, bar = bar)
        val new = below.layout ?: return place(layout, NavTab.SHORTS, NavPlace.TOP, bar = bar).layout?.let(NavChange::to) ?: NavChange.refused("Both bars are full. Move one of their buttons first.")
        val home = new.bottom.indexOf(NavTab.HOME)
        return NavChange.to(if (home < 0) new else new.copy(bottom = (new.bottom - NavTab.SHORTS).toMutableList().apply { add(home + 1, NavTab.SHORTS) }))
    }

    /** What a layout from elsewhere (a file, another version of the app) comes to under these rules; null when it leaves no way around. */
    fun checked(bottom: List<NavTab>, top: List<NavTab>): NavLayout? {
        val below = bottom.filter { it in buttons }.distinct().take(bottomMax)
        if (below.none { it in CORE }) return null
        return NavLayout(below, top.filter { it in buttons && it !in below }.distinct().take(TOP_MAX))
    }

    /** `HOME,LIBRARY|SEARCH`: the bottom, then the top. */
    val codec = object : SettingCodec<NavLayout> {
        override fun encode(value: NavLayout) = value.bottom.joinToString(",") { it.name } + "|" + value.top.joinToString(",") { it.name }
        override fun decode(raw: String): NavLayout? {
            val bars = raw.split('|').map { bar -> bar.split(',').mapNotNull { name -> NavTab.entries.firstOrNull { it.name == name.trim() } } }
            return if (bars.size != 2) null else checked(bars[0], bars[1])
        }
    }

    companion object {
        /** Beside the account picture, which is always there. */
        const val TOP_MAX = 2

        /** One of these has to be at the bottom: they have the account picture in their top bar, which is the way to the settings. */
        val CORE = setOf(NavTab.HOME, NavTab.SUBSCRIPTIONS, NavTab.LIBRARY)

        fun of(computer: Boolean): NavRules = if (computer) DESKTOP else PHONE
    }
}

/** A button's name where there is room for all of it. */
val NavTab.title: String get() = when (this) {
    NavTab.HOME -> "Home"; NavTab.SHORTS -> "Shorts"; NavTab.SUBSCRIPTIONS -> "Subscriptions"; NavTab.LIBRARY -> "Library"
    NavTab.SEARCH -> "Search"; NavTab.DOWNLOADS -> "Downloads"; NavTab.EXPLORE -> "Explore"; NavTab.NOTIFICATIONS -> "Notifications"
}

/** The setting that holds the layout of this kind of device. */
val NavRules.setting: Setting<NavLayout> get() = if (this == NavRules.DESKTOP) LookSettings.desktopLayout else LookSettings.phoneLayout

/** Buttons that keep their place in the layout but are not shown. */
fun SettingsResolver.hiddenButtons(): Set<NavTab> = if (shortsEnabled()) emptySet() else setOf(NavTab.SHORTS)

/** Whether the last button of the bottom bar stands apart from the others. */
fun SettingsResolver.lastButtonApart(): Boolean = resolve(LookSettings.lastApart) && resolve(LookSettings.bottomBar) == BottomBarStyle.FLOATING

/** What the Shorts page offers. [NO_BUTTON]: only the button is gone, Shorts stay in feeds, on channels and in search. */
enum class ShortsShown { ON, NO_BUTTON, OFF }

fun SettingsResolver.shortsShown(rules: NavRules): ShortsShown = when {
    !shortsEnabled() -> ShortsShown.OFF
    NavTab.SHORTS in resolve(rules.setting).shown -> ShortsShown.ON
    else -> ShortsShown.NO_BUTTON
}

/** Writes the choice of the Shorts page: the one setting the Shorts settings have too, and the button. Returns why not, or null when it is done. */
fun SettingsResolver.setShortsShown(rules: NavRules, to: ShortsShown, bar: String): String? {
    val layout = resolve(rules.setting)
    val new = when (to) {
        ShortsShown.OFF -> layout
        ShortsShown.NO_BUTTON -> layout.without(listOf(NavTab.SHORTS))
        ShortsShown.ON -> rules.withShorts(layout, lastButtonApart() && rules == NavRules.PHONE, bar).let { it.layout ?: return it.refusal }
    }
    batch {
        if (new != layout) set(rules.setting, new)
        if (shortsEnabled() != (to != ShortsShown.OFF)) set(Settings.shortsMode, if (to == ShortsShown.OFF) ShortsMode.HIDE else ShortsMode.SHOW)
    }
    return null
}
