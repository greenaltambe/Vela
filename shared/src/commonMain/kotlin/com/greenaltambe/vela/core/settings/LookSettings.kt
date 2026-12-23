package com.greenaltambe.vela.core.settings

enum class ThemeMode { SYSTEM, LIGHT, DARK }
/** The colour schemes on offer (Customize > Color scheme). The palettes themselves live in `ui/theme/Palettes.kt`. */
/** [OPEN_WATER] is the default. [MATERIAL_YOU] is made by the phone from its wallpaper (Android 12 and later); anywhere else it looks like [OPEN_WATER]. [YOUTUBE] has the colours of youtube.com. */
enum class ColorPalette(/** Whether it blends two or three accent colours ([LookSettings.twoColorAccents]). */ val blends: Boolean = false) {
    OPEN_WATER, MATERIAL_YOU, YOUTUBE, VELA_RED(true), SAKURA, OCEAN(true), EMERALD(true), AURORA(true), TWILIGHT(true), NEON(true), SUNSET(true), GOLD(true),
    ROYAL(true), BERRY(true), MIDNIGHT, FJORD, CLAY,
    LAVENDER, ROSE_MILK, PEACH, MINT, POWDER_BLUE, BUTTER,
}
/** How the player's progress bar is drawn. The names are stored, and a name that goes needs a replacement in [LookSettings.progressStyle]. */
enum class ProgressStyle(/** Whether it moves by itself while a video plays. */ val moves: Boolean = false) {
    LINE, HAIRLINE, HAIRLINE_DOT, BOLD, BOLD_DOT, BLOCK, DOTS, SOUND_WAVE,
    EXPRESSIVE(true), RIBBON(true), LIGHTNING(true), COMET(true), NEON(true), EQUALIZER(true), LIQUID(true), HEARTBEAT(true),
}
/** The buttons of the navigation. Their names are stored (see [NavRules.codec]). */
enum class NavTab { HOME, SHORTS, SUBSCRIPTIONS, LIBRARY, SEARCH, DOWNLOADS, EXPLORE, NOTIFICATIONS }

/** The bottom bar of a phone or a narrow window: [FULL] lies along the edge of the screen, [FLOATING] is a pill over the page with, at most, one button beside it ([LookSettings.lastApart]). */
enum class BottomBarStyle { FULL, FLOATING }
/** How big the app's text is, on top of the system's own font size. Text never gets smaller than 12 sp, so [SMALL] mostly shrinks titles and body text. */
enum class TextSize(val factor: Float) { SMALL(0.9f), NORMAL(1f), LARGE(1.15f), LARGER(1.3f) }
/** How a list shows its videos: [SMALL] has the picture beside the title, [LARGE] a picture as wide as the list, or as a column of a grid, above it. */
enum class VideoListSize { SMALL, LARGE }
/** How much room rows, buttons and page margins take. [COMPACT] never makes a touch target smaller than 48 dp. */
enum class LayoutDensity { COMFORTABLE, COMPACT }

/** The sets of icon shapes the app can wear. */
enum class IconTheme { MATERIAL, MATERIAL_ROUNDED, FLUENT, PHOSPHOR }
/** The app's font. [YOUTUBE] is two: narrow, heavy titles over Roboto, as YouTube shows them. [SYSTEM] is the font of the phone or the desktop. The files are in `ui/theme/VelaFonts.kt`. */
enum class AppFont { FIGTREE, YOUTUBE, ROBOTO, INTER, NUNITO, ATKINSON, LITERATA, SYSTEM }
/** How heavy Phosphor's lines are. */
enum class PhosphorWeight { THIN, LIGHT, REGULAR, BOLD }

/**
 * The appearance settings (task 23). Every key starts with `look.`: that prefix is what makes a setting part of a Look
 * ([LookKeys]); behaviour (account safety, tier order, downloads, SponsorBlock...) never starts with it, so a Look cannot change it.
 */
