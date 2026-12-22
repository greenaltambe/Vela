@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.ui.theme.IconSets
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
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.look.UndoToasts
import com.greenaltambe.vela.ui.components.icon
import com.greenaltambe.vela.ui.nav.NavConfig
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.settings.SettingItem
import com.greenaltambe.vela.ui.settings.SettingsScaffold
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.Spacing

/** Which Customize page shows which setting. The hub shows the theme; icons, navigation, Home and the progress bar have their own pages. */
object CustomizePages {
    val titles = mapOf("icons" to "Icons", "navigation" to "Navigation", "home" to "Home", "progress" to "Progress bar")

    fun pageFor(s: Setting<*>): String = when {
        s.key == "look.progressStyle" -> "progress"
        s.key == "look.iconTheme" || s.key == "look.phosphorWeight" -> "icons"
        s.key.startsWith("look.home.") -> "home"
        (s.key.startsWith("look.nav.") && s.key != "look.nav.hideChannelTabsOnScroll") || s.key == "device.miniPlayerStyle" -> "navigation"
        else -> "hub"
    }

    fun settingsOn(page: String): List<Setting<*>> = SettingsPages.settingsOf(SettingsPages.byId("customize")!!).filter { pageFor(it) == page }

    /** Every look setting has a visible row on the hub or on one of the pages: used by a test. */
    fun covered(): Set<String> = titles.keys.flatMap { settingsOn(it) }.map { it.key }.toSet() + setOf("look.theme", "look.colorScheme", "look.amoled", "look.nav.hideChannelTabsOnScroll", "look.cardSize", "look.uiScale", "look.textSize", "look.spacing", "look.motion.reduced")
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
    SettingsScaffold(
        "Customize Vela", modifier, onBack = { navigator.back() }, listTag = "customize.list",
        actions = { CustomizeMenu(s, SettingsPages.settingsOf(SettingsPages.byId("customize")!!), toasts, "customize.reset", "Reset all of Customize") },
    ) {
        settingsSection("look", "Look", listOf(LookSettings.theme, LookSettings.amoled), { it.key }) { st -> SettingItem(s, st, revision) }
        item(key = "colorScheme") { ColorSchemePicker(s, revision, toasts) }
        settingsSection("size", "Size", listOf(LookSettings.textSize, LookSettings.layoutDensity, LookSettings.cardSize, LookSettings.uiScale), { it.key }) { st -> SettingItem(s, st, revision) }
        val pages = CustomizePages.titles.keys.toList()
        settingsSection("pages", "Make it yours", pages, { it }) { id ->
            VelaListItem(
                CustomizePages.titles.getValue(id), Modifier.testTag("customize.row.$id"), remember(revision) { customizeSummary(id, s) },
                onClick = { navigator.push(Route.CustomizePage(id)) }, trailing = { Icon(AppIcons.chevronRight, null) },
            )
        }
        settingsSection("layout", "Layout", listOf(LookSettings.hideChannelTabsOnScroll, LookSettings.reduceMotion), { it.key }) { st -> SettingItem(s, st, revision) }
    }
}

