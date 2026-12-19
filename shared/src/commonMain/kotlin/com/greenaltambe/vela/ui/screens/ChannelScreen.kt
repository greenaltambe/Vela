@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.nav.holdsClicks
import kotlin.math.roundToInt
import com.greenaltambe.vela.ui.nav.recordsBackdrop
import com.greenaltambe.vela.ui.nav.frostedArea
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.rememberScrollState
import com.greenaltambe.vela.ui.components.colorEmoji
import kotlinx.coroutines.flow.first
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.components.*
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Preserved for backwards compatibility
enum class ChannelTab(val label: String) { HOME("Home"), VIDEOS("Videos"), SHORTS("Shorts"), LIVE("Live"), PLAYLISTS("Playlists"), ABOUT("About") }
enum class ChannelSort(val label: String) { LATEST("Latest"), POPULAR("Popular"), OLDEST("Oldest") }

/**
 * A channel page: one scrolling list holding the header (banner, picture, subscribe), the pinned tab row and the open tab's content, under a small top
 * bar that shows the channel's name once the header has scrolled away. One list means the header can never overlap what is under it. Tabs are the ones
 * YouTube returns; swiping sideways moves between them.
 */
@Composable
fun ChannelScreen(
    services: AppServices,
    navigator: Navigator,
    routeChannelId: String,
    channelName: String,
    modifier: Modifier = Modifier,
    viaVideoId: String = "",
) {
    var resolvedId by remember(routeChannelId, viaVideoId) { mutableStateOf(routeChannelId) }
    val channelId = resolvedId
    val store = LocalChannelStore.current
    val st = remember(channelId) {
        if (channelId.isBlank()) ChannelState(services.clock.now())
        else store?.stateFor(channelId, services.clock.now()) ?: ChannelState(services.clock.now())
    }

    var landing by st::landing
    var subscribed by remember(channelId) { mutableStateOf(services.subscriptions.isSubscribed(channelId)) }
    // A page opened by an @handle learns the channel's real id from the page itself; that is the one stored and sent to the account.
    val realId = st.landing?.header?.id?.takeIf { it.startsWith("UC") }
    val subscriptionId = if (realId == null || channelId.startsWith("UC") || services.subscriptions.isSubscribed(channelId)) channelId else realId
    LaunchedEffect(subscriptionId) { if (subscriptionId.isNotBlank()) subscribed = services.subscriptions.isSubscribed(subscriptionId) }
    val scope = rememberCoroutineScope()
    val shortsOn = services.settings.shortsEnabled()
    val uriHandler = LocalUriHandler.current

    var aboutSheetOpen by remember { mutableStateOf(false) }
    var activePostDetail by remember { mutableStateOf<ChannelPost?>(null) }
    var channelError by remember(channelId) { mutableStateOf<String?>(null) }
    var channelLoading by remember(channelId) { mutableStateOf(false) }

    fun loadLanding() {
        if (channelId.isBlank() || channelLoading) return
        channelLoading = true
        channelError = null
        scope.launch {
            when (val r = services.extractor.channelLanding(channelId)) {
                is ExtractorResult.Success -> {
                    landing = r.value
                    channelError = null
                    // Seed initial tab feed if initial page was returned
                    val firstTab = r.value.tabs.firstOrNull()
                    if (firstTab != null && r.value.initialPage != null) {
                        val feed = st.feedFor(firstTab.kind.name)
                        feed.items = r.value.initialPage!!.items
                        feed.shelves = r.value.initialPage!!.shelves
                        feed.filters = r.value.initialPage!!.filters
                        feed.nextToken = r.value.initialPage!!.nextToken
                        feed.loaded = true
                        feed.state = if (feed.items.isEmpty() && feed.shelves.isEmpty()) ListState.Empty("No items found.") else ListState.Ready
                    }
                }
                is ExtractorResult.Failure -> {
                    // Fallback to legacy channel call if landing fails
                    when (val legacy = services.extractor.channel(channelId)) {
                        is ExtractorResult.Success -> {
                            val fallbackTabs = listOf(
                                com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true),
                                com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.SHORTS, "Shorts"),
                                com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.STREAMS, "Live"),
                                com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.PLAYLISTS, "Playlists"),
                            )
                            val initPage = ChannelTabPage(items = legacy.value.videos.map { ChannelItem.Video(it) }, nextToken = legacy.value.continuation)
                            landing = ChannelLanding(header = legacy.value, tabs = fallbackTabs, initialPage = initPage)
                            channelError = null
                        }
                        is ExtractorResult.Failure -> {
                            channelError = "Channel unavailable: ${legacy.error.message}"
                        }
                    }
                }
            }
            channelLoading = false
        }
    }

    // Resolve channel id if opened via video id
    LaunchedEffect(channelId, viaVideoId) {
        if (channelId.isBlank() && viaVideoId.isNotBlank()) {
            val info = (services.extractor.videoInfo(viaVideoId) as? ExtractorResult.Success)?.value
            if (info != null && info.channelId.isNotBlank()) {
                resolvedId = info.channelId
            } else {
                channelError = "This channel could not be found."
            }
        }
    }

    // Load initial channel landing
    LaunchedEffect(channelId) {
        if (channelId.isBlank()) return@LaunchedEffect
        if (landing == null) {
            loadLanding()
        }
    }

    if (channelError != null && landing == null) {
        Column(modifier.fillMaxSize()) {
            ChannelTopBar(channelName, showTitle = true, onBack = { navigator.back() }, menu = emptyList())
            Column(Modifier.padding(Spacing.md)) { ErrorRow(channelError!!, onRetry = { loadLanding() }) }
        }
        return
    }

    // Build tabs list (show only what server returned, preserving order; fallback only when raw is empty)
    val baseTabs = remember(landing, shortsOn) {
        val raw = landing?.tabs ?: emptyList()
        val list = if (raw.isNotEmpty()) {
            // Keep tabs with non-blank titles; UNKNOWN tabs are displayed and clickable
            raw.filter { it.title.isNotBlank() }
        } else listOf(
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.FEATURED, "Home"),
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true),
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.SHORTS, "Shorts", params = ChannelTabParams.SHORTS),
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.PLAYLISTS, "Playlists", params = ChannelTabParams.PLAYLISTS),
        )
        // Store is a shop window (the About sheet lists the channel's shop link); no source can show it, so it is not offered.
        list.filter { (shortsOn || it.kind != ChannelTabKind.SHORTS) && it.kind != ChannelTabKind.STORE }
    }
    // A channel whose tab list has no Videos tab and whose first tab came back empty (an auto-generated "Topic" channel) still has videos: offer a
    // Videos tab, loaded through the same fallback chain, and open it once. Nothing changes for a channel that has a Videos tab or a filled first tab.
    val firstFeed = baseTabs.firstOrNull()?.let { st.feedFor(it.kind.name) }
    val firstTabEmpty = landing != null && firstFeed != null && firstFeed.items.isEmpty() && firstFeed.shelves.isEmpty() &&
        (firstFeed.state is ListState.Empty || firstFeed.state is ListState.Error)
    val addVideosTab = firstTabEmpty && baseTabs.none { it.kind == ChannelTabKind.VIDEOS }
    val tabs = remember(baseTabs, addVideosTab) {
        if (addVideosTab) baseTabs + listOf(
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.VIDEOS, "Videos"),
            com.greenaltambe.vela.extractor.ChannelTab(ChannelTabKind.PLAYLISTS, "Playlists"),
        ).filter { f -> baseTabs.none { it.kind == f.kind } } else baseTabs
    }
    var fallbackOpened by remember(channelId) { mutableStateOf(false) }
    LaunchedEffect(addVideosTab) {
        if (addVideosTab && !fallbackOpened) { fallbackOpened = true; st.selectedTabIndex = tabs.indexOfFirst { it.kind == ChannelTabKind.VIDEOS }.coerceAtLeast(0) }
    }

    val tabIndex = st.selectedTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val tab = tabs.getOrNull(tabIndex)
    val feed = tab?.let { st.feedFor(it.kind.name) }
    // Watched progress (and downloads, RYD) on the tab's thumbnails, shelves included, as on every other list.
    val tabVideos = remember(feed?.items, feed?.shelves) {
        feed?.let { (it.items + it.shelves.flatMap { s -> s.items }).filterIsInstance<ChannelItem.Video>().map { v -> v.summary } }.orEmpty()
    }
    val tabExtras = rememberCardExtras(services, tabVideos)

    val pageHeader = landing?.header
    val name = pageHeader?.name?.ifBlank { null } ?: channelName
    val channelUrl = "https://www.youtube.com/channel/$channelId"

    val gutter = Spacing.gutter
    val listState = rememberLazyListState(st.listIndex, st.listOffset)
    DisposableEffect(Unit) {
        onDispose {
            st.listIndex = listState.firstVisibleItemIndex
            st.listOffset = listState.firstVisibleItemScrollOffset
        }
    }
    // Choosing another tab: the new tab starts at its top, just under the pinned tab row, not wherever the last one was scrolled to.
    var lastTab by remember { mutableIntStateOf(tabIndex) }
    // Motion between tabs: the new tab's content slides in from the side it lies on and fades up (`enter`, 1 to 0 on a spring), and while a finger swipes
    // the content follows it (`drag`, in pixels). Only the content moves; the header and the pinned tab row stay put.
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    val drag = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(tabIndex) {
        if (lastTab != tabIndex) {
            val direction = if (tabIndex > lastTab) 1f else -1f
            lastTab = tabIndex
            launch {
                enter.snapTo(direction)
                enter.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
            }
            if (listState.firstVisibleItemIndex > 1) listState.scrollToItem(1)
        }
    }
    val tabMotion = Modifier.graphicsLayer {
        translationX = enter.value * size.width * 0.18f + drag.value
        alpha = (1f - kotlin.math.abs(enter.value) * 0.75f - kotlin.math.abs(drag.value) / (size.width.coerceAtLeast(1f) * 1.5f)).coerceIn(0.2f, 1f)
    }
    val titleVisible by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    LaunchedEffect(tab?.kind, channelId, landing != null) {
        if (tab != null && feed != null && landing != null && !feed.loaded) loadTab(scope, services, channelId, tab, feed, st.searchQuery, more = false)
    }

    // Refresh (pull down, or the corner button / Ctrl+R on desktop): the header and tab list are read again and the open tab reloads with ITS selected sort/filter;
    // the other tabs reload with theirs when they are next opened. Filters are kept in the feeds, so nothing is reset.
    var refreshing by remember(channelId) { mutableStateOf(false) }
    fun refresh() {
        if (refreshing || channelId.isBlank() || landing == null) return
        refreshing = true
        scope.launch {
            (services.extractor.channelLanding(channelId) as? ExtractorResult.Success)?.let { landing = it.value }
            tabs.forEach { t -> if (t.kind != tab?.kind) st.feedFor(t.kind.name).loaded = false }
            if (tab != null && feed != null) {
                loadTab(scope, services, channelId, tab, feed, st.searchQuery, more = false)
                androidx.compose.runtime.snapshotFlow { feed.loading }.first { !it }
            }
            refreshing = false
        }
    }
    val tabsAutoHide = remember(services.settings.revision.value) { services.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.hideChannelTabsOnScroll) }
    val scrollChrome = com.greenaltambe.vela.ui.nav.LocalScrollChrome.current
    // With translucent bars the page runs under the top bar, and a pinned tab row joins it there, both blurring the page as one surface (as Home's chips do).
    val settingsNow by services.settings.revision.collectAsState()
    val frosted = remember(settingsNow) { services.settings.resolve(com.greenaltambe.vela.core.settings.LookSettings.translucentNavBar) }
    val blurOk = remember { com.greenaltambe.vela.ui.platform.backdropBlurSupported() }
    val backdrop = com.greenaltambe.vela.ui.nav.rememberBarBackdrop()
    var barHeight by remember { mutableStateOf(64.dp) }
    var tabsHeight by remember { mutableStateOf(48.dp) }
    val density = LocalDensity.current
    // The tab row has reached the top of the room under the bar (or has scrolled past it).
    val tabsPinned by remember(listState) { derivedStateOf { listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "tabs" }?.let { it.offset <= 0 } ?: (listState.firstVisibleItemIndex >= 1) } }
    // Only while the tab row is pinned (the header has scrolled away): then it slides up under the top bar and comes back on a scroll up.
    val tabsAway by androidx.compose.animation.core.animateFloatAsState(
        if (tabsAutoHide && scrollChrome?.hidden == true && (if (frosted) tabsPinned else listState.firstVisibleItemIndex >= 1)) 1f else 0f,
        androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow), label = "channelTabsAway",
    )

    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    var blocked by remember(channelId) { mutableStateOf(services.blocklist.isBlocked(channelId)) }
    var groupPicker by remember { mutableStateOf(false) }
    val menu = remember(channelUrl, name, share, blocked, subscribed) {
        buildList {
            add(PageAction("About", "channel.menu.about") { aboutSheetOpen = true })
            if (share != null) add(PageAction("Share", "channel.menu.share") { share(name, channelUrl) })
            add(PageAction("Open in browser", "channel.menu.browser") { uriHandler.openUri(channelUrl) })
            if (subscribed && channelId.isNotBlank()) add(PageAction("Add to group", "channel.menu.group") { groupPicker = true })
            // Blocking hides this channel's videos everywhere (Home, Search, Subscriptions, Related); the page itself stays open so it can be unblocked.
            if (channelId.isNotBlank()) add(
                if (blocked) PageAction("Unblock channel", "channel.menu.unblock") { services.blocklist.unblockChannel(channelId); blocked = false; toasts.show("$name is unblocked") }
                else PageAction("Block channel", "channel.menu.block") { services.blocklist.blockChannel(channelId, name); blocked = true; toasts.show("$name is blocked. Its videos are hidden.") { services.blocklist.unblockChannel(channelId); blocked = false } },
            )
        }
    }

    // [clear]: on the frosted strip, which paints its own background and edge line. The tabs are the chips Home and Explore use.
    val tabRow: @Composable (Boolean, Modifier) -> Unit = { clear, place ->
        com.greenaltambe.vela.ui.components.ChipRow(
            place.fillMaxWidth().onSizeChanged { tabsHeight = with(density) { it.height.toDp() } }.testTag("channel.tabs")
                .background(if (clear) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background).padding(vertical = Spacing.xs),
            bleed = false,
        ) {
            items(tabs.size) { index ->
                val t = tabs[index]
                com.greenaltambe.vela.ui.designsystem.VelaChip(t.title, index == tabIndex, { st.selectedTabIndex = index }, Modifier.testTag("channel.tab.${t.kind.name.lowercase()}"))
            }
        }
    }
    // How often the channel posts, from the upload dates of every video this page has loaded (no request of its own).
    val rhythm = run {
        val seen = HashMap<String, Long>()
        tabs.forEach { t -> st.feedFor(t.kind.name).let { f -> (f.items + f.shelves.flatMap { it.items }).forEach { i -> if (i is ChannelItem.Video) i.summary.uploadedAt?.let { d -> seen[i.summary.id] = d.toEpochMilliseconds() } } } }
        channelRhythm(seen.values.toList(), services.clock.now().toEpochMilliseconds())
    }
    val changeSubscription = rememberSubscriptionChange(services)
    val barSubscribe: (() -> Unit)? = if (channelId.isBlank()) null else ({ changeSubscription(subscriptionId, name, pageHeader?.avatarUrl, !subscribed) { subscribed = it } })
    val pageList: @Composable (Modifier) -> Unit = { place ->
        val wide = com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT
        RefreshBox(isRefreshing = refreshing, onRefresh = ::refresh, modifier = place) {
        Row(Modifier.fillMaxSize()) {
        if (wide) ChannelIdentityColumn(
            services, subscriptionId, name, pageHeader, subscribed, { subscribed = it }, { aboutSheetOpen = true }, rhythm, Modifier.width(300.dp).fillMaxHeight(),
        )
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().testTag("channel.pager"), contentAlignment = Alignment.TopCenter) {
            // The videos are Home's rows on a phone and Home's grid on a wide window; the grid's columns come from the width the list really has.
            val listWidth = minOf(maxWidth, com.greenaltambe.vela.ui.layout.LocalCardSizing.current.channelMax(Spacing.gutter)) - Spacing.gutter * 2
            val grid = if (com.greenaltambe.vela.ui.layout.LocalWindowSize.current == com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT) null else com.greenaltambe.vela.ui.designsystem.videoColumns(listWidth)
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = com.greenaltambe.vela.ui.layout.LocalCardSizing.current.channelMax(Spacing.gutter)).fillMaxSize().testTag("channel.list")
                    .pointerInput(tabs.size, tabIndex) {
                        // A swipe sideways moves to the next / previous tab. Rows that scroll sideways (shelves) consume their own drags first.
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = {
                                val next = when {
                                    dx < -140f && tabIndex < tabs.size - 1 -> tabIndex + 1
                                    dx > 140f && tabIndex > 0 -> tabIndex - 1
                                    else -> tabIndex
                                }
                                if (next != tabIndex) { st.selectedTabIndex = next; scope.launch { drag.snapTo(0f) } }
                                else scope.launch { drag.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f)) }
                            },
                            onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            onHorizontalDrag = { _, d ->
                                dx += d
                                // At the first or last tab the content only gives a little (there is nowhere to go).
                                val atEdge = (dx > 0 && tabIndex == 0) || (dx < 0 && tabIndex == tabs.size - 1)
                                scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { drag.snapTo(if (atEdge) dx * 0.2f else dx * 0.6f) }
                            },
                        )
                    },
                contentPadding = com.greenaltambe.vela.ui.nav.barPadding(PaddingValues(bottom = 96.dp)),
            ) {
                if (!wide) item(key = "header", contentType = "header") {
                    ChannelHeader(
                        services = services, channelId = subscriptionId, name = name, page = pageHeader,
                        subscribed = subscribed, onSubscribedChange = { subscribed = it }, onOpenAbout = { aboutSheetOpen = true }, rhythm = rhythm,
                    )
                }
                if (tabs.isNotEmpty()) {
                    if (!frosted) stickyHeader(key = "tabs", contentType = "tabs") {
                        tabRow(false, Modifier.graphicsLayer { translationY = -tabsAway * size.height })
                    }
                    // A pinned row of its own would stick to the very top, behind the bar: here the row scrolls up to the bar and is then shown with it.
                    else item(key = "tabs", contentType = "tabs") {
                        if (tabsPinned) Spacer(Modifier.height(tabsHeight)) else tabRow(false, Modifier)
                    }
                    if (landing == null) {
                        // Until the landing arrives the tab list is only a placeholder (loading those tabs could hit ones this channel does not have).
                        items(3) { SkeletonCard(vertical = true, fullBleed = com.greenaltambe.vela.ui.layout.LocalWindowSize.current == com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT, modifier = Modifier.padding(horizontal = Spacing.gutter, vertical = Spacing.sm)) }
                    } else if (tab != null && feed != null) {
                        channelTabItems(
                            services = services, navigator = navigator, tab = tab, feed = feed, extras = tabExtras,
                            searchQuery = st.searchQuery, onSearchQueryChange = { st.searchQuery = it },
                            onLoad = { more, filter -> loadTab(scope, services, channelId, tab, feed, st.searchQuery, more, filter) },
                            onOpenPostDetail = { activePostDetail = it }, gutter = gutter,
                            channelUrl = channelUrl, ownerId = channelId, ownerName = name, onOpenUrl = { uriHandler.openUri(it) },
                            motion = tabMotion, columns = grid?.count ?: 1, columnGap = grid?.gap ?: 0.dp,
                        )
                    }
                }
            }
        }
        }
        }
    }

    if (!frosted) Column(modifier.fillMaxSize()) {
        ChannelTopBar(name, showTitle = titleVisible, onBack = { navigator.back() }, menu = menu, subscribed = subscribed, onSubscribe = barSubscribe)
        pageList(Modifier.weight(1f).fillMaxWidth())
    } else Box(modifier.fillMaxSize()) {
        // The list, and the pull-to-refresh sign, leave the bar its room.
        CompositionLocalProvider(com.greenaltambe.vela.ui.nav.LocalTopBarInset provides barHeight) {
            pageList(Modifier.fillMaxSize().then(if (blurOk) Modifier.recordsBackdrop(backdrop) else Modifier))
        }
        val cs = MaterialTheme.colorScheme
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().frostedArea(if (blurOk) backdrop else null, cs.surface, edge = cs.outlineVariant.copy(alpha = 0.6f), edgeAtBottom = true).testTag("channel.top").holdsClicks()) {
            Box(Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } }) {
                ChannelTopBar(name, showTitle = titleVisible || tabsPinned, onBack = { navigator.back() }, menu = menu, translucent = true, subscribed = subscribed, onSubscribe = barSubscribe)
            }
            // Hiding on scroll takes its height away too, so the blurred strip shrinks to the bar.
            if (tabsPinned && tabs.isNotEmpty()) Box(Modifier.clipToBounds().layout { measurable, constraints ->
                val row = measurable.measure(constraints)
                val height = (row.height * (1f - tabsAway)).roundToInt().coerceAtLeast(0)
                layout(row.width, height) { row.place(0, height - row.height) }
            }) { tabRow(true, Modifier) }
        }
    }

    if (groupPicker) GroupPickerSheet(services, channelId, name) { groupPicker = false }

    // Full About Bottom Sheet
    if (aboutSheetOpen) {
        com.greenaltambe.vela.ui.components.VelaSheet({ aboutSheetOpen = false }, Modifier.testTag("channel.aboutSheet")) {
            InAppLinks(onOpened = { aboutSheetOpen = false }) {
                val links = LocalUriHandler.current
                ChannelAboutContent(
                    services = services,
                    channelId = channelId,
                    aboutToken = landing?.aboutToken,
                    initialAbout = st.about,
                    onAboutLoaded = { st.about = it },
                    onOpenLink = { url -> links.openUri(url) }
                )
            }
        }
    }

    // Post Detail Sheet with comments
    activePostDetail?.let { post ->
        com.greenaltambe.vela.ui.components.VelaSheet({ activePostDetail = null }, Modifier.testTag("channel.postDetailSheet")) {
            InAppLinks(onOpened = { activePostDetail = null }) { PostDetailContent(services, navigator, post, onDismiss = { activePostDetail = null }) }
        }
    }
}

