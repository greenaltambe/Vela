package com.greenaltambe.vela.core.settings

enum class ThemeMode { SYSTEM, LIGHT, DARK }
/** The colour schemes on offer (Customize > Color scheme). The palettes themselves live in `ui/theme/Palettes.kt`. */
/** [OPEN_WATER] is the default. [MATERIAL_YOU] is made by the phone from its wallpaper (Android 12 and later); anywhere else it looks like [OPEN_WATER]. */
enum class ColorPalette { OPEN_WATER, MATERIAL_YOU, VELA_RED, CLASSIC, SAKURA, OCEAN, FOREST, TWILIGHT, SUNSET, GOLD }
/** How the seek bar is drawn: a hairline or a bold track, each with or without a round marker, a ribbon (bold with a dot, thin silky ribbons lifting off the watched part), or a wave that moves up to the current position. */
enum class ProgressStyle { LINE, EXPRESSIVE, HAIRLINE, HAIRLINE_DOT, BOLD, BOLD_DOT, RIBBON, WAVE, LIGHTNING }
enum class NavTab { HOME, SHORTS, SUBSCRIPTIONS, LIBRARY, SEARCH, DOWNLOADS, EXPLORE }

/** The bottom bar of a phone or a narrow window: [FULL] lies along the edge of the screen, [FLOATING] is a pill over the page with, at most, one button beside it. */
enum class BottomBarStyle { FULL, FLOATING }
/** What the round button beside the floating bar opens. */
enum class DetachedButton(val tab: NavTab?) { SEARCH(NavTab.SEARCH), DOWNLOADS(NavTab.DOWNLOADS), NONE(null) }

/** The tabs of the navigation, in order. Shorts only while Shorts are on, see [com.greenaltambe.vela.ui.nav.NavConfig]. Home and Explore while their switches are on; Subs and Library are always there. */
object NavTabs {
    val default = listOf(NavTab.HOME, NavTab.SHORTS, NavTab.SUBSCRIPTIONS, NavTab.EXPLORE, NavTab.LIBRARY)
}

/** How big the app's text is, on top of the system's own font size. Text never gets smaller than 12 sp, so [SMALL] mostly shrinks titles and body text. */
enum class TextSize(val factor: Float) { SMALL(0.9f), NORMAL(1f), LARGE(1.15f), LARGER(1.3f) }
/** How much room rows, buttons and page margins take. [COMPACT] never makes a touch target smaller than 48 dp. */
enum class LayoutDensity { COMFORTABLE, COMPACT }

/** The sets of icon shapes the app can wear. */
enum class IconTheme { MATERIAL, MATERIAL_ROUNDED, FLUENT, PHOSPHOR }
/** How heavy Phosphor's lines are. */
enum class PhosphorWeight { THIN, LIGHT, REGULAR, BOLD }

/**
 * The appearance settings (task 23). Every key starts with `look.`: that prefix is what makes a setting part of a Look
 * ([LookKeys]); behaviour (account safety, tier order, downloads, SponsorBlock...) never starts with it, so a Look cannot change it.
 */
object LookSettings {
    private fun <E : Enum<E>> pick(key: String, default: E, entries: List<E>, label: String, labels: Map<E, String>, keywords: List<String>, info: String = "", dependsOn: SettingDependency<*>? = null) = Setting(
        key = key, default = default, scope = SettingScope.GLOBAL, label = label, keywords = keywords, codec = SettingCodecs.enum(entries),
        section = SettingSection.APPEARANCE, choices = entries.map { SettingChoice(it.name, labels[it] ?: it.name.lowercase().replaceFirstChar(Char::uppercase)) }, info = info, dependsOn = dependsOn,
    )

    private fun flag(key: String, default: Boolean, label: String, keywords: List<String>, info: String = "", dependsOn: SettingDependency<*>? = null) = Setting(
        key = key, default = default, scope = SettingScope.GLOBAL, label = label, keywords = keywords, codec = SettingCodecs.boolean, section = SettingSection.APPEARANCE, info = info, dependsOn = dependsOn,
    )

