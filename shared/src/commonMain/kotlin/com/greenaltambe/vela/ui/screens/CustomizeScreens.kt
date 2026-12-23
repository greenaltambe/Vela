@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.ui.theme.IconSets
import com.greenaltambe.vela.ui.theme.FontSample
import com.greenaltambe.vela.ui.theme.AppIconSet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.ui.theme.asAmoled
import com.greenaltambe.vela.ui.theme.Palettes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.components.drawProgress
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.drawscope.inset
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.components.rememberProgressPhase
import com.greenaltambe.vela.ui.components.metrics
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.look.UndoToasts
import com.greenaltambe.vela.ui.components.icon
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.settings.SettingItem
import com.greenaltambe.vela.ui.settings.SettingsScaffold
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.Spacing

/** Which Customize page shows which setting. The hub shows the theme; the font, icons, navigation, Home and the progress bar have their own pages. */
object CustomizePages {
    val titles = mapOf("font" to "Font", "icons" to "Icons", "navigation" to "Navigation", "home" to "Home", "progress" to "Progress bar")

    /** Pages a row of another page opens, so the hub does not list them. */
    private val inner = mapOf("shorts" to "Shorts")

    fun title(page: String): String = titles[page] ?: inner[page] ?: "Customize"

    fun pageFor(s: Setting<*>): String = when {
        s.key == "look.progressStyle" -> "progress"
        s.key == "look.typeface" -> "font"
        s.key == "look.iconTheme" || s.key == "look.phosphorWeight" -> "icons"
        s.key.startsWith("look.home.") -> "home"
        (s.key.startsWith("look.nav.") && s.key != "look.nav.hideChannelTabsOnScroll") || s.key == "device.miniPlayerStyle" -> "navigation"
        else -> "hub"
    }

    fun settingsOn(page: String, registry: List<Setting<*>> = Settings.all): List<Setting<*>> = SettingsPages.settingsOf(SettingsPages.byId("customize")!!, registry).filter { pageFor(it) == page }

    /** Every look setting has a visible row on the hub or on one of the pages: used by a test. */
    fun covered(): Set<String> = titles.keys.flatMap { settingsOn(it) }.map { it.key }.toSet() + setOf("look.theme", "look.colorScheme", "look.twoColorAccents", "look.amoled", "look.nav.hideChannelTabsOnScroll", "look.cardSize", "look.uiScale", "look.textSize", "look.spacing", "look.videoLists", "look.motion.reduced")
}

/** The top bar's menu of a Customize screen: [label] resets [settings], with one Undo. On the hub that is every page under it too, and the label says so. */
@Composable
private fun CustomizeMenu(resolver: SettingsResolver, settings: List<Setting<*>>, toasts: UndoToasts, resetTag: String, label: String = "Reset this page") {
    var menu by remember { mutableStateOf(false) }
    Box {
        VelaIconButton(AppIcons.more, "More options", { menu = true }, Modifier.testTag("customize.menu"))
        VelaMenu(menu, { menu = false }, listOf(VelaAction(label, AppIcons.refresh, tag = resetTag) { resetPage(resolver, settings, toasts) }))
    }
}