/** The small bar over the page: back, the name (only once the header with the big name has scrolled away), and the page menu. */
@Composable
private fun ChannelTopBar(name: String, showTitle: Boolean, onBack: () -> Unit, menu: List<PageAction>, translucent: Boolean = false, subscribed: Boolean = false, onSubscribe: (() -> Unit)? = null) {
    val fill = if (translucent) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background
    TopAppBar(
        title = { AnimatedVisibility(showTitle, enter = fadeIn(), exit = fadeOut()) { Text(name.colorEmoji(), maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        navigationIcon = { IconButton(onClick = onBack, modifier = Modifier.testTag("nav.back")) { Icon(AppIcons.back, "Back") } },
        actions = {
            // Once the header has scrolled away its Subscribe goes with it, so the bar keeps one.
            if (onSubscribe != null) AnimatedVisibility(showTitle, enter = fadeIn(), exit = fadeOut()) {
                SubscribeButton(subscribed, onSubscribe, Modifier.heightIn(min = 40.dp).testTag("channel.subscribe.bar"))
            }
            if (menu.isNotEmpty()) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.testTag("channel.menu")) { Icon(AppIcons.more, "More options") }
                    DropdownMenu(open, { open = false }) {
                        menu.forEach { a -> DropdownMenuItem(text = { Text(a.label, maxLines = 1) }, onClick = { open = false; a.onClick() }, modifier = Modifier.testTag(a.tag)) }
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = fill, scrolledContainerColor = fill),
        modifier = Modifier.testTag("topbar"),
    )
}

/** Banner, picture, name, subscribe / bell, auto-download and the description teaser: the first item of the list. */
@Composable
private fun ChannelHeader(
    services: AppServices,
    channelId: String,
    name: String,
    page: ChannelPage?,
    subscribed: Boolean,
    onSubscribedChange: (Boolean) -> Unit,
    onOpenAbout: () -> Unit,
    rhythm: ChannelRhythm? = null,
) {
    val tint = channelTint(channelId)
    val avatarShape = CircleShape
    val changeSubscription = rememberSubscriptionChange(services)
    // A wide window has no header here: its identity is the column beside the tabs ([ChannelIdentityColumn]).
    // A soft wash of the channel's colour behind the header only; text and buttons keep the app's own colours.
    Column(
        Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), androidx.compose.ui.graphics.Color.Transparent))).padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        page?.bannerUrl?.let { banner ->
            AsyncImage(banner, null, Modifier.fillMaxWidth().aspectRatio(16f / 5f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("channel.banner"), contentScale = ContentScale.Crop)
        }
        // The picture, then the name, the count and the Subscribe button (and the bell once subscribed) in one block: the header is one row shorter,
        // so the tabs and the first videos start higher on a phone.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Avatar(name, size = 72.dp, url = page?.avatarUrl, shape = avatarShape)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(name.colorEmoji(), style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("channel.name"))
                page?.handle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("channel.handle")) }
                val stats = listOfNotNull(
                    formatCount(page?.subscriberCount)?.let { "$it subscribers" },
                    page?.videoCount?.let { n -> formatCount(n)?.let { "$it ${if (n == 1L) "video" else "videos"}" } },
                ).joinToString(" \u2022 ")
                if (stats.isNotEmpty()) Text(stats, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("channel.stats"))
            }
        }

        // Short description snippet that opens the About sheet
        page?.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onOpenAbout).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("channel.aboutTrigger"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(desc, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("  More", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        // The wide Subscribe button, as on YouTube: the full width under the description, the bell beside it once subscribed.
        Row(Modifier.fillMaxWidth().animateContentSize(), horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween), verticalAlignment = Alignment.CenterVertically) {
            SubscribeButton(
                subscribed, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("channel.subscribe"),
                position = if (subscribed) ActionPosition.LEADING else ActionPosition.ALONE,
                onClick = {
                    changeSubscription(channelId, name, page?.avatarUrl, !subscribed, onSubscribedChange)
                },
            )
            AnimatedVisibility(subscribed, enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f)) + fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f), exit = androidx.compose.animation.shrinkHorizontally() + fadeOut()) { ChannelBell(services, channelId) }
        }

        AutoDownloadRow(services, channelId, name, subscribed)
        if (rhythm != null) ChannelRhythmCard(rhythm, tint)
    }
}