    val theme = pick("look.theme", ThemeMode.SYSTEM, ThemeMode.entries, "Theme", mapOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), listOf("dark", "light", "mode", "appearance"))

    val colorScheme = pick(
        "look.colorScheme", ColorPalette.OPEN_WATER, ColorPalette.entries, "Color scheme",
        mapOf(ColorPalette.OPEN_WATER to "Open water", ColorPalette.MATERIAL_YOU to "Material You", ColorPalette.VELA_RED to "Vela red", ColorPalette.CLASSIC to "Classic", ColorPalette.SAKURA to "Sakura pink", ColorPalette.OCEAN to "Ocean", ColorPalette.FOREST to "Forest", ColorPalette.TWILIGHT to "Twilight", ColorPalette.SUNSET to "Sunset", ColorPalette.GOLD to "Gold"),
        listOf("color", "colour", "scheme", "palette", "accent", "pink", "red", "blue", "green", "purple", "orange", "yellow", "gold", "cute", "theme", "material you", "dynamic", "wallpaper", "open water"),
        "The accent and the tint of the surfaces, in both the light and the dark theme.",
    )

    val amoled = flag("look.amoled", false, "Pure black in dark theme", listOf("amoled", "black", "oled", "dark", "battery"), "Backgrounds become true black (cards stay a hair lighter so they still show). Saves battery on OLED screens; only applies while the dark theme is on.",
        SettingDependency(theme, "Only in the dark theme.") { it != ThemeMode.LIGHT })

    val iconTheme = pick(
        "look.iconTheme", IconTheme.MATERIAL, IconTheme.entries, "Icons",
        mapOf(IconTheme.MATERIAL to "Material", IconTheme.MATERIAL_ROUNDED to "Material Rounded", IconTheme.FLUENT to "Fluent", IconTheme.PHOSPHOR to "Phosphor"),
        listOf("icon", "icons", "theme", "material", "rounded", "fluent", "phosphor", "style", "shape"),
        "The shapes of the app's icons.",
    )

    val phosphorWeight = pick(
        "look.phosphorWeight", PhosphorWeight.REGULAR, PhosphorWeight.entries, "Phosphor line weight",
        mapOf(PhosphorWeight.THIN to "Thin", PhosphorWeight.LIGHT to "Light", PhosphorWeight.REGULAR to "Regular", PhosphorWeight.BOLD to "Bold"),
        listOf("icon", "icons", "phosphor", "weight", "thin", "light", "regular", "bold", "line"),
        "How heavy the lines of the Phosphor icons are.", SettingDependency(iconTheme, "Only with the Phosphor icons.") { it == IconTheme.PHOSPHOR },
    )

    val progressStyle = pick(
        "look.progressStyle", ProgressStyle.LINE, ProgressStyle.entries, "Progress bar",
        mapOf(ProgressStyle.LINE to "Straight", ProgressStyle.EXPRESSIVE to "Wavy (Material)", ProgressStyle.HAIRLINE to "Hairline", ProgressStyle.HAIRLINE_DOT to "Hairline + dot", ProgressStyle.BOLD to "Bold", ProgressStyle.BOLD_DOT to "Bold + dot", ProgressStyle.RIBBON to "Ribbon", ProgressStyle.WAVE to "Wave (classic)", ProgressStyle.LIGHTNING to "Lightning"),
        listOf("progress", "seek", "bar", "straight", "line", "scrubber", "timeline", "spikes", "waves", "hairline", "thumb", "lightning", "electric", "sparks"),
        "The player's seek bar. Every style is filled with the app's accent colour.",
    )
    val homeShelves = Setting(
        key = "look.home.shelves", default = HomeShelves.encode(HomeShelves.default), scope = SettingScope.GLOBAL, label = "Home shelves", keywords = listOf("home", "shelves", "rows", "sections", "order", "continue", "subscriptions", "because", "shorts", "interests"),
        codec = SettingCodecs.string, section = SettingSection.APPEARANCE, info = "Which shelves Home shows above its list, and in what order. A shelf with nothing to show is left out.",
    )
    val homeDensity = pick("look.home.density", HomeDensity.NORMAL, HomeDensity.entries, "Shelves between videos", mapOf(HomeDensity.FEW to "Few (every 8 videos)", HomeDensity.NORMAL to "Normal (every 5)", HomeDensity.MANY to "Many (every 3)"), listOf("home", "shelves", "rows", "often", "density", "carousel"), "How often a shelf comes between the videos of Home's list.")
    val homeChips = flag("look.home.chips", true, "Chips on Home", listOf("home", "filter", "chips", "unwatched", "music", "live", "short", "custom feed"), "The row above Home: a Filter button (Unwatched, Under 10 min) and, when signed in, YouTube's own chips for your feed (All, your custom feeds, topics, Live, ...).")
    val hideChipsOnScroll = flag("look.home.hideChipsOnScroll", true, "Hide the filter chips while scrolling", listOf("home", "chips", "filter", "hide", "scroll", "auto", "immersive"), "Scrolling down slides Home's filter chips away so the videos get the room; scrolling up brings them back.",
        SettingDependency(homeChips, "Only while Home shows its chips.") { it })
    val hideBarOnScroll = flag("look.nav.hideBarOnScroll", false, "Hide the bottom bar while scrolling", listOf("bottom", "bar", "navigation", "nav", "hide", "scroll", "auto", "immersive"), "Scrolling down slides the bottom navigation bar away; scrolling up brings it back. Phones and narrow windows.")
    val hideChannelTabsOnScroll = flag("look.nav.hideChannelTabsOnScroll", false, "Hide channel tabs while scrolling", listOf("channel", "tabs", "videos", "shorts", "playlists", "hide", "scroll", "auto", "immersive"), "On a channel page, scrolling down slides the tab row (Home, Videos, Shorts...) away; scrolling up brings it back.")
    val showHome = flag("look.nav.showHome", true, "Home in the navigation", listOf("home", "feed", "tab", "navigation", "nav", "bar", "rail", "hide", "show", "recommendations", "start"), "Shows Home as a tab in the bottom bar and the side bar. Off: Vela opens on Subscriptions and Home's feed is not loaded.")
    val showExplore = flag("look.nav.showExplore", true, "Explore in the navigation", listOf("explore", "tab", "navigation", "nav", "bar", "rail", "hide", "show", "topics", "discover"), "Shows Explore (topics and live streams) as a tab. With a Search button beside the floating bar it is the page that button opens instead. Off: it is still reachable from the buttons that say Browse Explore.")
    val showNavLabels = flag("look.nav.showLabels", false, "Names under the icons", listOf("labels", "names", "text", "navigation", "nav", "bar", "icons", "hide", "minimal"), "Shows each tab's name under its icon in the bottom bar and the folded side bar. Off: icons only (screen readers still announce the names). The unfolded desktop side bar always shows names.")
    val translucentNavBar = flag("look.nav.translucent", false, "Translucent bars", listOf("translucent", "transparent", "blur", "blurred", "frosted", "glass", "see-through", "bottom", "top", "bar", "navigation", "nav", "chips", "mini player"), "The page scrolls under the top bar, Home's chip row, the bottom bar and the mini player and shows through them, blurred, like YouTube's. Phones and narrow windows. On Android 11 and older they are only tinted (no blur).")
    val animateNavIcons = flag("look.nav.animateIcons", true, "Animate the tab icons", listOf("animation", "animate", "icons", "navigation", "nav", "bar", "motion"), "The icon of the tab you choose fills in softly. Off: the icons just change.")
    // Not "look.nav.barStyle": the key of a removed setting (see LegacySettingKeys).
    val bottomBar = pick("look.nav.bottomBar", BottomBarStyle.FLOATING, BottomBarStyle.entries, "Bottom bar", mapOf(BottomBarStyle.FULL to "Full width"), listOf("bottom", "bar", "navigation", "nav", "floating", "pill", "detached", "one hand", "thumb", "style"), "The bar on phones and in narrow windows. Floating is a pill over the page, with room for one more button beside it.")
    val detachedButton = pick("look.nav.detachedButton", DetachedButton.SEARCH, DetachedButton.entries, "Detached button", emptyMap(), listOf("detached", "button", "search", "downloads", "floating", "bar", "one hand", "thumb", "round"), "The round button beside the floating bar. With Search there, the top bar no longer needs its own.",
        SettingDependency(bottomBar, "Only with the floating bar.") { it == BottomBarStyle.FLOATING })
    val sideLibrary = flag("look.nav.sideLibrary", true, "Library in the side bar", listOf("side", "sidebar", "rail", "library", "history", "downloads", "watch later", "playlists", "navigation", "desktop", "tablet"), "Shows History, Downloads, Watch later and your playlists in the open side bar. Wide windows.")
    val railCollapsed = flag("look.nav.railCollapsed", false, "Collapse the side rail to icons", listOf("rail", "sidebar", "collapse", "icons"), "Wide windows and Linux: the left rail shows icons only.")

    val cardSize = pick("look.cardSize", CardSize.MEDIUM, CardSize.entries, "Card size", CardSize.entries.associateWith { it.label }, listOf("card", "size", "grid", "columns", "thumbnail", "bigger", "larger", "smaller", "videos", "zoom"), "How big videos are in grids and rows on wide screens (desktop, tablets, phones turned sideways). A phone held upright always shows one column.")
    val uiScale = pick("look.uiScale", UiScale.P100, UiScale.entries, "Interface size", UiScale.entries.associateWith { it.label }, listOf("interface", "ui", "scale", "zoom", "text", "size", "dpi", "bigger", "larger", "small", "desktop"), "Scales text, buttons and pictures together. Desktop only; on a phone use the system's font and display size.")

    // Not "look.textScale" and "look.density": those are keys of removed settings with other values, which old databases may still hold (see LegacySettingKeys).
    val textSize = pick("look.textSize", TextSize.NORMAL, TextSize.entries, "Text size", mapOf(TextSize.LARGER to "Very large"), listOf("text", "font", "size", "scale", "bigger", "larger", "smaller", "read", "letters", "accessibility"), "Added to the font size of your system. Captions have their own size.")
    val layoutDensity = pick("look.spacing", LayoutDensity.COMFORTABLE, LayoutDensity.entries, "Density", emptyMap(), listOf("density", "compact", "comfortable", "dense", "spacing", "rows", "margins", "tight", "room"), "Compact fits more on the screen: lower rows and narrower margins. Everything stays big enough to tap.")

    // Not "look.reduceMotion": the key of a removed setting (see LegacySettingKeys).
    val reduceMotion = flag("look.motion.reduced", false, "Reduce motion", listOf("motion", "animation", "animations", "reduce", "effects", "accessibility", "dizzy", "performance"), "Pages and lists change without sliding, and placeholders stay still. Also on when Android's own \"Remove animations\" is.")

    val all: List<Setting<*>> = listOf(textSize, layoutDensity, cardSize, uiScale, reduceMotion, theme, colorScheme, amoled, iconTheme, phosphorWeight, progressStyle, homeShelves, homeDensity, homeChips, hideChipsOnScroll, hideBarOnScroll, hideChannelTabsOnScroll, showHome, showExplore, showNavLabels, translucentNavBar, animateNavIcons, bottomBar, detachedButton, sideLibrary, railCollapsed)
}

