package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntRect
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.NotifyLevel
import com.greenaltambe.vela.data.SubscribedChannel
import com.greenaltambe.vela.feed.ChannelOrder
import com.greenaltambe.vela.feed.matchingChannels
import com.greenaltambe.vela.feed.sortChannels
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.ChipRow
import com.greenaltambe.vela.ui.components.OwnBarPage
import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.components.VelaTopBar
import com.greenaltambe.vela.ui.components.bleed
import com.greenaltambe.vela.ui.components.onHold
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.designsystem.dotsInLine
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.barPadding
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

/** More channels than this are a list to search in. */
private const val SEARCH_FROM = 8

/**
 * Every channel you follow: a place to find one, so the search and the list come first. A row opens the channel, its bell turns the notifications off and on, and its
 * dots have the rest. What is for all of them at once (sync, import, every bell) is behind the dots of the page.
 */
@Composable
fun AllChannelsScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val accountId = services.accounts.active.collectAsState().value.id
    val entries by services.feed.entries.collectAsState()
    var revision by remember { mutableStateOf(0) }
    val channels = rememberAsync(accountId, entries, revision, keepWhileLoading = true, first = { services.subscriptions.all() }, compute = { services.subscriptions.all() })
    val levels = remember(accountId, channels, revision) { services.subscriptions.notifyLevels() }
    var query by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(ChannelOrder.NAME) }
    val syncing = navigator.subscriptionsStore.syncing
    val shown = remember(channels, query, order) { matchingChannels(sortChannels(channels, order), query) { it.name } }
    val real = services.personalizedIsReal()
    val toasts = LocalUndoToasts.current
    val own = rememberCoroutineScope()
    val scope = LocalAccountScope.current ?: own
    val import = rememberChannelImport(services, navigator) { revision++ }
    var menu by remember { mutableStateOf<Pair<SubscribedChannel, IntRect?>?>(null) }
    var pageMenu by remember { mutableStateOf(false) }
    var dots by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // One press turns a channel's notifications off, and on again at the level they had.
    val change = rememberBellChange(services)
    val before = remember { HashMap<String, NotifyLevel>() }
    fun turn(c: SubscribedChannel, was: NotifyLevel) {
        if (was != NotifyLevel.NONE) before[c.channelId] = was
        val to = if (was == NotifyLevel.NONE) before[c.channelId] ?: NotifyLevel.ALL else NotifyLevel.NONE
        change(c.channelId, to) { revision++ }
        toasts.show(if (to == NotifyLevel.NONE) "Notifications off for ${c.name}" else "Notifications for ${c.name}: ${to.shownLabel(real)}") { change(c.channelId, was) { revision++ } }
    }

    // Signed in, every channel's bell is one change on YouTube, and those are limited per hour: say what that means before starting.
    var bulk by remember { mutableStateOf<NotifyLevel?>(null) }
    fun differing(l: NotifyLevel) = channels.map { it.channelId }.filter { (levels[it] ?: NotifyLevel.PERSONALIZED) != l }
    fun setAll(l: NotifyLevel) {
        if (real) differing(l).forEach { id -> changeBell(services, toasts, scope, id, l) } else services.subscriptions.setAllNotifyLevels(l)
        revision++; toasts.show("All channels set to ${l.shownLabel(real)}.")
    }
    bulk?.let { l ->
        val n = differing(l).size
        val perHour = services.settings.resolve(Settings.accountWritesPerHour).toInt().coerceAtLeast(1)
        VelaDialog(
            "Set ${channelCount(n)} to ${l.shownLabel(real)}?", { bulk = null }, VelaAction("Change", tag = "subs.notifyAll.confirm") { bulk = null; setAll(l) },
            text = if (n <= perHour) "Each one is changed on YouTube too." else "Each one is changed on YouTube too. Vela sends at most $perHour account changes an hour, so this takes about ${(n + perHour - 1) / perHour} hours, and likes or subscriptions made meanwhile wait behind it. This device shows the new bells at once.",
        )
    }

    val pointer = LocalVelaPlatform.current.pointer
    val wide = LocalWindowSize.current != WindowSizeClass.COMPACT
    // With a mouse and room the two ways to bring channels are buttons in the bar.
    val inBar = pointer && wide
    if (pageMenu) {
        var removes by remember { mutableStateOf(services.settings.resolve(Settings.accountSyncRemovesChannels)) }
        val everyLevel = levels.values.distinct().singleOrNull()
        val syncs = import.sync != null && services.accounts.active.value.isSignedIn
        VelaItemMenu(
            { pageMenu = false }, emptyList(),
            listOf(
                if (inBar) emptyList() else import.actions,
                listOfNotNull(
                    if (syncs) VelaAction("Sync also removes channels", AppIcons.refresh, if (removes) "Those you no longer follow on YouTube go here too." else "Off: a sync only adds.", checked = removes, tag = "subs.syncRemoves") {
                        removes = !removes; services.settings.set(Settings.accountSyncRemovesChannels, removes)
                    } else null,
                    if (channels.isNotEmpty()) VelaAction(
                        "Notifications for all", AppIcons.notifications, tag = "subs.notifyAll",
                        page = VelaActionPage("Notifications for all", listOf(NotifyLevel.entries.map { l -> VelaAction(l.shownLabel(real), l.bell(), l.explanation(real), selected = l == everyLevel, tag = "subs.notifyAll.${l.name}") { if (real) bulk = l else setAll(l) } })),
                    ) {} else null,
                ),
            ),
            Modifier.testTag("subs.pageMenu"), dots?.inWindow(), "Channels",
        ) { Text("Channels", style = MaterialTheme.typography.titleMedium) }
    }

    OwnBarPage(modifier.fillMaxSize(), bar = { translucent ->
        VelaTopBar("Channels", onBack = { navigator.back() }, translucent = translucent, actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (inBar) import.actions.forEach { a -> VelaButton(a.short ?: a.label, a.onClick, Modifier.testTag(a.tag.orEmpty()), ButtonKind.SECONDARY, a.icon, a.enabled) }
                // The bar ends 4 dp from the edge: the dots end where the page does.
                Box(Modifier.padding(end = Spacing.gutter - Spacing.xs).dotsInLine().onPlaced { dots = it }) { VelaMoreButton("Options for all channels", { pageMenu = true }, Modifier.testTag("subs.more")) }
            }
        })
    }) { place ->
        val gutter = Spacing.gutter
        val grid = rememberLazyGridState()
        LaunchedEffect(order, query, syncing) { grid.requestScrollToItem(0) }
        LazyVerticalGrid(
            GridCells.Fixed(if (wide) 2 else 1), place.testTag("subs.channels"), state = grid, contentPadding = barPadding(PaddingValues(start = gutter, end = gutter, top = VelaTheme.spacing.xs, bottom = VelaTheme.spacing.md)),
            horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xl),
        ) {
            if (syncing) item(key = "syncing", span = { GridItemSpan(maxLineSpan) }, contentType = "notice") { Box(Modifier.padding(bottom = VelaTheme.spacing.sm)) { SyncingNotice() } }
            if (channels.isNotEmpty()) item(key = "find", span = { GridItemSpan(maxLineSpan) }, contentType = "find") {
                val focus = LocalFocusManager.current
                val search = @Composable { m: Modifier -> VelaSearchField(query, { query = it }, { focus.clearFocus() }, m, placeholder = "Search ${channelCount(channels.size)}", compact = pointer, tag = "subs.search") }
                val orders = @Composable { m: Modifier -> ChipRow(m, bleed = !wide) { items(ChannelOrder.entries.size, key = { it }) { i -> ChannelOrder.entries[i].let { o -> VelaChip(o.label, o == order, { order = o }, Modifier.testTag("subs.order.${o.name}")) } } } }
                if (wide) Row(Modifier.padding(bottom = VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    if (channels.size > SEARCH_FROM) search(Modifier.weight(1f).widthIn(max = VelaTheme.styles.dialog.maxWidth))
                    orders(Modifier.weight(1f))
                } else Column(Modifier.padding(bottom = VelaTheme.spacing.sm), verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
                    if (channels.size > SEARCH_FROM) search(Modifier.fillMaxWidth())
                    orders(Modifier)
                }
            }
            if (shown.isEmpty()) item(key = "none", span = { GridItemSpan(maxLineSpan) }, contentType = "state") {
                if (channels.isEmpty()) EmptyState("The channels you follow are listed here.", actionLabel = "Find channels", onAction = { navigator.push(Route.Search()) }, title = "No channels yet", icon = AppIcons.subscriptions)
                else EmptyState("No channel matches \"${query.trim()}\".", actionLabel = "Show all", onAction = { query = "" })
            }
            items(shown, key = { it.channelId }, contentType = { "channel" }) { c ->
                ChannelRow(services, c, levels[c.channelId] ?: NotifyLevel.PERSONALIZED, real, { navigator.push(Route.Channel(c.channelId, c.name)) }, { turn(c, it) }, { at -> menu = c to at })
            }
        }
    }
    ChannelMenu(services, navigator, menu?.first, { menu = null }, { revision++ }, menu?.second)
}