@Composable
private fun AutoDownloadRow(services: AppServices, channelId: String, name: String, subscribed: Boolean) {
    // Appears with the Subscribe button's own change: it grows open and fades in on a spring (and closes the same way) instead of popping in.
        AnimatedVisibility(
            subscribed && services.downloads != null,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f)) + fadeIn(),
            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.spring(stiffness = 500f)) + fadeOut(),
        ) {
            var auto by remember(channelId) { mutableStateOf(services.autoDownloadRules.ruleFor(channelId)?.enabled == true) }
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = Spacing.md, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text("Download new videos automatically", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                Switch(auto, {
                    auto = it
                    if (it) services.autoDownloadRules.upsert(com.greenaltambe.vela.downloads.AutoDownloadRule(channelId, name, sinceMs = services.clock.now().toEpochMilliseconds()))
                    else services.autoDownloadRules.ruleFor(channelId)?.let { r -> services.autoDownloadRules.upsert(r.copy(enabled = false)) }
                }, modifier = Modifier.testTag("channel.autoDownload"))
            }
        }

}

/**
 * The channel's identity for a wide window (desktop, large tablet): a column on the left that does not scroll away with the tabs. The banner, the picture,
 * the name and the numbers, the description, Subscribe with its bell, and how often the channel posts, on a wash of the channel's colour.
 */
