@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.AccountKind
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.LocalEmbeddedInPane
import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaCardGroup
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaMenu
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.look.UndoToasts
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.nav.LocalPlaceKeeper
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.PlaceKeeper
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.rememberPageListState
import com.greenaltambe.vela.ui.navDirection
import com.greenaltambe.vela.ui.settings.SettingItem
import com.greenaltambe.vela.ui.settings.SettingsScaffold
import com.greenaltambe.vela.ui.settings.settingsSection
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.Spacing

/** The icon on a page's tile. */
@Composable
internal fun SettingsPage.tileIcon(): ImageVector = when (id) {
    "customize" -> AppIcons.palette; "playback" -> AppIcons.play; "extras" -> AppIcons.timer; "home" -> AppIcons.home; "feed" -> AppIcons.subscriptions
    "playlists" -> AppIcons.playlist; "notifications" -> AppIcons.notifications
    "shorts" -> AppIcons.shorts; "wellbeing" -> AppIcons.history; "accounts" -> AppIcons.account; "safety" -> AppIcons.shield; "privacy" -> AppIcons.lock; "downloads" -> AppIcons.download
    "auto" -> AppIcons.refresh; "blocklist" -> AppIcons.close; "storage" -> AppIcons.folder; "backup" -> AppIcons.save; "sync" -> AppIcons.cloud; "updates" -> AppIcons.speed; "health" -> AppIcons.info
    else -> AppIcons.settings
}

/** The screen a link row leads to (Accounts, the download rules, Backup, Health, the Customize hub). */
internal fun SettingsPage.linkRoute(): Route = when (link) {
    SettingsLink.CUSTOMIZE -> Route.Customize
    SettingsLink.ACCOUNTS -> Route.Accounts
    SettingsLink.DOWNLOAD_RULES -> Route.DownloadRules
    SettingsLink.BLOCKLIST -> Route.Blocklist
    SettingsLink.BACKUP -> Route.Backup
    SettingsLink.SYNC -> Route.Sync
    SettingsLink.HEALTH -> Route.Health
    SettingsLink.WATCH_STATS -> Route.WatchStats
    SettingsLink.NONE -> Route.SettingsPage(id)
}

/** What tapping the row opens: a page of settings, or the linked screen directly when the row owns no settings (so no setting is only reachable through search). */
internal fun SettingsPage.route(): Route =
    if (link == SettingsLink.NONE || link == SettingsLink.CUSTOMIZE || SettingsPages.settingsOf(this).isEmpty()) linkRoute() else Route.SettingsPage(id)

/** The pages that share the two-pane layout of Settings on wide windows: every page the settings list leads to. */
internal fun Route.isSettingsPane(): Boolean = this == Route.Settings || settingsPageId() != null

/** The page of the settings list that is open for [route] (highlighted in the two-pane list). */
private fun selectedPageId(route: Route): String = route.settingsPageId() ?: SettingsPages.all.first().id

/** The page of the settings list this route belongs to; null for a page that is not one of its own. */
private fun Route.settingsPageId(): String? = when (this) {
    is Route.SettingsPage -> pageId
    is Route.CustomizePage -> Route.Customize.settingsPageId()
    else -> SettingsPages.all.firstOrNull { it.linkRoute() == this }?.id
}

/**
 * One Settings route on its own: the home list, a page of settings, or a screen the list links to. On a phone this is the whole screen; on a
 * wide window it is the right pane of [SettingsPaneHost].
 */