object LookSettings {
    private fun <E : Enum<E>> pick(key: String, default: E, entries: List<E>, label: String, labels: Map<E, String>, keywords: List<String>, info: String = "", dependsOn: SettingDependency<*>? = null, gone: Map<String, E> = emptyMap()) = Setting(
        key = key, default = default, scope = SettingScope.GLOBAL, label = label, keywords = keywords, codec = SettingCodecs.enum(entries, gone),
        section = SettingSection.APPEARANCE, choices = entries.map { SettingChoice(it.name, labels[it] ?: it.name.lowercase().replaceFirstChar(Char::uppercase)) }, info = info, dependsOn = dependsOn,
    )

    private fun flag(key: String, default: Boolean, label: String, keywords: List<String>, info: String = "", dependsOn: SettingDependency<*>? = null, onlyOn: SettingPlatform? = null) = Setting(
        key = key, default = default, scope = SettingScope.GLOBAL, label = label, keywords = keywords, codec = SettingCodecs.boolean, section = SettingSection.APPEARANCE, info = info, dependsOn = dependsOn, onlyOn = onlyOn,
    )

    private fun navLayout(key: String, rules: NavRules, platform: SettingPlatform, label: String) = Setting(
        key = key, default = rules.default, scope = SettingScope.GLOBAL, label = label, section = SettingSection.APPEARANCE, codec = rules.codec, onlyOn = platform,
        keywords = listOf("home", "shorts", "explore", "search", "library", "subscriptions", "notifications", "downloads", "tab", "tabs", "button", "buttons", "navigation", "nav", "bar", "rail", "side", "top", "bottom", "order", "move", "hide", "show", "start", "opens", "first", "recommendations"),
        info = "Which buttons the bars have, where each one is and in what order. The first page is the one Vela opens on.",
    )