@Composable
private fun ChannelIdentityColumn(
    services: AppServices, channelId: String, name: String, page: ChannelPage?, subscribed: Boolean, onSubscribedChange: (Boolean) -> Unit, onOpenAbout: () -> Unit,
    rhythm: ChannelRhythm?, modifier: Modifier = Modifier,
) {
    val changeSubscription = rememberSubscriptionChange(services)
    val tint = channelTint(channelId)
    Column(
        modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), androidx.compose.ui.graphics.Color.Transparent), endY = 900f))
            .verticalScroll(rememberScrollState()).padding(com.greenaltambe.vela.ui.nav.barPadding(PaddingValues(horizontal = Spacing.gutter, vertical = Spacing.md))).testTag("channel.identity"),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        page?.bannerUrl?.let { banner ->
            AsyncImage(banner, null, Modifier.fillMaxWidth().aspectRatio(16f / 5f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("channel.banner"), contentScale = ContentScale.Crop)
        }
        Avatar(name, size = 112.dp, url = page?.avatarUrl, shape = CircleShape)
        Text(name.colorEmoji(), style = MaterialTheme.typography.headlineSmall, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("channel.name"))
        page?.handle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("channel.handle")) }
        val stats = listOfNotNull(
            formatCount(page?.subscriberCount)?.let { "$it subscribers" },
            page?.videoCount?.let { n -> formatCount(n)?.let { "$it ${if (n == 1L) "video" else "videos"}" } },
        ).joinToString(" \u2022 ")
        if (stats.isNotEmpty()) Text(stats, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("channel.stats"))
        page?.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Column(Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onOpenAbout).testTag("channel.aboutTrigger")) {
                Text(desc, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("More", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(Modifier.animateContentSize(), horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween), verticalAlignment = Alignment.CenterVertically) {
            SubscribeButton(
                subscribed, modifier = Modifier.heightIn(min = 48.dp).testTag("channel.subscribe"),
                position = if (subscribed) ActionPosition.LEADING else ActionPosition.ALONE,
                onClick = { changeSubscription(channelId, name, page?.avatarUrl, !subscribed, onSubscribedChange) },
            )
            AnimatedVisibility(subscribed, enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f)) + fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.6f), exit = androidx.compose.animation.shrinkHorizontally() + fadeOut()) { ChannelBell(services, channelId) }
        }
        AutoDownloadRow(services, channelId, name, subscribed)
        if (rhythm != null) ChannelRhythmCard(rhythm, tint, stacked = true)
    }
}

/** Loads a tab's first page or the next one into [feed] (an expired continuation restarts at page one and shows the "Refreshed" notice). */
private fun loadTab(
    scope: CoroutineScope,
    services: AppServices,
    channelId: String,
    tab: com.greenaltambe.vela.extractor.ChannelTab,
    feed: ChannelTabFeed,
    searchQuery: String,
    more: Boolean,
    filterOption: ChannelFilterOption? = feed.selectedFilter,
) {
    if (feed.loading) return
    feed.loading = true
    if (!more) feed.state = ListState.Loading
    if (!more && tab.kind == ChannelTabKind.SEARCH) feed.lastQuery = searchQuery
    scope.launch {
        val res = if (more) {
            services.extractor.channelTab(channelId, tab, filterOption, feed.nextToken)
        } else if (tab.kind == ChannelTabKind.SEARCH) {
            if (searchQuery.isNotBlank()) services.extractor.channelSearch(channelId, searchQuery)
            else ExtractorResult.Success(ChannelTabPage())
        } else {
            services.extractor.channelTab(channelId, tab, filterOption)
        }
        when (res) {
            is ExtractorResult.Success -> {
                var page = res.value
                // The tab call answered with nothing: ask the older per-kind call too (the fallback tiers serve it), because one source seeing an empty
                // page is not proof the channel has nothing (an auto-generated Topic channel shows no tabs natively but has videos and playlists).
                if (!more && page.items.isEmpty() && page.shelves.isEmpty()) legacyTabPage(services, channelId, tab.kind)?.takeIf { it.items.isNotEmpty() }?.let { page = it }
                feed.items = if (more) (feed.items + page.items) else page.items
                feed.shelves = if (more) (feed.shelves + page.shelves) else page.shelves
                if (page.filters.isNotEmpty()) feed.filters = page.filters
                feed.nextToken = page.nextToken
                feed.loaded = true
                feed.unsupported = false
                feed.state = if (feed.items.isEmpty() && feed.shelves.isEmpty()) ListState.Empty(tabEmptyMessage(tab.kind)) else ListState.Ready
            }
            is ExtractorResult.Failure -> {
                if (more && (res.error is ExtractorError.TokenExpired || res.error is ExtractorError.TokenNotMine)) {
                    feed.refreshedNotice = true
                    feed.loading = false
                    loadTab(scope, services, channelId, tab, feed, searchQuery, more = false, filterOption = filterOption)
                    return@launch
                }
                if (feed.items.isEmpty() && feed.shelves.isEmpty() && isTabUnsupported(tab.kind, res.error)) {
                    feed.unsupported = true
                    feed.state = ListState.Empty("Vela can't show this tab yet.")
                } else if (feed.items.isEmpty() && feed.shelves.isEmpty()) {
                    feed.state = ListState.Error("Could not load: ${res.error.message}") { loadTab(scope, services, channelId, tab, feed, searchQuery, false, filterOption) }
                }
            }
        }
        feed.loading = false
    }
}

