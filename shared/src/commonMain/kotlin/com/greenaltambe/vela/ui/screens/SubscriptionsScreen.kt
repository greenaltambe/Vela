package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.data.SubscribedChannel
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedContext
import com.greenaltambe.vela.feed.FeedEntry
import com.greenaltambe.vela.feed.FeedMark
import com.greenaltambe.vela.feed.SubscriptionGroup
import com.greenaltambe.vela.feed.SubscriptionGroups
import com.greenaltambe.vela.feed.SubscriptionVisits
import com.greenaltambe.vela.feed.WatchedLookup
import com.greenaltambe.vela.feed.channelsWithNewFirst
import com.greenaltambe.vela.feed.feedDay
import com.greenaltambe.vela.feed.feedMarks
import com.greenaltambe.vela.feed.shortsFeedPipeline
import com.greenaltambe.vela.feed.standardFeedPipeline
import com.greenaltambe.vela.modules.dearrow.DeArrowStep
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.components.RefreshBox
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaDividerLabel
import com.greenaltambe.vela.ui.designsystem.VelaFace
import com.greenaltambe.vela.ui.designsystem.VelaFaces
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import com.greenaltambe.vela.ui.designsystem.VelaPageTitle
import com.greenaltambe.vela.ui.designsystem.VelaRoundButton
import com.greenaltambe.vela.ui.designsystem.VelaSectionHeader
import com.greenaltambe.vela.ui.designsystem.VelaShortsShelf
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.ShortsFrom
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Instant

/** Rows composed and prefetched at first; more are added as the end is reached. */
private const val PAGE = 60

private const val SHORTS_IN_ROW = 20

/** Videos above the Shorts: the page is about those, and on a phone this many fill its first screen. */
private const val VIDEOS_BEFORE_SHORTS = 4

/** The Subscriptions page as it was left, kept with the page stack: coming back from a channel finds the same group and the same place in the list. */
class SubscriptionsStore {
    var group: String? = null
    var pageSize: Int = PAGE
    /** The channels are being asked from YouTube: said on every page that shows them, also after leaving the one it was started on. */
    var syncing by mutableStateOf(false)
    var scroll = ScrollMemory()
        private set
    private var account: String? = null
    private var leftAt: Instant? = null

    /** A new visit, or another account, starts at the top. */
    internal fun enter(accountId: String, now: Instant) {
        if (account != accountId || leftAt?.let { now - it > SubscriptionVisits.REST } == true) clear()
        account = accountId
    }
    internal fun leave(now: Instant) { leftAt = now }
    fun clear() { group = null; pageSize = PAGE; scroll = ScrollMemory(); leftAt = null }
}

private fun quickShown(services: AppServices, entries: List<FeedEntry>, members: Set<String>?, most: Int): List<VideoSummary> =
    standardFeedPipeline(WatchedLookup.None, services.blocklist.rules()).run(entries.take(most).map { it.video }, FeedContext(services.settings)).filter { !it.isShort && (members == null || it.channelId in members) }

/**
 * The Subscriptions page: the groups, the channels with something new first, then the new videos under the day they came out, with the Shorts after the first few
 * and a line where the last visit ended. Pull down to refresh; it only refetches on its own when the last refresh is old.
 */