    val theme = pick("look.theme", ThemeMode.SYSTEM, ThemeMode.entries, "Theme", mapOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"), listOf("dark", "light", "mode", "appearance"))

    val colorScheme = pick(
        "look.colorScheme", ColorPalette.OPEN_WATER, ColorPalette.entries, "Color scheme",
        mapOf(ColorPalette.OPEN_WATER to "Open water", ColorPalette.MATERIAL_YOU to "Material You", ColorPalette.YOUTUBE to "YouTube", ColorPalette.VELA_RED to "Vela red", ColorPalette.SAKURA to "Sakura pink", ColorPalette.ROSE_MILK to "Rose milk", ColorPalette.POWDER_BLUE to "Powder blue"),
        listOf("color", "colour", "scheme", "palette", "accent", "pink", "red", "blue", "green", "purple", "orange", "yellow", "gold", "cute", "theme", "material you", "dynamic", "wallpaper", "open water", "youtube", "original", "official", "emerald", "aurora", "neon", "royal", "navy", "berry", "midnight", "lavender", "lilac", "pastel", "fjord", "clay", "brown", "rose", "peach", "mint", "powder", "butter"),
        "The accent and the tint of the surfaces, in both the light and the dark theme.",
        // Classic was all but Open water, and Emerald is the green one now.
        gone = mapOf("CLASSIC" to ColorPalette.OPEN_WATER, "FOREST" to ColorPalette.EMERALD),
    )

    val twoColorAccents = flag("look.twoColorAccents", true, "Two-color accents", listOf("gradient", "gradients", "blend", "accent", "color", "colour", "plain", "solid", "flat", "glow", "scheme"), "The chosen tab, main buttons, the logo and the progress bar blend two or three colours, and the top of the page glows softly. Off: one plain accent.",
        SettingDependency(colorScheme, "Only with a color scheme that blends colors.") { it.blends })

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

    // Not "look.font": the key of a removed setting (see LegacySettingKeys).
    val font = pick(
        "look.typeface", AppFont.FIGTREE, AppFont.entries, "Font",
        mapOf(AppFont.YOUTUBE to "YouTube style", AppFont.ATKINSON to "Atkinson Hyperlegible", AppFont.SYSTEM to "System font"),
        listOf("font", "fonts", "typeface", "letters", "text", "youtube", "figtree", "roboto", "inter", "nunito", "atkinson", "hyperlegible", "literata", "serif", "rounded", "narrow", "readable", "system"),
        "The letters of the whole app. Scripts a font does not have, such as Hindi or Japanese, use the system's font.",
    )

    val progressStyle = pick(
        "look.progressStyle", ProgressStyle.LINE, ProgressStyle.entries, "Progress bar",
        mapOf(ProgressStyle.LINE to "Straight", ProgressStyle.EXPRESSIVE to "Wavy (Material)", ProgressStyle.HAIRLINE to "Hairline", ProgressStyle.HAIRLINE_DOT to "Hairline + dot", ProgressStyle.BOLD to "Bold", ProgressStyle.BOLD_DOT to "Bold + dot", ProgressStyle.RIBBON to "Ribbon", ProgressStyle.LIGHTNING to "Lightning",
            ProgressStyle.BLOCK to "Block", ProgressStyle.DOTS to "Dots", ProgressStyle.SOUND_WAVE to "Sound wave", ProgressStyle.COMET to "Comet", ProgressStyle.NEON to "Neon", ProgressStyle.EQUALIZER to "Equalizer", ProgressStyle.LIQUID to "Liquid", ProgressStyle.HEARTBEAT to "Heartbeat"),
        listOf("progress", "seek", "bar", "straight", "line", "scrubber", "timeline", "spikes", "waves", "hairline", "thumb", "lightning", "electric", "sparks", "block", "dots", "sound", "comet", "neon", "glow", "equalizer", "liquid", "heartbeat", "pulse"),
        "The player's seek bar. Every style is filled with the app's accent colour.",
        // The classic wave went when the new styles came; Material's is the one like it.
        gone = mapOf("WAVE" to ProgressStyle.EXPRESSIVE),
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
    // Two settings, not one: phones share a layout and computers share another, also when they sync. Each app reads its own.
    val phoneLayout = navLayout("look.nav.phoneLayout", NavRules.PHONE, SettingPlatform.ANDROID, "Buttons in the bars")
    val desktopLayout = navLayout("look.nav.desktopLayout", NavRules.DESKTOP, SettingPlatform.DESKTOP, "Buttons in the side bar and the top bar")
    val exploreInSearch = flag("look.nav.exploreInSearch", true, "Explore in Search", listOf("explore", "search", "topics", "discover", "live", "navigation", "nav", "bar"), "Search opens on topics and live streams, with the search field above them. Off: Search opens ready to type.",
        SettingDependency(phoneLayout, "Only while the Search button is on.") { NavTab.SEARCH in it.shown }, SettingPlatform.ANDROID)
    val showNavLabels = flag("look.nav.showLabels", false, "Names under the icons", listOf("labels", "names", "text", "navigation", "nav", "bar", "icons", "hide", "minimal"), "Shows each tab's name under its icon in the bottom bar and the folded side bar. Off: icons only (screen readers still announce the names). The unfolded desktop side bar always shows names.")
    val translucentNavBar = flag("look.nav.translucent", false, "Translucent bars", listOf("translucent", "transparent", "blur", "blurred", "frosted", "glass", "see-through", "bottom", "top", "bar", "navigation", "nav", "chips", "mini player"), "The page scrolls under the top bar, Home's chip row, the bottom bar and the mini player and shows through them, blurred, like YouTube's. Phones and narrow windows. On Android 11 and older they are only tinted (no blur).")
    val animateNavIcons = flag("look.nav.animateIcons", true, "Animate the tab icons", listOf("animation", "animate", "icons", "navigation", "nav", "bar", "motion"), "The icon of the tab you choose fills in softly. Off: the icons just change.")
    // Not "look.nav.barStyle": the key of a removed setting (see LegacySettingKeys).
    val bottomBar = pick("look.nav.bottomBar", BottomBarStyle.FLOATING, BottomBarStyle.entries, "Bottom bar", mapOf(BottomBarStyle.FULL to "Full width"), listOf("bottom", "bar", "navigation", "nav", "floating", "pill", "detached", "one hand", "thumb", "style"), "The bar on phones and in narrow windows. Floating is a pill over the page, with room for one more button beside it.")
    val lastApart = flag("look.nav.lastApart", true, "Set the last button apart", listOf("detached", "button", "search", "floating", "bar", "one hand", "thumb", "round", "apart", "last"), "The last button of the floating bar stands beside it as a round one.",
        SettingDependency(bottomBar, "Only with the floating bar.") { it == BottomBarStyle.FLOATING })
    val sideLibrary = flag("look.nav.sideLibrary", true, "Library in the side bar", listOf("side", "sidebar", "rail", "library", "history", "downloads", "watch later", "playlists", "navigation", "desktop", "tablet"), "Shows History, Downloads, Watch later and your playlists in the open side bar. Wide windows.")
    val railCollapsed = flag("look.nav.railCollapsed", false, "Collapse the side rail to icons", listOf("rail", "sidebar", "collapse", "icons"), "Wide windows and Linux: the left rail shows icons only.")

    val cardSize = pick("look.cardSize", CardSize.MEDIUM, CardSize.entries, "Card size", CardSize.entries.associateWith { it.label }, listOf("card", "size", "grid", "columns", "thumbnail", "bigger", "larger", "smaller", "videos", "zoom"), "How big videos are in grids and rows on wide screens (desktop, tablets, phones turned sideways). A phone held upright always shows one column.")
    val uiScale = pick("look.uiScale", UiScale.P100, UiScale.entries, "Interface size", UiScale.entries.associateWith { it.label }, listOf("interface", "ui", "scale", "zoom", "text", "size", "dpi", "bigger", "larger", "small", "desktop"), "Scales text, buttons and pictures together. Desktop only; on a phone use the system's font and display size.")

    // Not "look.textScale" and "look.density": those are keys of removed settings with other values, which old databases may still hold (see LegacySettingKeys).
    val textSize = pick("look.textSize", TextSize.NORMAL, TextSize.entries, "Text size", mapOf(TextSize.LARGER to "Very large"), listOf("text", "font", "size", "scale", "bigger", "larger", "smaller", "read", "letters", "accessibility"), "Added to the font size of your system. Captions have their own size.")
    val layoutDensity = pick("look.spacing", LayoutDensity.COMFORTABLE, LayoutDensity.entries, "Density", emptyMap(), listOf("density", "compact", "comfortable", "dense", "spacing", "rows", "margins", "tight", "room"), "Compact fits more on the screen: lower rows and narrower margins. Everything stays big enough to tap.")
    val videoLists = pick("look.videoLists", VideoListSize.SMALL, VideoListSize.entries, "Video lists", emptyMap(), listOf("video", "list", "lists", "large", "big", "small", "thumbnail", "thumbnails", "picture", "pictures", "cards", "rows", "size"), "Large puts a full-width picture above each title, everywhere videos are listed. In a wide window History, Downloads and playlists become grids. The queue stays small, so it is easy to reorder.")

    // Not "look.reduceMotion": the key of a removed setting (see LegacySettingKeys).
    val reduceMotion = flag("look.motion.reduced", false, "Reduce motion", listOf("motion", "animation", "animations", "reduce", "effects", "accessibility", "dizzy", "performance"), "Pages and lists change without sliding, and placeholders stay still. Also on when Android's own \"Remove animations\" is.")

    val all: List<Setting<*>> = listOf(textSize, layoutDensity, videoLists, cardSize, uiScale, reduceMotion, theme, colorScheme, twoColorAccents, amoled, iconTheme, phosphorWeight, font, progressStyle, homeShelves, homeDensity, homeChips, hideChipsOnScroll, hideBarOnScroll, hideChannelTabsOnScroll, phoneLayout, desktopLayout, exploreInSearch, showNavLabels, translucentNavBar, animateNavIcons, bottomBar, lastApart, sideLibrary, railCollapsed)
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
    private val exact = setOf("appearance.look", "appearance.performanceMode", "home.source", "look.nav.barOpacity", "look.nav.showHome", "look.nav.showExplore", "look.nav.detachedButton", "updates.beta")
    private val prefixes = listOf(
        "look.palette", "look.colorMode", "look.customColor", "look.corners", "look.density", "look.textScale", "look.font", "look.titleWeight",
        "look.iconStyle", "look.iconWeight", "look.iconRounded", "look.glass", "look.reduceMotion", "look.nav.tabs", "look.nav.openOn", "look.nav.labels",
        "look.nav.barStyle", "look.nav.shrinkOnScroll", "look.nav.marker", "look.mini.",
    )
    fun isLegacy(key: String) = key in exact || prefixes.any { key.startsWith(it) }
}