/** The older per-kind channel calls as a second source for [kind]; null for kinds that have none. A failure counts as "nothing". */
private suspend fun legacyTabPage(services: AppServices, channelId: String, kind: ChannelTabKind): ChannelTabPage? = when (kind) {
    ChannelTabKind.VIDEOS -> (services.extractor.channelVideos(channelId) as? ExtractorResult.Success)?.value?.let { p -> ChannelTabPage(items = p.items.map { ChannelItem.Video(it) }, nextToken = p.continuation) }
    ChannelTabKind.SHORTS -> (services.extractor.channelShorts(channelId) as? ExtractorResult.Success)?.value?.let { p -> ChannelTabPage(items = p.items.map { ChannelItem.Video(it) }, nextToken = p.continuation) }
    ChannelTabKind.STREAMS -> (services.extractor.channelLive(channelId) as? ExtractorResult.Success)?.value?.let { p -> ChannelTabPage(items = p.items.map { ChannelItem.Video(it) }, nextToken = p.continuation) }
    ChannelTabKind.PLAYLISTS -> (services.extractor.channelPlaylists(channelId) as? ExtractorResult.Success)?.value?.let { p -> ChannelTabPage(items = p.items.map { ChannelItem.Playlist(it) }, nextToken = p.continuation) }
    else -> null
}

/**
 * True when the answer means "no source can serve this tab" (every tier said so), as opposed to a network or server problem, where a Retry makes sense.
 * An extractor that cannot do something answers `not supported`; the NewPipe fallback says a tab is "not available on fallback".
 */
internal fun isTabUnsupported(kind: ChannelTabKind, e: ExtractorError): Boolean =
    (e is ExtractorError.Unplayable && e.message == NOT_SUPPORTED) ||
        (e is ExtractorError.TierUnavailable && e.message.contains("not available on fallback")) ||
        (e is ExtractorError.ParseFailure && kind in setOf(ChannelTabKind.PODCASTS, ChannelTabKind.RELEASES, ChannelTabKind.SHOWS, ChannelTabKind.UNKNOWN))