@Composable
fun SubscriptionsScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val refreshing by services.feed.refreshing.collectAsState()
    val entries by services.feed.entries.collectAsState()
    val failures by services.feed.failures.collectAsState()
    val branding by services.modules.dearrow.revision.collectAsState()
    // Shorts are off for the whole page when the global Shorts setting is Hide; read live so changing it takes effect at once.
    val settingsRevision by services.settings.revision.collectAsState()
    val shortsOn = remember(settingsRevision) { services.settings.shortsEnabled() }
    val accountId = services.accounts.active.collectAsState().value.id
    val store = navigator.subscriptionsStore
    remember(accountId) { store.enter(accountId, services.clock.now()) }

    // The cache is already on screen; this brings it up to date, but only when it has gone stale (not on every visit).
    LaunchedEffect(Unit) { services.feed.refreshIfStale() }
    val refresh: () -> Unit = { scope.launch { services.feed.refresh() } }

    // Groups: with one chosen, the channels, the Shorts and the videos are only those of its channels.
    val groupRevision by SubscriptionGroups.revision.collectAsState()
    val groups = remember(groupRevision, accountId) { services.subscriptionGroups.groups() }
    var selectedGroup by remember { mutableStateOf(store.group) }
    fun select(id: String?) { selectedGroup = id; store.group = id }
    val group = groups.firstOrNull { it.id == selectedGroup }
    val members: Set<String>? = group?.channelIds
    var editingGroup by remember { mutableStateOf<SubscriptionGroup?>(null) }
    var creatingGroup by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf<SubscriptionGroup?>(null) }

    // What changed from this page: the list is read again, and the videos of a channel just left go at once, not at the next refresh.
    var revision by remember { mutableStateOf(0) }
    var gone by remember(accountId) { mutableStateOf(emptySet<String>()) }
    var channelMenu by remember { mutableStateOf<SubscribedChannel?>(null) }
    var bringing by remember { mutableStateOf(false) }
    val import = rememberChannelImport(services, navigator) { revision++ }

    // Where the last visit ended. It stays put while this one lasts; a private visit reads it and leaves no trace.
    val visits = remember(accountId) { services.subscriptionVisits }
    var line by remember(accountId) { mutableStateOf(visits.line(services.clock.now())) }
    LaunchedEffect(entries, refreshing) {
        if (refreshing) line = visits.line(services.clock.now())
        else if (!services.isPrivate) visits.saw(entries.mapNotNull { it.publishedAt }.maxOrNull(), services.clock.now())
    }
    val entriesNow by rememberUpdatedState(entries)
    DisposableEffect(visits) {
        onDispose {
            store.leave(services.clock.now())
            if (!services.isPrivate) visits.saw(entriesNow.mapNotNull { it.publishedAt }.maxOrNull(), services.clock.now())
        }
    }

    // On a desktop the page names itself, as Home does, and its refresh button stands beside the name.
    val ownTitle = LocalWindowSize.current != WindowSizeClass.COMPACT && LocalVelaPlatform.current.pointer
    RefreshBox(isRefreshing = refreshing, onRefresh = refresh, modifier = modifier.fillMaxSize(), button = !ownTitle) {
        val channels = rememberAsync(refreshing, entries, revision, keepWhileLoading = true, first = { services.subscriptions.all() }, compute = { services.subscriptions.all() })
        val notifRevision by services.notificationsRevision.collectAsState()
        val unread = rememberAsync(notifRevision, keepWhileLoading = true, first = { emptySet<String>() }, compute = { services.notifications.unreadUploadChannels() })
        // The pipeline (watched lookup included) runs off the main thread; the cached rows show at once through the quick pass.
        val blocked by services.blocklist.revision.collectAsState()
        val watched = rememberWatchedRule(services)
        val filtered = rememberAsync(entries, failures, branding, blocked, watched, members, keepWhileLoading = true,
            first = { quickShown(services, entries, members, store.pageSize) },
            compute = {
                standardFeedPipeline(services.watchedLookup(), services.blocklist.rules()).with(DeArrowStep(services.modules.dearrow, DeArrowSurface.FEED))
                    .run(entries.map { it.video }, FeedContext(services.settings)).filter { !it.isShort && (members == null || it.channelId in members) }
            })
        val all = remember(filtered, gone) { if (gone.isEmpty()) filtered else filtered.filter { it.channelId !in gone } }
        val allShorts = rememberAsync(entries, shortsOn, blocked, watched, members, keepWhileLoading = true, first = { emptyList<VideoSummary>() },
            compute = { if (!shortsOn) emptyList() else shortsFeedPipeline(services.watchedLookup(), services.blocklist.rules()).run(entries.map { it.video }, FeedContext(services.settings)).filter { members == null || it.channelId in members }.take(SHORTS_IN_ROW) })
        val shorts = remember(allShorts, gone) { if (gone.isEmpty()) allShorts else allShorts.filter { it.channelId !in gone } }
        // Only the first page is handed to the list and prefetched; the next page is appended when the end is reached.
        var pageSize by remember { mutableStateOf(store.pageSize) }
        val shown = remember(all, pageSize) { all.take(pageSize) }
        val shownIds = remember(shown) { shown.map { it.id } }
        LaunchedEffect(shownIds) { services.modules.dearrow.prefetch(shownIds) }

        // With older videos to show, a line above them says what failed; with none, the whole page does.
        val nothingLoaded = entries.isEmpty() && failures.isNotEmpty()
        val state: ListState = when {
            shown.isEmpty() && refreshing -> ListState.Loading
            shown.isEmpty() && channels.isEmpty() -> ListState.Empty(
                "Their new videos appear here, newest first. You do not need an account.", "Find channels", "Follow a few channels", AppIcons.subscriptions,
                VelaAction("Bring them from YouTube", enabled = !store.syncing, tag = "subs.bring") { bringing = true },
            ) { navigator.push(Route.Search()) }
            shown.isEmpty() && shorts.isNotEmpty() -> ListState.Ready
            nothingLoaded -> ListState.Error("Your channels could not be checked. Check your connection.", refresh)
            shown.isEmpty() && group != null && group.channelIds.isEmpty() -> ListState.Empty("${group.name} has no channels yet.", "Edit group") { editingGroup = group }
            shown.isEmpty() && group != null -> ListState.Empty("Nothing new from ${group.name}.", "Refresh", onAction = refresh)
            shown.isEmpty() -> ListState.Empty("Nothing new from your channels.", "Refresh", onAction = refresh)
            else -> ListState.Ready
        }

        // The places of the headings go by all the videos, not only those shown so far, so none moves when the next page is added.
        val plans = remember(all, shorts.isEmpty(), line) {
            val now = services.clock.now(); val offset = services.utcOffsetMinutes(); val seen = line
            val days = all.map { feedDay(it.uploadedAt, now, offset) }
            val new = if (seen == null) null else all.indexOfFirst { v -> v.uploadedAt.let { it == null || it <= seen } }.let { if (it < 0) all.size else it }
            val known = HashMap<Int, List<FeedMark>>()
            val plan: (Int) -> List<FeedMark> = { columns -> known.getOrPut(columns) { feedMarks(days, columns, VIDEOS_BEFORE_SHORTS.takeIf { shorts.isNotEmpty() }, new.takeIf { all.isNotEmpty() }) } }
            plan
        }
        val shortsNow by rememberUpdatedState(shorts)
        val marks: (Int) -> List<Injection> = { columns ->
            plans(columns).filter { if (shown.size < all.size || it is FeedMark.Heading) it.at < shown.size else true }.map { mark ->
                when (mark) {
                    is FeedMark.Heading -> Injection(mark.at, "day-${mark.title}", "section") { VelaSectionHeader(mark.title, Modifier.testTag("subs.day")) }
                    is FeedMark.UpToDate -> Injection(mark.at, "seen", "seen") { VelaDividerLabel("You are up to date", Modifier.testTag("subs.upToDate"), AppIcons.check) }
                    is FeedMark.Shorts -> Injection(mark.at, "shorts", "shorts") {
                        VelaShortsShelf("Shorts", shortsNow, { v -> navigator.push(Route.ShortsPlayer(v, following = shortsNow.dropWhile { it.id != v.id }.drop(1), from = ShortsFrom("Subscriptions", ShortsFrom.ROW))) }, tag = "subs.shortsRow")
                    }
                }
            }
        }

        VideoCollection(
            services, navigator, shown, state, testTag = "subs.feed", shortsFrom = ShortsFrom("Subscriptions", ShortsFrom.LIST), marks = marks,
            trailing = { v -> VideoMenu(services, v) },
            onEndReached = if (shown.size < all.size) ({ pageSize += PAGE; store.pageSize = pageSize }) else null,
            scroll = store.scroll, scrollToTopKey = selectedGroup ?: "all",
            header = if (!ownTitle && channels.isEmpty() && !store.syncing) null else ({
                Column(verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
                    if (ownTitle) SubscriptionsTitle(services, refreshing, refresh)
                    if (store.syncing) SyncingNotice()
                    if (channels.isNotEmpty()) {
                        GroupChips(groups, group?.id, ::select, { creatingGroup = true }, { groupMenu = it })
                        if (failures.isNotEmpty() && !nothingLoaded) VelaNotice(
                            "${channelCount(failures.size)} could not be checked", Modifier.testTag("subs.failures"), VelaAction("Try again", enabled = !refreshing, tag = "subs.failures.retry", onClick = refresh),
                        )
                        val faces = remember(channels, unread, members, gone) {
                            channelsWithNewFirst(channels.filter { (members == null || it.channelId in members) && it.channelId !in gone }, unread).map { VelaFace(it.channelId, it.name, it.avatarUrl, it.channelId in unread, if (it.channelId in unread) "New video" else null) }
                        }
                        // Another group starts at its first channel.
                        key(group?.id) {
                            VelaFaces(
                                faces, { navigator.push(Route.Channel(it.id, it.name)) }, onMenu = { f -> channelMenu = channels.firstOrNull { it.channelId == f.id } }, tag = "subs.channelsRow",
                                end = if (group != null) VelaAction("Edit", AppIcons.edit, tag = "subs.group.edit") { editingGroup = group }
                                else VelaAction("All", AppIcons.subscriptions, tag = "subs.channelsRow.all") { navigator.push(Route.ManageSubscriptions) },
                            )
                        }
                    }
                }
            }),
        )
    }
    if (creatingGroup) GroupEditorSheet(services, null, { creatingGroup = false }, onSaved = { select(it.id) })
    editingGroup?.let { g -> GroupEditorSheet(services, g, { editingGroup = null }, onDeleted = { if (selectedGroup == g.id) select(null) }) }
    groupMenu?.let { g -> GroupMenu(services, g, { groupMenu = null }, { editingGroup = g }) { if (selectedGroup == g.id) select(null) } }
    if (bringing) BringChannelsMenu(import) { bringing = false }
    ChannelMenu(services, navigator, channelMenu, { channelMenu = null }, { c -> gone = if (services.subscriptions.isSubscribed(c.channelId)) gone - c.channelId else gone + c.channelId; revision++ })
}

/** The desktop's title line: the page's name, when the channels were last asked, and the button that asks them now. */
@Composable
private fun SubscriptionsTitle(services: AppServices, refreshing: Boolean, onRefresh: () -> Unit) {
    val checkedAt by services.feed.checkedAt.collectAsState()
    var now by remember(checkedAt) { mutableStateOf(services.clock.now()) }
    LaunchedEffect(checkedAt) { while (true) { delay(30_000); now = services.clock.now() } }
    VelaPageTitle("Subscriptions", Modifier.padding(top = VelaTheme.spacing.sm).testTag("subs.title")) {
        val said = if (refreshing) "Checking for new videos" else formatAge(checkedAt, now)?.let { "Checked $it" }
        if (said != null) Text(said, Modifier.testTag("subs.checked"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(contentAlignment = Alignment.Center) {
            VelaRoundButton(AppIcons.refresh, "Refresh (Ctrl+R)", onRefresh, Modifier.testTag("page.refresh"), VelaTheme.styles.target, enabled = !refreshing)
            if (refreshing) LoadingSpinner(Modifier.padding(VelaTheme.spacing.xs).matchParentSize())
        }
    }
}