/** A channel of the list. [onMenu] is given where its dots are, or nothing after a hold or a right click, when the menu opens at the pointer. */
@Composable
private fun ChannelRow(services: AppServices, c: SubscribedChannel, level: NotifyLevel, real: Boolean, onOpen: () -> Unit, onBell: (NotifyLevel) -> Unit, onMenu: (IntRect?) -> Unit) {
    var dots by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // The picture stands in line with the page; the highlight of a press reaches past it.
    Box(Modifier.bleed(VelaTheme.styles.row.padding)) {
        VelaListItem(
            c.shownName, Modifier.clip(VelaTheme.styles.card.shape).onHold("Options for ${c.name}") { onMenu(null) }.clickable(role = Role.Button, onClick = onOpen).testTag("subs.channelTile"),
            supporting = newestText(services, c, "Newest"), leading = { Avatar(c.name, size = VelaTheme.styles.sheet.avatar, url = c.avatarUrl) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VelaIconButton(level.bell(), "Notifications from ${c.name}: ${level.shownLabel(real)}", { onBell(level) }, Modifier.testTag("subs.channelBell"))
                    Box(Modifier.dotsInLine().onPlaced { dots = it }) { VelaMoreButton("Options for ${c.name}", { onMenu(dots?.inWindow()) }, Modifier.testTag("subs.channelMenu")) }
                }
            },
        )
    }
}