private fun customizeSummary(id: String, s: SettingsResolver): String = when (id) {
    "progress" -> LookSettings.progressStyle.choices.first { it.raw == s.rawValue(LookSettings.progressStyle) }.label
    "icons" -> LookSettings.iconTheme.choices.first { it.raw == s.rawValue(LookSettings.iconTheme) }.label +
        if (s.resolve(LookSettings.iconTheme) == IconTheme.PHOSPHOR) " \u00B7 " + LookSettings.phosphorWeight.choices.first { it.raw == s.rawValue(LookSettings.phosphorWeight) }.label else ""
    "navigation" -> NavConfig.of(s).let { n -> "${if (n.floatingBar) "floating bar · " else ""}${n.barTabs.size} tabs · names ${if (n.showLabels) "shown" else "hidden"}${if (n.translucentBar) " · translucent" else ""}" }
    else -> "${HomeShelves.parse(s.resolve(LookSettings.homeShelves)).size} shelves · ${LookSettings.homeDensity.choices.first { it.raw == s.rawValue(LookSettings.homeDensity) }.label.substringBefore(" (")}"
}

@Composable
fun CustomizePageScreen(services: AppServices, navigator: Navigator, page: String, modifier: Modifier = Modifier) {
    val revision by services.settings.revision.collectAsState()
    val toasts = LocalUndoToasts.current
    val s = services.settings
    SettingsScaffold(
        CustomizePages.titles[page] ?: "Customize", modifier, onBack = { navigator.back() }, listTag = "customize.page.$page",
        actions = { CustomizeMenu(s, CustomizePages.settingsOn(page), toasts, "customize.resetPage") },
    ) {
        when (page) {
            "icons" -> {
                iconThemeItems(s, revision, toasts)
                if (s.resolve(LookSettings.iconTheme) == IconTheme.PHOSPHOR) settingsSection("weight", "", listOf(LookSettings.phosphorWeight), { it.key }) { st -> SettingItem(s, st, revision) }
            }
            "progress" -> progressItems(s, toasts)
            "home" -> homeItems(services, revision, toasts)
            "navigation" -> navigationItems(services, navigator, revision, toasts)
        }
    }
}

/**
 * Navigation: a picture of it, then the bottom bar, the tabs in their order (Subs and Library are always there and say so; Shorts has its own setting
 * and opens it; Home and Explore have a switch here), the side bar and the minimised video. Everything changes the real bars at once, with an Undo.
 */
private fun LazyListScope.navigationItems(services: AppServices, navigator: Navigator, revision: Int, toasts: UndoToasts) {
    val s = services.settings
    val nav = NavConfig.of(s)
    val rows = NavTabs.default
    item(key = "preview") { NavigationPreview(nav, services) }
    settingsSection("bar", "Bottom bar", listOf(LookSettings.bottomBar, LookSettings.detachedButton, LookSettings.showNavLabels, LookSettings.hideBarOnScroll), { it.key }) { st -> SettingItem(s, st, revision) }
    settingsSection("tabs", "Tabs", rows, { it.name }) { tab ->
        val entry = com.greenaltambe.vela.ui.components.navEntries(listOf(tab)).single()
        Box(Modifier.fillMaxWidth().testTag("customize.nav.row.${tab.name}")) {
            @Composable fun TabSwitch(setting: Setting<Boolean>, hint: String, tag: String) {
                val on = remember(revision) { s.resolve(setting) }
                VelaSwitchRow(entry.label, on, { v -> s.setWithUndo(setting, v.toString(), toasts) { r -> if (r == "true") "shown" else "hidden" } }, Modifier.testTag(tag), hint, entry.icon(on))
            }
            when (tab) {
                NavTab.HOME -> TabSwitch(LookSettings.showHome, "Off: Vela opens on Subscriptions and Home's feed is not loaded.", "customize.nav.home")
                NavTab.EXPLORE -> TabSwitch(LookSettings.showExplore, "Topics and live streams. Off: it stays reachable from the Browse Explore buttons.", "customize.nav.explore")
                NavTab.SHORTS -> {
                    val shown = remember(revision) { s.shortsEnabled() }
                    VelaListItem(
                        entry.label, Modifier.testTag("customize.nav.shorts"), if (shown) "Shown. Change it in the Shorts settings." else "Hidden. Change it in the Shorts settings.",
                        entry.icon(false), { navigator.push(Route.SettingsPage("shorts")) }, trailing = { Icon(AppIcons.chevronRight, null) },
                    )
                }
                else -> VelaListItem(entry.label, supporting = "Always shown", icon = entry.icon(false))
            }
        }
    }
    settingsSection("side", "Side bar", listOf(LookSettings.railCollapsed, LookSettings.sideLibrary), { it.key }) { st -> SettingItem(s, st, revision) }
    settingsSection("mini", "Minimised video", listOf(com.greenaltambe.vela.core.settings.Settings.miniPlayerStyle), { it.key }) { st -> SettingItem(s, st, revision) }
    settingsSection("look", "Look", listOf(LookSettings.translucentNavBar, LookSettings.animateNavIcons), { it.key }) { st -> SettingItem(s, st, revision) }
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

/** The seek-bar styles as a radio list: the chosen one animates its preview (40 % played, drawn by the scrubber's own code), the others are still. */
private fun LazyListScope.progressItems(s: SettingsResolver, toasts: UndoToasts) {
    item(key = "progress-intro") { Text("How the player's seek bar looks. The change shows in every video.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) }
    val styles = ProgressStyle.entries
    fun label(raw: String) = LookSettings.progressStyle.choices.first { it.raw == raw }.label
    settingsSection("progress", "", styles, { it.name }) { st ->
        val current = s.resolve(LookSettings.progressStyle)
        VelaListItem(
            label(st.name), Modifier.testTag("progress.${st.name}"), selected = st == current, role = Role.RadioButton, onClick = { s.setWithUndo(LookSettings.progressStyle, st.name, toasts, ::label) },
            leading = { RadioButton(selected = st == current, onClick = null) },
            below = { ProgressPreview(st, animate = st == current) },
        )
    }
}

@Composable
private fun ProgressPreview(style: ProgressStyle, animate: Boolean) {
    val wake = Accent.seekColors
    val surface = MaterialTheme.colorScheme.surfaceContainer
    // Lightning's glow is lost on a light page, so its preview sits on a strip as dark as the video it is drawn over in the player.
    val onDark = style == ProgressStyle.LIGHTNING
    val track = if (onDark) com.greenaltambe.vela.ui.theme.ExtraColors.onMedia.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline
    val backdrop = if (onDark) Modifier.padding(top = Spacing.xs).clip(MaterialTheme.shapes.small).background(com.greenaltambe.vela.ui.theme.ExtraColors.mediaBackground) else Modifier
    val phase = com.greenaltambe.vela.ui.components.rememberProgressPhase(style, animate)
    val lightningCore = com.greenaltambe.vela.ui.theme.ExtraColors.lightningCore
    Canvas(Modifier.fillMaxWidth().then(backdrop).height(if (onDark) 48.dp else 40.dp)) { drawProgress(style, 0.4f, wake, surface, track, track, track, wavePhase = phase.value, lightningCore = lightningCore) }
}

/** Home: the shelves (switch each and move it up or down), then density and chips, then the way back for hidden videos and channels. */
private fun LazyListScope.homeItems(services: AppServices, revision: Int, toasts: UndoToasts) {
    val s = services.settings
    if (!s.resolve(LookSettings.showHome)) item(key = "home-hidden") {
        Text("Home is hidden (Customize > Navigation), so nothing here shows until it is switched on.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("customize.home.hidden"))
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
    Column(Modifier.fillMaxWidth().padding(top = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        com.greenaltambe.vela.ui.designsystem.VelaGroupTitle("Color scheme")
        // HScrollRow: on desktop a plain LazyRow cannot be scrolled (the wheel only goes up and down); this one drags, follows the wheel and has arrows.
        com.greenaltambe.vela.ui.components.HScrollRow(contentPadding = PaddingValues(horizontal = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(Palettes.offered(dynamic != null), key = { it.name }) { p ->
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
                        Box(Modifier.size(30.dp).clip(CircleShape).background(c.primary))
                        Box(Modifier.size(22.dp).clip(CircleShape).background(c.secondaryContainer))
                        Box(Modifier.size(22.dp).clip(CircleShape).background(c.tertiary))
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