/** The Customize hub: the theme, and one row per page (each with a live summary). */
@Composable
fun CustomizeScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val revision by services.settings.revision.collectAsState()
    val toasts = LocalUndoToasts.current
    val s = services.settings
    val computer = LocalVelaPlatform.current.pointer
    SettingsScaffold(
        "Customize Vela", modifier, onBack = { navigator.back() }, listTag = "customize.list",
        actions = { CustomizeMenu(s, SettingsPages.settingsOf(SettingsPages.byId("customize")!!, services.shownSettings), toasts, "customize.reset", "Reset all of Customize") },
    ) {
        settingsSection("look", "Look", listOf(LookSettings.theme, LookSettings.amoled, LookSettings.twoColorAccents), { it.key }) { st -> SettingItem(s, st, revision) }
        item(key = "colorScheme") { ColorSchemePicker(s, revision, toasts) }
        settingsSection("size", "Size", listOf(LookSettings.textSize, LookSettings.layoutDensity, LookSettings.videoLists, LookSettings.cardSize, LookSettings.uiScale), { it.key }) { st -> SettingItem(s, st, revision) }
        val pages = CustomizePages.titles.keys.toList()
        settingsSection("pages", "Make it yours", pages, { it }) { id ->
            VelaListItem(
                CustomizePages.titles.getValue(id), Modifier.testTag("customize.row.$id"), remember(revision, computer) { customizeSummary(id, s, computer) },
                onClick = { navigator.push(Route.CustomizePage(id)) }, trailing = { Icon(AppIcons.chevronRight, null) },
            )
        }
        settingsSection("layout", "Layout", listOf(LookSettings.hideChannelTabsOnScroll, LookSettings.reduceMotion), { it.key }) { st -> SettingItem(s, st, revision) }
    }
}