@Composable
internal fun SettingsRouteContent(services: AppServices, navigator: Navigator, route: Route, modifier: Modifier = Modifier) = KeepsPlace(navigator, route) {
    when (route) {
        Route.Settings -> SettingsHost(services, navigator, modifier)
        is Route.SettingsPage -> SettingsPageScreen(services, navigator, route.pageId, route.highlight, modifier)
        Route.Customize -> CustomizeScreen(services, navigator, modifier)
        is Route.CustomizePage -> CustomizePageScreen(services, navigator, route.page, modifier)
        Route.Accounts -> AccountsScreen(services, navigator, modifier)
        Route.Backup -> BackupScreen(services, navigator, modifier)
        Route.Sync -> SyncScreen(services, navigator, modifier)
        Route.Health -> HealthScreen(services, navigator, modifier)
        Route.Blocklist -> BlocklistScreen(services, navigator, modifier)
        Route.DownloadRules -> DownloadRulesScreen(services, navigator, modifier)
        Route.WatchStats -> WatchStatsScreen(services, navigator, modifier)
        else -> Unit
    }
}

/** [content] is the page [route]: Back returns to where its list was left. */
@Composable
private fun KeepsPlace(navigator: Navigator, route: Route, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalPlaceKeeper provides remember(navigator, route) { PlaceKeeper(navigator, route) }, content = content)

/**
 * Settings, on any window. Under 840 dp each screen is a push over the last. At 840 dp and above: the list of pages on the left (its Settings title and
 * search with it), the open page on the right; picking a page replaces the right pane (so Back leaves Settings in one step).
 * The open page has a Back arrow only when it was opened from outside Settings, such as the download rules from Downloads.
 */
@Composable
internal fun SettingsPaneHost(services: AppServices, navigator: Navigator, route: Route, modifier: Modifier = Modifier) {
    val wide = LocalWindowSize.current == WindowSizeClass.EXPANDED
    if (!wide) { SettingsRouteContent(services, navigator, route, modifier); return }
    val detail = if (route == Route.Settings) SettingsPages.all.first().route() else route
    Row(modifier.fillMaxWidth().fillMaxHeight()) {
        Box(Modifier.width(400.dp).fillMaxHeight()) { KeepsPlace(navigator, Route.Settings) { SettingsHome(services, navigator, selectedId = selectedPageId(route), showBack = false) } }
        VerticalDivider(color = com.greenaltambe.vela.ui.theme.VelaTheme.surfaces.line)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val fromOutside = route != Route.Settings && navigator.previous?.isSettingsPane() == false
            CompositionLocalProvider(LocalEmbeddedInPane provides !fromOutside) {
                // The same page motion as everywhere: a page picked from the list replaces the pane (a cross-fade), a page opened from it slides in.
                val m = LocalMotion.current
                val action = navigator.lastAction
                val maxShift = with(LocalDensity.current) { VelaMotion.PAGE_SHIFT_MAX.roundToPx() }
                AnimatedContent(detail, transitionSpec = { VelaMotion.pageTransition(m, navDirection(action) { 0 }, maxShift) }, label = "settingsPane") { r -> SettingsRouteContent(services, navigator, r, Modifier) }
            }
        }
    }
}

/** Settings home on a phone or a narrow window. */
@Composable
fun SettingsHost(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) =
    SettingsHome(services, navigator, selectedId = null, showBack = navigator.canGoBack, modifier = modifier)

/**
 * The list of settings pages: a large collapsing title, the search field, the account row, then the groups of pages. Search results are single
 * settings in the same rows; picking one opens its page and highlights the setting. Everything is generated from [SettingsPages] and the schema.
 */