/** The open tab's rows as list items: notices, sort chips, search box, states, shelves, items and the paging footer. */
private fun LazyListScope.channelTabItems(
    services: AppServices,
    navigator: Navigator,
    tab: com.greenaltambe.vela.extractor.ChannelTab,
    feed: ChannelTabFeed,
    extras: (VideoSummary) -> com.greenaltambe.vela.ui.components.CardExtras,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onLoad: (more: Boolean, filter: ChannelFilterOption?) -> Unit,
    onOpenPostDetail: (ChannelPost) -> Unit,
    gutter: androidx.compose.ui.unit.Dp,
    channelUrl: String,
    ownerId: String,
    ownerName: String,
    onOpenUrl: (String) -> Unit,
    /** The slide-and-fade of a tab change; every row of the tab carries it. */
    motion: Modifier,
    /** The video grid: one column is Home's phone rows, more is Home's cards side by side. */
    columns: Int = 1,
    columnGap: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val side = motion.padding(horizontal = gutter)
    // Refreshed Notice banner when continuation expired and feed reloaded from page 1
    if (feed.refreshedNotice) {
        item(key = "refreshed") {
            Row(
                modifier = side.padding(top = Spacing.sm).fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(start = Spacing.md).testTag("channel.refreshedNotice"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Refreshed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                IconButton(onClick = { feed.refreshedNotice = false }) { Icon(AppIcons.close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        }
    }
    // Sort & filter controls
    if (feed.filters.isNotEmpty()) {
        item(key = "filters") {
            Box(motion.padding(top = Spacing.sm)) {
                SortAndFilterBar(
                    groups = feed.filters, selectedOption = feed.selectedFilter,
                    onSelect = { option ->
                        feed.selectedFilter = option
                        onLoad(false, option)
                    },
                )
            }
        }
    }
    // In-channel search input on the SEARCH tab
    if (tab.kind == ChannelTabKind.SEARCH) {
        item(key = "search") {
            VelaSearchField(searchQuery, onSearchQueryChange, { onLoad(false, null) }, side.fillMaxWidth().padding(vertical = Spacing.sm), placeholder = "Search this channel", tag = "channel.search")
        }
    }
    // Loading skeleton / error / empty
    if (feed.state == ListState.Loading && feed.items.isEmpty() && feed.shelves.isEmpty()) {
        items(4) { SkeletonCard(vertical = true, fullBleed = false, modifier = side.padding(vertical = Spacing.sm)) }
    }
    if (feed.state is ListState.Error && feed.items.isEmpty() && feed.shelves.isEmpty()) {
        item(key = "error") { val err = feed.state as ListState.Error; Box(side.padding(top = Spacing.md)) { ErrorRow(err.message, err.onRetry) } }
    }
    if (feed.state is ListState.Empty && feed.items.isEmpty() && feed.shelves.isEmpty()) {
        item(key = "empty") {
            val emp = feed.state as ListState.Empty
            val beforeSearch = tab.kind == ChannelTabKind.SEARCH && feed.lastQuery.isNullOrBlank()
            val message = when {
                beforeSearch -> "Search this channel's videos, playlists and posts."
                tab.kind == ChannelTabKind.SEARCH -> "No results for \u201C${feed.lastQuery}\u201D."
                else -> emp.message
            }
            // An empty Home or Videos page (or a tab no source can show) may be a miss on our side: the browser is the way out.
            val toBrowser = tab.kind != ChannelTabKind.SEARCH && (feed.unsupported || tab.kind == ChannelTabKind.FEATURED || tab.kind == ChannelTabKind.VIDEOS)
            val tabUrl = tab.endpointUrl?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("http")) it else "https://www.youtube.com$it" } ?: channelUrl
            EmptyState(message, modifier = motion, actionLabel = if (toBrowser) "Open in browser" else null, onAction = if (toBrowser) ({ onOpenUrl(tabUrl) }) else null)
        }
    }
    // A short or empty tab keeps the pinned tab row where it was (otherwise the page jumps back up to the header).
    if (feed.items.isEmpty() && feed.shelves.isEmpty()) item(key = "filler") { Spacer(Modifier.fillParentMaxHeight(0.6f)) }

    // Shelves (Featured / Home)
    feed.shelves.forEachIndexed { si, shelf ->
        val isShortsShelf = shelf.title.contains("Short", ignoreCase = true) ||
            (shelf.items.isNotEmpty() && shelf.items.all { it is ChannelItem.Video && it.summary.isShort })
        item(key = "shelf-$si-title") { Box(side.padding(top = Spacing.md)) { SectionHeader(shelf.title) } }
        item(key = "shelf-$si-row") {
            HScrollRow(motion, contentPadding = PaddingValues(horizontal = gutter)) {
                items(shelf.items) { item ->
                    if (isShortsShelf && item is ChannelItem.Video) {
                        Box(Modifier.width(com.greenaltambe.vela.ui.layout.LocalCardSizing.current.shortCard).padding(end = Spacing.sm)) { ShortCard(video = item.summary, onClick = { openShort(navigator, shelf.items.filterIsInstance<ChannelItem.Video>().map { it.summary }, item.summary.id, ownerId, ownerName) }) }
                    } else {
                        Box(Modifier.width(com.greenaltambe.vela.ui.layout.LocalCardSizing.current.shelfCard).padding(end = Spacing.sm)) { ChannelItemCard(services, navigator, item, onOpenPostDetail, ownerId, inHorizontalShelf = item is ChannelItem.Post, inShelf = true, extras = extras) }
                    }
                }
            }
        }
    }

    // Top-level items
    if (tab.kind == ChannelTabKind.SHORTS) {
        val chunked = feed.items.filterIsInstance<ChannelItem.Video>().chunked(2)
        items(chunked.size, key = { "shorts-$it" }) { i ->
            Row(side.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                for (item in chunked[i]) Box(Modifier.weight(1f)) { ShortCard(video = item.summary, onClick = { openShort(navigator, feed.items.filterIsInstance<ChannelItem.Video>().map { it.summary }, item.summary.id, ownerId, ownerName) }) }
                if (chunked[i].size < 2) Spacer(Modifier.weight(1f))
            }
        }
    } else {
        val rows = channelRows(feed.items, columns)
        items(rows.size) { i ->
            when (val r = rows[i]) {
                is ChannelRow.Videos -> Row(side.fillMaxWidth().padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(columnGap)) {
                    r.videos.forEach { v ->
                        val menu: @Composable () -> Unit = { VideoMenu(services, v) }
                        val open = { navigator.push(Route.Video(v)) }
                        // On a channel's own page every video is by that channel, so only a video by someone else names its channel.
                        val channel: (() -> Unit)? = if (v.channelId.isNotBlank() && v.channelId != ownerId) ({ navigator.push(Route.Channel(v.channelId, v.channelName, "")) }) else null
                        Box(Modifier.weight(1f)) {
                            if (columns > 1) com.greenaltambe.vela.ui.designsystem.VelaVideoCard(v, open, Modifier, extras(v), channel, menu = menu)
                            else com.greenaltambe.vela.ui.designsystem.VelaVideoRow(v, open, Modifier, extras(v), channel, menu = menu)
                        }
                    }
                    repeat(columns - r.videos.size) { Spacer(Modifier.weight(1f)) }
                }
                is ChannelRow.Other -> Box(side.padding(top = Spacing.sm)) { ChannelItemCard(services, navigator, r.item, onOpenPostDetail, ownerId, extras = extras) }
            }
        }
    }

    // Paging footer: loads by itself when it scrolls into view (once, unless the page was just refreshed); the button is the manual way
    if (feed.nextToken != null) {
        item(key = "more") {
            if (!feed.refreshedNotice) LaunchedEffect(feed.nextToken, feed.items.size) { if (!feed.loading && feed.state == ListState.Ready) onLoad(true, feed.selectedFilter) }
            Box(motion.fillMaxWidth().padding(Spacing.sm), contentAlignment = Alignment.Center) {
                if (feed.loading) LoadingSpinner(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                else TextButton(onClick = { onLoad(true, feed.selectedFilter) }, modifier = Modifier.testTag("channel.loadMore")) { Text("Load more") }
            }
        }
    }
}

/**
 * Opens a Short from a channel's list. In the Shorts player it plays the Shorts that follow it in that list, in order (then the rest of the channel's Shorts,
 * then others); a Short is never swapped for an unrelated one from elsewhere. With the Shorts player off, it opens as an ordinary video.
 */
private fun openShort(navigator: Navigator, list: List<VideoSummary>, id: String, channelId: String, name: String) {
    val i = list.indexOfFirst { it.id == id }.coerceAtLeast(0)
    val own = list.map { if (it.channelId.isBlank() && channelId.isNotBlank()) it.copy(channelId = channelId, channelName = it.channelName.ifBlank { name }, isShort = true) else it.copy(isShort = true) }
    val v = own.getOrNull(i) ?: return
    if (navigator.shortsInPlayer) navigator.push(Route.ShortsPlayer(v, following = own.drop(i + 1), stayOnChannel = true, from = com.greenaltambe.vela.ui.nav.ShortsFrom(name.ifBlank { v.channelName }.ifBlank { "Channel" }, com.greenaltambe.vela.ui.nav.ShortsFrom.CHANNEL))) else navigator.push(Route.Video(v))
}

/** A row of the channel's list: up to a grid row of videos, drawn with Home's cards, or one other item (a playlist, a post). */
private sealed interface ChannelRow {
    class Videos(val videos: List<VideoSummary>) : ChannelRow
    class Other(val item: ChannelItem) : ChannelRow
}

/** [items] as rows: neighbouring videos share a row of [columns], and anything else stands alone. */
private fun channelRows(items: List<ChannelItem>, columns: Int): List<ChannelRow> {
    val rows = ArrayList<ChannelRow>()
    var run = ArrayList<VideoSummary>()
    fun flush() { run.chunked(columns.coerceAtLeast(1)).forEach { rows += ChannelRow.Videos(it) }; run = ArrayList() }
    for (item in items) if (item is ChannelItem.Video) run += item.summary else { flush(); rows += ChannelRow.Other(item) }
    flush()
    return rows
}

/** Renders a single channel item according to its kind (Video, Playlist/Course, Post). */
@Composable
private fun ChannelItemCard(
    services: AppServices,
    navigator: Navigator,
    item: ChannelItem,
    onOpenPostDetail: (ChannelPost) -> Unit,
    ownerId: String,
    inHorizontalShelf: Boolean = false,
    inShelf: Boolean = false,
    extras: (VideoSummary) -> com.greenaltambe.vela.ui.components.CardExtras = { com.greenaltambe.vela.ui.components.CardExtras() },
) {
    when (item) {
        is ChannelItem.Video -> {
            val inset = with(androidx.compose.ui.platform.LocalDensity.current) { Spacing.xs.roundToPx() }
            VideoCard(
                video = item.summary,
                onClick = { navigator.push(Route.Video(item.summary)) },
                extras = extras(item.summary),
                showChannelAvatar = false,
                // On the channel's own page the name under every title is noise; a video by another channel (a collab shelf) keeps it.
                showChannelName = item.summary.channelId.isNotBlank() && item.summary.channelId != ownerId,
                // As on YouTube's own channel page: a list of rows (picture left, title and numbers right, the three-dot menu at the end); shelves keep tall cards.
                style = if (inShelf) VideoCardStyle.VERTICAL else VideoCardStyle.HORIZONTAL,
                // The card pads its row by Spacing.xs and the menu button has 14 dp of room around its dots, so on the page's gutters the picture sat 4 dp in on the left and the
                // dots 18 dp in on the right. Pull the row out by the first (left only) and the dots by the second, so both edges line up with the gutter.
                modifier = if (inShelf) Modifier else Modifier.layout { m: androidx.compose.ui.layout.Measurable, c: androidx.compose.ui.unit.Constraints ->
                    val w = c.maxWidth + inset
                    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
                    layout(c.maxWidth, p.height) { p.place(-inset, 0) }
                },
                trailing = { VideoMenu(services, item.summary, if (inShelf) Modifier else Modifier.offset(x = 18.dp)) },
            )
        }
        is ChannelItem.Playlist -> {
            CourseOrPlaylistCard(item.playlist, vertical = inShelf, onClick = {
                navigator.push(Route.ChannelPlaylist(item.playlist.id, item.playlist.title))
            })
        }
        is ChannelItem.Post -> {
            PostCard(services, navigator, item.post, onOpenDetail = { onOpenPostDetail(item.post) }, inHorizontalShelf = inHorizontalShelf)
        }
    }
}

/** Legacy row export for SearchScreen and other callers. */
@Composable
internal fun PlaylistRow(p: PlaylistRef, onClick: () -> Unit) = CourseOrPlaylistCard(p, onClick = onClick)

/** The widest a playlist's picture gets in a list (a phone's is a third of the row, well under it). */
private val PlaylistPictureMax = 340.dp

/** Playlist row as on YouTube: the picture with two strips behind it (a stack), a count badge, the title, "channel · Playlist" and a three-dot menu. */
@Composable
private fun CourseOrPlaylistCard(p: PlaylistRef, vertical: Boolean = false, onClick: () -> Unit) {
    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    var menu by remember { mutableStateOf(false) }
    // In a shelf the card is tall like the videos beside it: the picture takes the whole width instead of a third of a 280 dp box.
    if (vertical) {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(Spacing.xs).testTag("channel.playlist")) {
            PlaylistStack(p, Modifier.fillMaxWidth())
            Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.Top) {
                PlaylistInfo(p, Modifier.weight(1f))
                PlaylistMenuButton(p, menu, { menu = it }, onClick, share)
            }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(Spacing.xs).testTag("channel.playlist"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top,
    ) {
        // A little over a third of the row, but never wider than PlaylistPictureMax: with only fillMaxWidth(0.36f) the cap had no effect (the fixed
        // width it hands down wins over a later widthIn), so on a wide window the search page showed a picture far bigger than the channel page's.
        PlaylistStack(p, Modifier.layout { measurable, constraints ->
            val w = minOf(constraints.maxWidth * 0.36f, PlaylistPictureMax.toPx()).toInt()
            val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixedWidth(w))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        })
        PlaylistInfo(p, Modifier.weight(1f).padding(top = 10.dp))
        Box(Modifier.padding(top = Spacing.xs)) { PlaylistMenuButton(p, menu, { menu = it }, onClick, share) }
    }
}

/** The picture with the two strips behind it that make it look like a stack, and the count badge. */
@Composable
private fun PlaylistStack(p: PlaylistRef, modifier: Modifier) {
    Box(modifier) {
            // The two strips that make it look like a stack, each a little narrower than the one in front.
            Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)))
            Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 8.dp, vertical = 0.dp).padding(top = 5.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)))
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                p.thumbnailUrl?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(Spacing.xs).clip(CircleShape).background(ExtraColors.mediaBackground.copy(alpha = 0.72f)).padding(horizontal = Spacing.xs, vertical = 2.dp).testTag("playlist.badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(AppIcons.playlist, null, Modifier.size(16.dp), tint = ExtraColors.onMedia)
                    val badgeText = if (p.isCourse) "COURSE" else p.videoCount?.toString()
                    badgeText?.let { Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = ExtraColors.onMedia) }
                }
            }
        }
}