private fun customizeSummary(id: String, s: SettingsResolver, computer: Boolean): String = when (id) {
    "progress" -> LookSettings.progressStyle.choices.first { it.raw == s.rawValue(LookSettings.progressStyle) }.label
    "font" -> LookSettings.font.choices.first { it.raw == s.rawValue(LookSettings.font) }.label
    "icons" -> LookSettings.iconTheme.choices.first { it.raw == s.rawValue(LookSettings.iconTheme) }.label +
        if (s.resolve(LookSettings.iconTheme) == IconTheme.PHOSPHOR) " \u00B7 " + LookSettings.phosphorWeight.choices.first { it.raw == s.rawValue(LookSettings.phosphorWeight) }.label else ""
    "navigation" -> NavConfig.of(s, computer, compact = !computer).let { n -> "${if (n.floatingBar && !computer) "floating bar · " else ""}${n.numbered.size} buttons · names ${if (n.showLabels) "shown" else "hidden"}${if (n.translucentBar) " · translucent" else ""}" }
    else -> "${HomeShelves.parse(s.resolve(LookSettings.homeShelves)).size} shelves · ${LookSettings.homeDensity.choices.first { it.raw == s.rawValue(LookSettings.homeDensity) }.label.substringBefore(" (")}"
}

@Composable
fun CustomizePageScreen(services: AppServices, navigator: Navigator, page: String, modifier: Modifier = Modifier) {
    val revision by services.settings.revision.collectAsState()
    val toasts = LocalUndoToasts.current
    val s = services.settings
    val computer = LocalVelaPlatform.current.pointer
    val compact = LocalWindowSize.current == WindowSizeClass.COMPACT
    // Read here and not in the list below, which only runs again for what it is given.
    val shorts = remember(revision, computer) { s.shortsShown(NavRules.of(computer)) }
    SettingsScaffold(
        CustomizePages.title(page), modifier, onBack = { navigator.back() }, listTag = "customize.page.$page",
        actions = { CustomizePages.settingsOn(page, services.shownSettings).let { if (it.isNotEmpty()) CustomizeMenu(s, it, toasts, "customize.resetPage") } },
    ) {
        when (page) {
            "font" -> fontItems(s, toasts)
            "icons" -> {
                iconThemeItems(s, revision, toasts)
                if (s.resolve(LookSettings.iconTheme) == IconTheme.PHOSPHOR) settingsSection("weight", "", listOf(LookSettings.phosphorWeight), { it.key }) { st -> SettingItem(s, st, revision) }
            }
            "progress" -> progressItems(s, toasts)
            "home" -> homeItems(services, revision, toasts, NavRules.of(computer))
            "navigation" -> navigationItems(services, navigator, revision, toasts, computer, compact)
            "shorts" -> shortsItems(s, shorts, navigator, toasts, computer, compact)
        }
    }
}

/** What this window calls the bar that holds the pages. */
private fun barName(computer: Boolean, compact: Boolean) = if (compact && !computer) "bottom bar" else "side bar"

/**
 * Navigation: a picture of it, then the buttons as they stand in the two bars and the ones that are off, each with arrows for its order and a menu for its
 * place, then the look of the bars. Everything changes the real bars at once, with an Undo.
 */
private fun LazyListScope.navigationItems(services: AppServices, navigator: Navigator, revision: Int, toasts: UndoToasts, computer: Boolean, compact: Boolean) {
    val s = services.settings
    val rules = NavRules.of(computer)
    val nav = NavConfig.of(s, computer, compact)
    val layout = s.resolve(rules.setting)
    val hidden = s.hiddenButtons()
    val shown = layout.without(hidden)
    val bar = barName(computer, compact)
    val beforeLast = !computer && s.lastButtonApart()
    // The round button is only there in a bottom bar.
    val apart = nav.detached.takeIf { !computer && compact }

    fun save(new: NavLayout, message: String) { if (new != layout) s.changeWithUndo(listOf(rules.setting), toasts, message) { s.set(rules.setting, new) } }
    fun put(tab: NavTab, to: NavPlace) {
        val change = rules.place(layout, tab, to, hidden, beforeLast, bar)
        val new = change.layout ?: return toasts.show(change.refusal.orEmpty())
        save(new, "${tab.title} → ${when (to) { NavPlace.BOTTOM -> bar; NavPlace.TOP -> "top bar"; NavPlace.OFF -> "off" }}")
    }
    fun note(tab: NavTab, place: NavPlace): String? = when {
        tab == nav.opening && place == NavPlace.BOTTOM -> "Opens first"
        tab == apart -> "Set apart"
        place != NavPlace.OFF -> null
        tab in hidden -> "Off throughout the app"
        tab == NavTab.HOME -> "Its feed is not loaded"
        tab == NavTab.SHORTS -> "Only the button is off"
        tab == NavTab.EXPLORE -> "Still behind the Browse Explore buttons"
        tab == NavTab.DOWNLOADS -> "Still in the Library"
        else -> null
    }
    fun group(place: NavPlace, title: String, tabs: List<NavTab>) = settingsSection(place.name, title, tabs, { it.name }) { tab ->
        val entry = com.greenaltambe.vela.ui.components.navEntries(listOf(tab)).single()
        var menu by remember { mutableStateOf(false) }
        // Shorts can be off in two ways, which are explained on a page of their own.
        val shorts = tab == NavTab.SHORTS
        VelaListItem(
            entry.fullLabel, Modifier.testTag("customize.nav.row.${tab.name}"), note(tab, place), entry.icon(false),
            onClick = { if (shorts) navigator.push(Route.CustomizePage("shorts")) else menu = true },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (place != NavPlace.OFF) for (later in listOf(false, true)) VelaIconButton(
                        if (later) AppIcons.arrowDown else AppIcons.arrowUp, "Move ${entry.fullLabel} ${if (later) "down" else "up"}", { save(rules.move(layout, tab, later, hidden), "${entry.fullLabel} moved") },
                        Modifier.testTag("customize.nav.${if (later) "down" else "up"}.${tab.name}"), if (later) tab != tabs.last() else tab != tabs.first(),
                    )
                    if (tab in hidden) Icon(AppIcons.chevronRight, null)
                    else Box {
                        VelaIconButton(AppIcons.more, "Where ${entry.fullLabel} is", { menu = true }, Modifier.testTag("customize.nav.menu.${tab.name}"))
                        VelaMenu(menu, { menu = false }, listOf(
                            VelaAction(bar.replaceFirstChar(Char::uppercase), selected = place == NavPlace.BOTTOM, tag = "customize.nav.place.BOTTOM") { put(tab, NavPlace.BOTTOM) },
                            VelaAction("Top bar", selected = place == NavPlace.TOP, tag = "customize.nav.place.TOP") { put(tab, NavPlace.TOP) },
                            VelaAction(if (shorts) "Off…" else "Off", selected = place == NavPlace.OFF, tag = "customize.nav.place.OFF") { if (shorts) navigator.push(Route.CustomizePage("shorts")) else put(tab, NavPlace.OFF) },
                        ))
                    }
                }
            },
        )
    }
    fun settings(id: String, title: String, vararg list: Setting<*>) = settingsSection(id, title, list.toList(), { it.key }) { st -> SettingItem(s, st, revision) }

    item(key = "preview") { NavigationPreview(nav, services) }
    group(NavPlace.BOTTOM, bar.replaceFirstChar(Char::uppercase) + if (computer) "" else " (${shown.bottom.size} of ${rules.bottomMax})", shown.bottom)
    group(NavPlace.TOP, "Top bar (${shown.top.size} of ${NavRules.TOP_MAX})", shown.top)
    if (shown.top.isEmpty()) item(key = "top-empty") { Text("Only your account picture is there.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) }
    group(NavPlace.OFF, "Off", rules.buttons - shown.shown.toSet())
    item(key = "order-hint") {
        Text(
            if (computer) "Vela opens on the first page in the side bar. Ctrl+1 to 9 open the buttons from the top down, then those in the top bar. The search field is always in the top bar."
            else "Vela opens on the first page in the $bar. Search and Notifications are passed over.",
            Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("customize.nav.hint"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (computer) {
        settings("side", "Side bar style", LookSettings.railCollapsed, LookSettings.showNavLabels, LookSettings.sideLibrary)
        settings("bar", "Bottom bar of a narrow window", LookSettings.bottomBar, LookSettings.lastApart, LookSettings.hideBarOnScroll)
    } else {
        settings("bar", "Bottom bar style", LookSettings.bottomBar, LookSettings.lastApart, LookSettings.showNavLabels, LookSettings.hideBarOnScroll)
        settings("search", "Search", LookSettings.exploreInSearch)
        settings("side", "Side bar of a wide screen", LookSettings.railCollapsed, LookSettings.sideLibrary)
    }
    settings("mini", "Minimised video", com.greenaltambe.vela.core.settings.Settings.miniPlayerStyle)
    settings("look", "Look", LookSettings.translucentNavBar, LookSettings.animateNavIcons)
}

/** Shorts: shown, without their button, or off throughout the app. The last is the same setting as on the Shorts settings page. */
private fun LazyListScope.shortsItems(s: SettingsResolver, current: ShortsShown, navigator: Navigator, toasts: UndoToasts, computer: Boolean, compact: Boolean) {
    val rules = NavRules.of(computer)
    fun title(choice: ShortsShown) = when (choice) { ShortsShown.ON -> "On"; ShortsShown.NO_BUTTON -> "Remove only the button"; ShortsShown.OFF -> "Off throughout the app" }
    fun choose(choice: ShortsShown) {
        if (choice == current) return
        var refusal: String? = null
        val word = when (choice) { ShortsShown.ON -> "Shorts on"; ShortsShown.NO_BUTTON -> "Shorts button removed"; ShortsShown.OFF -> "Shorts off throughout the app" }
        s.changeWithUndo(listOf(rules.setting, com.greenaltambe.vela.core.settings.Settings.shortsMode), toasts, word) { refusal = s.setShortsShown(rules, choice, barName(computer, compact)) }
        refusal?.let { toasts.show(it) }
    }
    settingsSection("shorts", "Show Shorts", ShortsShown.entries, { it.name }) { choice ->
        VelaListItem(
            title(choice), Modifier.testTag("customize.shorts.${choice.name}"), when (choice) {
                ShortsShown.ON -> "With a button in the navigation."
                ShortsShown.NO_BUTTON -> "Shorts stay in feeds, on channels and in search."
                ShortsShown.OFF -> "No button, and no Shorts in feeds, on channels or in search."
            }, selected = choice == current, role = Role.RadioButton, onClick = { choose(choice) }, leading = { RadioButton(selected = choice == current, onClick = null) },
        )
    }
    settingsSection("more", "", listOf("settings"), { it }) {
        VelaListItem("Shorts settings", Modifier.testTag("customize.shorts.settings"), "The daily limit", AppIcons.shorts, { navigator.push(Route.SettingsPage("shorts")) }, trailing = { Icon(AppIcons.chevronRight, null) })
    }
}

/** The fonts as a radio list. Each row is written in its own font: the name and what it is as text, and a video's title. */
private fun LazyListScope.fontItems(s: SettingsResolver, toasts: UndoToasts) {
    fun label(raw: String) = LookSettings.font.choices.first { it.raw == raw }.label
    settingsSection("font", "Font", AppFont.entries, { it.name }) { font ->
        val current = s.resolve(LookSettings.font)
        FontSample(font) {
            VelaListItem(
                label(font.name), Modifier.testTag("font.${font.name}"), when (font) {
                    AppFont.FIGTREE -> "Vela's own: clean and friendly"
                    AppFont.YOUTUBE -> "Narrow, heavy titles over Roboto, like YouTube's new look"
                    AppFont.ROBOTO -> "Plain and familiar, YouTube's look before"
                    AppFont.INTER -> "Crisp and even, made for screens"
                    AppFont.NUNITO -> "Soft, with rounded ends"
                    AppFont.ATKINSON -> "Made to be easy to read, with letters you cannot mix up"
                    AppFont.LITERATA -> "A serif, like a book"
                    AppFont.SYSTEM -> "The one your device uses"
                }, selected = font == current, role = Role.RadioButton, onClick = { s.setWithUndo(LookSettings.font, font.name, toasts, ::label) },
                leading = { RadioButton(selected = font == current, onClick = null) },
                below = { Text("How a 90-year-old bridge was moved in one night", Modifier.padding(top = Spacing.xs).clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/** The icon themes as a radio list, each shown by a row of its own icons. */
private fun LazyListScope.iconThemeItems(s: SettingsResolver, revision: Int, toasts: UndoToasts) {
    val themes = IconTheme.entries
    fun label(raw: String) = LookSettings.iconTheme.choices.first { it.raw == raw }.label
    settingsSection("icons", "Icons", themes, { it.name }) { theme ->
        val current = remember(revision) { s.resolve(LookSettings.iconTheme) }
        VelaListItem(
            label(theme.name), Modifier.testTag("icons.${theme.name}"), selected = theme == current, role = Role.RadioButton, onClick = { s.setWithUndo(LookSettings.iconTheme, theme.name, toasts, ::label) },
            leading = { RadioButton(selected = theme == current, onClick = null) },
            below = { IconThemePreview(IconSets.of(theme, remember(revision) { s.resolve(LookSettings.phosphorWeight) })) },
        )
    }
}

/** Some of a theme's icons: a selected tab, others not selected, and one switched on. They wrap in a narrow pane. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun IconThemePreview(set: AppIconSet) {
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        for ((slot, on) in listOf(IconSlot.HOME to true, IconSlot.SUBSCRIPTIONS to false, IconSlot.LIBRARY to false, IconSlot.SEARCH to false, IconSlot.NOTIFICATIONS to false, IconSlot.LIKE to true, IconSlot.SAVE to false, IconSlot.SETTINGS to false)) {
            Icon(set[slot, on], null)
        }
    }
}

/** The chosen seek bar as it looks over a video, then every style as a radio list with a small picture of it. The chosen one moves there too, as the list is longer than the screen. */
private fun LazyListScope.progressItems(s: SettingsResolver, toasts: UndoToasts) {
    item(key = "progress-preview") { ProgressOverVideo(s.resolve(LookSettings.progressStyle)) }
    fun label(raw: String) = LookSettings.progressStyle.choices.first { it.raw == raw }.label
    val (moving, simple) = ProgressStyle.entries.partition { it.moves }
    for ((title, styles) in listOf("Simple" to simple, "Animated" to moving)) settingsSection("progress-$title", title, styles, { it.name }) { st ->
        val current = s.resolve(LookSettings.progressStyle)
        VelaListItem(
            label(st.name), Modifier.testTag("progress.${st.name}"), selected = st == current, role = Role.RadioButton, onClick = { s.setWithUndo(LookSettings.progressStyle, st.name, toasts, ::label) },
            leading = { RadioButton(selected = st == current, onClick = null) },
            trailing = {
                // Lightning, Comet and Neon burn towards white, which a light page swallows: there it keeps to the accent.
                val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
                ProgressPicture(st, MaterialTheme.colorScheme.outline, if (light) Accent.seek else ExtraColors.lightningCore, animate = st == current, Modifier.width(112.dp).height(36.dp))
            },
        )
    }
}

/** A strip of dark picture with the bar in [style] on it, moving as it does while a video plays. */
@Composable
private fun ProgressOverVideo(style: ProgressStyle) {
    Box(
        Modifier.fillMaxWidth().padding(top = Spacing.sm).clip(VelaTheme.styles.card.shape).background(ExtraColors.mediaBackground).height(96.dp).padding(horizontal = Spacing.lg)
            .clearAndSetSemantics { testTag = "progress.preview"; contentDescription = "Preview of the progress bar" },
        contentAlignment = Alignment.Center,
    ) { ProgressPicture(style, ExtraColors.onMedia.copy(alpha = 0.35f), ExtraColors.lightningCore, animate = true, Modifier.fillMaxWidth().height(48.dp)) }
}

/** The bar 40 % played, drawn by the scrubber's own code. The line runs from edge to edge, so all styles begin and end at the same place. */
@Composable
private fun ProgressPicture(style: ProgressStyle, track: Color, lightningCore: Color, animate: Boolean, modifier: Modifier) {
    val wake = Accent.seekColors
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val phase = rememberProgressPhase(style, animate)
    Canvas(modifier) {
        inset(horizontal = -style.metrics().endInset.toPx()) { drawProgress(style, 0.4f, wake, surface, track, track, track, wavePhase = phase.value, lightningCore = lightningCore) }
    }
}

/** Home: the shelves (switch each and move it up or down), then density and chips, then the way back for hidden videos and channels. */
private fun LazyListScope.homeItems(services: AppServices, revision: Int, toasts: UndoToasts, rules: NavRules) {
    val s = services.settings
    if (NavTab.HOME !in s.resolve(rules.setting).shown) item(key = "home-hidden") {
        Text("Home is hidden (Customize > Navigation), so nothing here shows until its button is back.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("customize.home.hidden"))
    }
    val on = HomeShelves.parse(s.resolve(LookSettings.homeShelves))
    val ordered = HomeShelves.ordered(on)
    fun save(shelves: List<HomeShelf>) = s.setWithUndo(LookSettings.homeShelves, HomeShelves.encode(shelves), toasts) { r -> "${HomeShelves.parse(r).size} shelves" }
    settingsSection("shelves", "Shelves on Home", ordered, { it.name }) { shelf ->
        val enabled = shelf in on
        val i = on.indexOf(shelf)
        VelaListItem(
            shelf.label, Modifier.testTag("home.shelfRow.${shelf.name}"), shelf.hint,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Always laid out (invisible while the shelf is off), so switching a shelf never moves the others.
                    val faint = Modifier.alpha(if (enabled) 1f else 0f)
                    VelaIconButton(AppIcons.arrowUp, "Move ${shelf.label} up", { save(on.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }, faint.testTag("home.shelfUp.${shelf.name}"), enabled && i > 0)
                    VelaIconButton(AppIcons.arrowDown, "Move ${shelf.label} down", { save(on.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) }, faint.testTag("home.shelfDown.${shelf.name}"), enabled && i < on.lastIndex)
                    com.greenaltambe.vela.ui.designsystem.VelaRowSwitch(enabled, { checked -> save(if (checked) on + shelf else on - shelf) }, Modifier.testTag("home.shelfToggle.${shelf.name}"))
                }
            },
        )
    }
    val feed = CustomizePages.settingsOn("home").filter { it.key != "look.home.shelves" }
    settingsSection("feed", "Feed", feed, { it.key }) { st -> SettingItem(s, st, revision) }
    settingsSection("hidden", "Hidden", listOf("hidden"), { it }) { _ ->
        VelaListItem(
            "Bring back hidden videos and channels", Modifier.testTag("customize.home.clearDismissed"), "Videos and channels you sent away with Not interested or Hide this channel come back.", AppIcons.refresh,
            { services.homePrefs.clearDismissed(); toasts.show("Home shows everything again") },
        )
    }
}

/** The colour schemes as a row of swatch cards (accent, secondary and tertiary dots on the scheme's own page colour); the chosen one gets a ring. */
@Composable
private fun ColorSchemePicker(s: SettingsResolver, revision: Int, toasts: UndoToasts) {
    val current = remember(revision) { s.resolve(LookSettings.colorScheme) }
    // The cards follow the theme that is on screen. Asking the system again here got it wrong on Linux, where Compose answers light whatever the desktop says.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val amoled = remember(revision) { s.resolve(LookSettings.amoled) }
    val dynamic = com.greenaltambe.vela.ui.theme.LocalDynamicColors.current
    val blend = remember(revision) { s.resolve(LookSettings.twoColorAccents) }
    Column(Modifier.fillMaxWidth().padding(top = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        com.greenaltambe.vela.ui.designsystem.VelaGroupTitle("Color scheme")
        // HScrollRow: on desktop a plain LazyRow cannot be scrolled (the wheel only goes up and down); this one drags, follows the wheel and has arrows.
        // It opens on the chosen one: there are more schemes than fit.
        val offered = Palettes.offered(dynamic != null)
        val place = androidx.compose.foundation.lazy.rememberLazyListState(offered.indexOf(current).coerceAtLeast(0))
        com.greenaltambe.vela.ui.components.HScrollRow(state = place, contentPadding = PaddingValues(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(offered, key = { it.name }) { p ->
                val system = dynamic.takeIf { p == ColorPalette.MATERIAL_YOU }
                val c = if (!dark) system?.light ?: Palettes.light(p) else (system?.dark ?: Palettes.dark(p)).let { if (amoled) it.asAmoled() else it }
                val chosen = p == current
                val label = LookSettings.colorScheme.choices.first { it.raw == p.name }.label
                Column(
                    Modifier.width(112.dp).clip(MaterialTheme.shapes.large).background(c.surfaceContainer)
                        .border(if (chosen) 3.dp else 1.dp, if (chosen) c.primary else c.outlineVariant, MaterialTheme.shapes.large)
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { s.setWithUndo(LookSettings.colorScheme, p.name, toasts) { r -> LookSettings.colorScheme.choices.first { it.raw == r }.label } })
                        .padding(Spacing.sm).testTag("customize.scheme.${p.name}"),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val look = Palettes.accents(p, dark, blend)
                        Box(Modifier.size(30.dp).clip(CircleShape).background(look?.fillBrush ?: androidx.compose.ui.graphics.SolidColor(c.primary)))
                        Box(Modifier.size(22.dp).clip(CircleShape).background(c.secondaryContainer))
                        Box(Modifier.size(22.dp).clip(CircleShape).background(Palettes.seek(p) ?: c.tertiary))
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