@Composable
internal fun SettingsHome(services: AppServices, navigator: Navigator, selectedId: String?, showBack: Boolean, modifier: Modifier = Modifier) {
    val keeper = LocalPlaceKeeper.current
    var query by remember { mutableStateOf(keeper?.place?.search.orEmpty()) }
    val list = rememberPageListState(search = { query })
    val revision by services.settings.revision.collectAsState()
    val account by services.accounts.active.collectAsState()
    val results = remember(query) { if (query.isBlank()) emptyList() else Settings.search(query, services.shownSettings) }
    val wide = LocalWindowSize.current == WindowSizeClass.EXPANDED
    // On a wide window the right pane is replaced by the next page; on a phone the next page is pushed.
    val go: (Route) -> Unit = { r -> if (wide && navigator.current != Route.Settings && navigator.current.isSettingsPane()) navigator.replace(r) else navigator.push(r) }
    SettingsScaffold("Settings", modifier, onBack = if (showBack) ({ navigator.back() }) else null, listTag = "settings.list", state = list) {
        item(key = "search") {
            VelaSearchField(query, { query = it }, {}, Modifier.fillMaxWidth().padding(bottom = Spacing.sm), placeholder = "Search settings", tag = "settings.search")
        }
        if (query.isNotBlank()) {
            if (results.isEmpty()) item(key = "none") { EmptyState("No settings match \"$query\".") }
            settingsSection("results", "", results, { it.key }) { s ->
                val page = SettingsPages.pageOf(s)
                VelaListItem(
                    s.title, Modifier.testTag("settings.result.${s.key}"), page?.title,
                    onClick = { page?.let { p -> go(if (p.link == SettingsLink.CUSTOMIZE) Route.CustomizePage(CustomizePages.pageFor(s)) else Route.SettingsPage(p.id, highlight = s.key)) } },
                )
            }
            return@SettingsScaffold
        }
        settingsSection("account", "", listOf("account"), { it }) {
            val local = account.kind == AccountKind.LOCAL
            VelaListItem(
                if (local) "Local (not signed in)" else account.displayName, Modifier.testTag("settings.account"),
                if (local) "Sign in to sync subscriptions and playlists" else account.maskedEmail ?: account.label, onClick = { go(Route.Accounts) }, selected = selectedId == "accounts",
                leading = { Avatar(if (local) "Local" else account.displayName, size = 40.dp, url = account.avatarUrl) },
                trailing = { Icon(AppIcons.chevronRight, null) },
            )
        }
        SettingsGroup.entries.forEach { group ->
            val pages = SettingsPages.all.filter { it.group == group }
            if (pages.isEmpty()) return@forEach
            settingsSection(group.name, group.title, pages, { it.id }) { page ->
                VelaListItem(
                    page.title, Modifier.testTag("settings.page.${page.id}"), icon = page.tileIcon(), onClick = { go(page.route()) }, selected = page.id == selectedId,
                    trailing = { Icon(AppIcons.chevronRight, null) },
                    below = { Text(remember(revision) { SettingsSummaries.of(page, services.settings, services.settingPlatform) }, Modifier.testTag("settings.summary.${page.id}"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
    }
}

/** One line of a page: a setting, or the SponsorBlock categories folded into one expandable row. */
private sealed interface PageRow {
    val key: String
    class One(val setting: Setting<*>) : PageRow { override val key get() = setting.key }
    class Group(val kids: List<Setting<*>>) : PageRow { override val key get() = "group-segments" }
}

private fun rowsOf(settings: List<Setting<*>>, expanded: Boolean): List<PageRow> = buildList {
    val kids = settings.filter { it.key.startsWith("sponsorblock.action.") }
    var groupAdded = false
    settings.forEach { s ->
        if (s in kids) { if (!groupAdded) { add(PageRow.Group(kids)); groupAdded = true; if (expanded) kids.forEach { add(PageRow.One(it)) } } }
        else add(PageRow.One(s))
    }
}

/**
 * A page's own settings in titled sections (see [SettingsPages.sectionsOf]), a row to the screen it also leads to, and "Reset this page" in the
 * top bar's menu. Rows are composed lazily, so opening a page costs what is on screen, not what the page holds.
 */
@Composable
fun SettingsPageScreen(services: AppServices, navigator: Navigator, pageId: String, highlight: String?, modifier: Modifier = Modifier) {
    val page = SettingsPages.byId(pageId)
    val revision by services.settings.revision.collectAsState()
    val toasts = LocalUndoToasts.current
    if (page == null) {
        SettingsScaffold("Settings", modifier, onBack = { navigator.back() }, listTag = "settings.pageList") { item { EmptyState("This settings page does not exist.") } }
        return
    }
    // Resetting the page resets what it shows: a setting only the other app reads keeps its value, which sync would carry there.
    val sections = remember(page) { SettingsPages.sectionsOf(page, services.shownSettings) }
    val all = remember(sections) { sections.flatMap { it.settings } }
    var segmentsOpen by remember(pageId) { mutableStateOf(highlight?.startsWith("sponsorblock.action.") == true) }
    val rowsBySection = sections.map { it to rowsOf(it.settings, segmentsOpen) }
    val keeper = LocalPlaceKeeper.current
    val returned = remember(keeper) { keeper?.place != null }
    val state = rememberPageListState()
    // A search jump scrolls to the setting it found; coming back to the page later leaves it where it was.
    LaunchedEffect(highlight, pageId) {
        if (highlight == null || returned) return@LaunchedEffect
        var index = if (page.link != SettingsLink.NONE) 1 else 0
        for ((sec, rows) in rowsBySection) {
            if (sec.title.isNotBlank()) index++
            val at = rows.indexOfFirst { it.key == highlight }
            if (at >= 0) { state.animateScrollToItem(index + at); return@LaunchedEffect }
            index += rows.size
        }
    }
    SettingsScaffold(
        page.title, modifier, onBack = { navigator.back() }, listTag = "settings.pageList", state = state,
        actions = {
            var menu by remember { mutableStateOf(false) }
            Box {
                VelaIconButton(AppIcons.more, "More options", { menu = true }, Modifier.testTag("settings.pageMenu"))
                VelaMenu(menu, { menu = false }, listOf(VelaAction("Reset this page", AppIcons.refresh, tag = "settings.resetPage") { resetPage(services.settings, all, toasts) }))
            }
        },
    ) {
        if (page.link != SettingsLink.NONE) item(key = "linked") { Column {
            VelaCardGroup(Modifier.padding(top = Spacing.sm)) {
                VelaListItem(
                    page.linkLabel ?: "Manage ${page.title.replaceFirstChar { it.lowercase() }}", Modifier.testTag("settings.openLinked"), icon = page.tileIcon(),
                    onClick = { navigator.push(page.linkRoute()) }, trailing = { Icon(AppIcons.chevronRight, null) },
                )
            }
            // Digital wellbeing: a Delay or Lock that was loosened still applies today (in the same item, so a search jump's row count stays right).
            if (page.id == "wellbeing") {
                val kept = remember(revision) { services.wellbeing.keptUntilLater() }
                if (kept.isNotEmpty()) Text(
                    "You loosened a limit you had set to Delay or Lock. It applies as before for now: ${kept.joinToString("; ")}.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm, start = Spacing.sm, end = Spacing.sm).testTag("wellbeing.kept"),
                )
            }
        } }
        rowsBySection.forEach { (sec, rows) ->
            settingsSection("sec-${sec.title.ifBlank { "main" }}", sec.title, rows, { it.key }) { row ->
                when (row) {
                    // The layout of the bars is a page of its own, not a value to type.
                    is PageRow.One -> if (row.setting == LookSettings.phoneLayout || row.setting == LookSettings.desktopLayout) VelaListItem(
                        row.setting.title, Modifier.testTag("setting.${row.setting.key}"), row.setting.description, onClick = { navigator.push(Route.CustomizePage("navigation")) },
                        trailing = { Icon(AppIcons.chevronRight, null) },
                    ) else SettingItem(services.settings, row.setting, revision, highlighted = row.setting.key == highlight)
                    is PageRow.Group -> VelaListItem(
                        "Segments by category", Modifier.testTag("settings.group.segments"), "Skip, mute or ask for each kind of segment", onClick = { segmentsOpen = !segmentsOpen },
                        trailing = { Icon(if (segmentsOpen) AppIcons.chevronUp else AppIcons.chevronDown, null) },
                    )
                }
            }
        }
    }
}

/** Puts every setting of a page back to its default in one change, with one Undo. */
internal fun resetPage(resolver: SettingsResolver, settings: List<Setting<*>>, toasts: UndoToasts) {
    resolver.changeWithUndo(settings, toasts, "Page reset to defaults") { settings.forEach { resolver.resetToDefault(it) } }
}