/**
 * Which settings belong to the Customize page: the `look.` keys. Behaviour (account safety, tier order, downloads, SponsorBlock...) never starts
 * with it, so customizing cannot change it.
 */
object LookKeys {
    fun isLookKey(key: String) = key.startsWith("look.")
    val all: Set<String> get() = LookSettings.all.map { it.key }.toSet()
}

/**
 * Keys of settings that no longer exist (palette, fonts, icon packs, glass, the floating bar, the mini-player looks ...). Old backups and old
 * databases may still carry them; they are left alone, unused, and a restore does not warn about them.
 */
object LegacySettingKeys {
    private val exact = setOf("appearance.look", "appearance.performanceMode", "home.source", "look.nav.barOpacity", "updates.beta")
    private val prefixes = listOf(
        "look.palette", "look.colorMode", "look.customColor", "look.corners", "look.density", "look.textScale", "look.font", "look.titleWeight",
        "look.iconStyle", "look.iconWeight", "look.iconRounded", "look.glass", "look.reduceMotion", "look.nav.tabs", "look.nav.openOn", "look.nav.labels",
        "look.nav.barStyle", "look.nav.shrinkOnScroll", "look.nav.marker", "look.mini.",
    )
    fun isLegacy(key: String) = key in exact || prefixes.any { key.startsWith(it) }
}