@Composable
private fun PlaylistInfo(p: PlaylistRef, modifier: Modifier) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (p.isCourse && p.lessonCountText != null) {
                Text(p.lessonCountText!!, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            } else {
                val meta = listOfNotNull(p.channelName.takeIf { it.isNotBlank() }, "Playlist").joinToString(" \u2022 ")
                Text(meta, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.videoCount?.let { Text("$it videos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
}

@Composable
private fun PlaylistMenuButton(p: PlaylistRef, open: Boolean, setOpen: (Boolean) -> Unit, onClick: () -> Unit, share: ((String, String) -> Unit)?) {
    Box {
            IconButton(onClick = { setOpen(true) }, modifier = Modifier.testTag("playlist.menu")) { Icon(AppIcons.more, "More options for ${p.title}", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            DropdownMenu(open, { setOpen(false) }) {
                DropdownMenuItem(text = { Text("Open playlist") }, onClick = { setOpen(false); onClick() })
                if (share != null) DropdownMenuItem(text = { Text("Share") }, onClick = { setOpen(false); share(p.title, "https://www.youtube.com/playlist?list=${p.id}") })
            }
        }
}

/** Vertical 9:16 card for YouTube Shorts in channel shelves or the Shorts tab. */
@Composable
private fun ShortCard(video: VideoSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().testTag(ComponentIds.VIDEO_CARD).clip(MaterialTheme.shapes.small).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("card.thumbnail")) {
            val shown = video.thumbnailUrl ?: if (video.id.isNotBlank()) "https://i.ytimg.com/vi/${video.id}/frame0.jpg" else null
            if (shown != null) AsyncImage(shown, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            val statText = video.viewCount?.let { formatViews(it) } ?: video.publishedText
            if (statText != null) {
                Text(
                    statText,
                    modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.xs).clip(MaterialTheme.shapes.extraSmall).background(ExtraColors.mediaScrim.copy(alpha = 0.8f)).padding(horizontal = Spacing.sm, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = ExtraColors.onMedia, maxLines = 1,
                )
            }
        }
        Text(video.title.colorEmoji(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp).testTag("card.title"))
    }
}

/** Community post: a tonal card with the author, the text (long ones fold), the attachment, likes and a Comments button. */
@Composable
private fun PostCard(
    services: AppServices,
    navigator: Navigator,
    post: ChannelPost,
    onOpenDetail: () -> Unit,
    inHorizontalShelf: Boolean = false,
    showComments: Boolean = true,
) {
    var expanded by remember(post.id) { mutableStateOf(false) }
    val foldAt = if (inHorizontalShelf) 3 else 6
    var overflowing by remember(post.id) { mutableStateOf(false) }
    var viewer by remember(post.id) { mutableStateOf<Pair<List<String>, Int>?>(null) }
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainer).padding(Spacing.md).testTag("channel.post"),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Avatar(post.authorName, size = 40.dp, url = post.authorAvatarUrl)
            Column(Modifier.weight(1f)) {
                Text(post.authorName.colorEmoji(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                post.publishedText?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            }
        }

        if (post.text.isNotBlank()) {
            // No player here: a "1:23" in a post stays text.
            val look = rememberLinkLook()
            val annotated = remember(post.text, look) { richText(post.text, look, videoId = null, onSeek = {}, seekable = false, chips = false) }
            InAppLinks {
                LinkedText(
                    annotated, look, style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else foldAt, overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!expanded) overflowing = it.hasVisualOverflow },
                )
            }
            if (overflowing && !expanded && !inHorizontalShelf) {
                Text("Read more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { expanded = true }.padding(vertical = 2.dp))
            }
        }

        when (val att = post.attachment) {
            is PostAttachment.Image -> AsyncImage(att.url, "Image, tap to view", Modifier.fillMaxWidth().aspectRatio(if (inHorizontalShelf) 16f / 7f else 16f / 10f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { viewer = listOf(att.url) to 0 }.testTag("channel.post.image"), contentScale = ContentScale.Crop)
            is PostAttachment.MultiImage -> {
                val shown = att.images.take(if (inHorizontalShelf) 2 else 4)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    shown.chunked(2).forEach { rowImgs ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            rowImgs.forEach { img -> AsyncImage(img.url, "Image, tap to view", Modifier.weight(1f).aspectRatio(if (inHorizontalShelf) 16f / 9f else 1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { viewer = att.images.map { it.url } to att.images.indexOf(img).coerceAtLeast(0) }.testTag("channel.post.image"), contentScale = ContentScale.Crop) }
                            if (rowImgs.size < 2) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (att.images.size > shown.size) Text("+${att.images.size - shown.size} more, tap to see all", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is PostAttachment.Poll -> {
                val choices = if (inHorizontalShelf) att.choices.take(2) else att.choices
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    choices.forEachIndexed { i, choice ->
                        val ratio = choice.voteRatio?.toFloat() ?: 0f
                        val shape = com.greenaltambe.vela.ui.settings.segmentedShape(i, choices.size)
                        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.CenterStart) {
                            if (ratio > 0f) Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxHeight().fillMaxWidth(ratio.coerceIn(0f, 1f)).background(MaterialTheme.colorScheme.secondaryContainer)) }
                            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(choice.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                choice.votePercentage?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                            }
                        }
                    }
                    // YouTube sends the shares only to a viewer who voted; anonymously a poll is just the choices and the total.
                    val hasResults = choices.any { it.voteRatio != null || it.votePercentage != null }
                    val totals = listOfNotNull(att.totalVotesText, if (hasResults) null else "Vote on YouTube to see the results").joinToString(" · ")
                    if (totals.isNotEmpty()) Text(totals, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs).testTag("channel.post.pollTotal"))
                }
            }
            is PostAttachment.Video -> {
                if (inHorizontalShelf) {
                    Text(att.video.title.colorEmoji(), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { navigator.push(Route.Video(att.video)) }.padding(Spacing.sm))
                } else {
                    VideoCard(att.video, { navigator.push(Route.Video(att.video)) }, extras = rememberCardExtras(services, listOf(att.video))(att.video), showChannelAvatar = false, style = VideoCardStyle.HORIZONTAL, containerShape = com.greenaltambe.vela.ui.settings.segmentedShape(0, 1))
                }
            }
            is PostAttachment.Playlist -> CourseOrPlaylistCard(att.playlist) { navigator.push(Route.ChannelPlaylist(att.playlist.id, att.playlist.title)) }
            null -> {}
        }

        if (post.voteCountText != null || showComments) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                post.voteCountText?.let {
                    Icon(AppIcons.like, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                if (showComments) FilledTonalButton(onClick = onOpenDetail, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("channel.postComments")) { Text("Comments") }
            }
        }
        viewer?.let { (urls, index) -> ImageViewer(urls, index) { viewer = null } }
    }
}

/** Sort & filter bar supporting dropdowns and chips. */
@Composable
private fun SortAndFilterBar(
    groups: List<ChannelFilterGroup>,
    selectedOption: ChannelFilterOption?,
    onSelect: (ChannelFilterOption) -> Unit,
) {
    HScrollRow(Modifier.testTag("channel.sort"), contentPadding = PaddingValues(horizontal = Spacing.gutter)) {
        // When YouTube marks a choice anywhere its marks are the truth for every group (a filter group with none marked has none chosen);
        // only answers without any mark fall back to the last option clicked.
        val flagged = groups.any { g -> g.options.any { it.selected } }
        groups.forEachIndexed { gi, group ->
            // A thin line between groups (the sort, then filters such as "Members only" / "Public"): they are chosen independently.
            if (gi > 0) item(key = "divider-$gi") {
                androidx.compose.material3.VerticalDivider(Modifier.height(24.dp).padding(horizontal = Spacing.xs))
            }
            // A short list of choices is shown as pills like the Videos tab's Latest / Popular / Oldest; only a long one stays a dropdown.
            if (group.isDropdown && group.options.size > 5) {
                item {
                    var expanded by remember { mutableStateOf(false) }
                    val activeLabel = selectedOption?.label ?: group.options.firstOrNull { it.selected }?.label ?: group.title ?: "Sort by"
                    Box {
                        com.greenaltambe.vela.ui.components.ExpressiveChip(true, activeLabel, { expanded = true }, Modifier.testTag("channel.sortDropdown"))
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            group.options.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        expanded = false
                                        onSelect(opt)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Each group shows its own choice; the fallback matches by label (a reload hands back new objects).
                val sel = selectedOption?.takeIf { s -> group.options.any { it.label == s.label } }
                items(group.options) { opt ->
                    val isSelected = if (flagged) opt.selected else opt.label == sel?.label
                    com.greenaltambe.vela.ui.components.ExpressiveChip(isSelected, opt.label, { onSelect(opt) }, Modifier.testTag("channel.sort.${opt.label.lowercase().replace(' ', '_')}"))
                }
            }
        }
    }
}

/** Full About sheet content with links, country, joined date, totals. */
@Composable
private fun ChannelAboutContent(
    services: AppServices,
    channelId: String,
    aboutToken: String?,
    initialAbout: ChannelAbout?,
    onAboutLoaded: (ChannelAbout) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    var about by remember { mutableStateOf(initialAbout) }
    var loading by remember { mutableStateOf(about == null) }

    LaunchedEffect(channelId) {
        if (about == null) {
            when (val res = services.extractor.channelAbout(channelId, aboutToken)) {
                is ExtractorResult.Success -> {
                    about = res.value
                    onAboutLoaded(res.value)
                }
                is ExtractorResult.Failure -> {}
            }
            loading = false
        }
    }

    Column(
        Modifier.fillMaxWidth().padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("About this channel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (about?.isPartial == true) {
                Text(
                    "Partial info (fallback mode)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = Spacing.xs, vertical = 2.dp)
                        .testTag("channel.about.partial")
                )
            }
        }
        if (loading) {
            LoadingSpinner(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            val a = about ?: ChannelAbout()
            if (a.description.isNotBlank()) {
                val look = rememberLinkLook()
                val annotated = remember(a.description, look) { richText(a.description, look, videoId = null, onSeek = {}, seekable = false, chips = false) }
                LinkedText(annotated, look, style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                a.subscriberCountText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                a.videoCountText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                a.viewCountText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                a.joinedDateText?.let { Text("Joined ${it.removePrefix("Joined").trim()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                a.country?.let { Text("Country: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (a.links.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("Links", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    a.links.forEach { link ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onOpenLink(link.url) }.padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            Icon(AppIcons.link, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(link.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(link.displayUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Post detail sheet: the post, then its comments (a failed load says so, with Retry and a way to the post in the browser). */
@Composable
private fun PostDetailContent(
    services: AppServices,
    navigator: Navigator,
    post: ChannelPost,
    onDismiss: () -> Unit,
) {
    var comments by remember { mutableStateOf<List<Comment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(post.detailBrowseParams, attempt) {
        loading = true
        error = null
        val params = post.detailBrowseParams
        if (params == null) {
            error = "Comments are not available for this post."
        } else {
            when (val r = services.extractor.postDetail(params)) {
                is ExtractorResult.Success -> comments = r.value.second
                is ExtractorResult.Failure -> error = "Could not load comments: ${r.error.message}"
            }
        }
        loading = false
    }

    // The replies of a comment open as a thread, exactly as on the video page (same rows, lines and "Show more replies"); the post's author is
    // the "creator" whose name is marked.
    val repliesScope = rememberCoroutineScope()
    val repliesModel = remember(post.id) { RepliesModel(services, repliesScope, "") }
    var thread by remember(post.id) { mutableStateOf<Comment?>(null) }
    com.greenaltambe.vela.ui.platform.PlatformBackHandler(enabled = thread != null) { thread = null }
    thread?.let { open ->
        Column(Modifier.fillMaxSize().testTag("channel.postThread")) {
            Row(Modifier.fillMaxWidth().padding(start = Spacing.gutter, end = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                androidx.compose.material3.IconButton(onClick = { thread = null }, modifier = Modifier.testTag("channel.postThreadBack")) { Icon(AppIcons.back, "Back to comments") }
                Text("Replies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                formatCount(open.replyCount.toLong().takeIf { it > 0 })?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ThreadView(open, repliesModel, {}, post.authorName, post.authorAvatarUrl, Modifier.fillMaxWidth().weight(1f))
        }
        return
    }
    LazyColumn(Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter).testTag("channel.postDetail"), verticalArrangement = Arrangement.spacedBy(Spacing.sm), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { PostCard(services, navigator, post, onOpenDetail = {}, showComments = false) }
        item {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(if (comments.isEmpty()) "Comments" else "${comments.size} comments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { uriHandler.openUri("https://www.youtube.com/post/${post.id}") }, modifier = Modifier.testTag("channel.postOpenBrowser")) { Text("Open in browser") }
            }
        }
        when {
            loading -> item { Box(Modifier.fillMaxWidth().padding(Spacing.md), contentAlignment = Alignment.Center) { LoadingSpinner(color = MaterialTheme.colorScheme.primary) } }
            error != null -> item { ErrorRow(error!!, if (post.detailBrowseParams != null) ({ attempt++ }) else null, Modifier.testTag("channel.postCommentsError")) }
            comments.isEmpty() -> item { Text("No comments on this post.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("channel.postNoComments")) }
            else -> items(comments.size, key = { comments[it].id }) { i ->
                val c = comments[i]
                // The same comment row as under a video: a replies line opens the thread (a count without a way to open it is only shown).
                CommentRow(
                    c, avatar = 40.dp, onSeek = {}, creatorName = post.authorName, creatorAvatarUrl = post.authorAvatarUrl,
                    modifier = Modifier.padding(vertical = Spacing.xs).testTag("channel.postComment"),
                    onReplies = if (c.replyCount > 0 && c.repliesContinuation != null) ({ thread = c; repliesModel.open(c) }) else null,
                    repliesCountOnly = true,
                )
            }
        }
    }
}

private fun tabEmptyMessage(kind: ChannelTabKind): String = when (kind) {
    ChannelTabKind.VIDEOS -> "This channel has no videos."
    ChannelTabKind.SHORTS -> "No Shorts on this channel."
    ChannelTabKind.STREAMS -> "No live streams on this channel."
    ChannelTabKind.PLAYLISTS -> "No playlists on this channel."
    ChannelTabKind.COURSES -> "No courses on this channel."
    ChannelTabKind.POSTS -> "No community posts on this channel."
    ChannelTabKind.SEARCH -> "No results found on this channel."
    else -> "No content found on this tab."
}
