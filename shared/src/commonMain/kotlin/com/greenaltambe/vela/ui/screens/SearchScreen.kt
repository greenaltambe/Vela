package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.offset
import com.greenaltambe.vela.ui.components.OwnBarPage
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.extractor.map
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.clickable
import com.greenaltambe.vela.extractor.VideoSummary
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.ChannelRef
import com.greenaltambe.vela.extractor.PlaylistRef
import com.greenaltambe.vela.extractor.videoPagedList
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.ui.components.EmptyState
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import com.greenaltambe.vela.ui.search.*

/**
 * The full search view: a query field with clear and back, the history list while the field is empty, paged results
 * below once something is searched. The field always starts from this route's query, never from the last one typed
 * elsewhere, and a new search replaces this screen rather than stacking another.
 */
@Composable
fun SearchScreen(services: AppServices, navigator: Navigator, routeQuery: String, edit: Boolean, modifier: Modifier = Modifier) {
    // The typing view of a results page (opened from the top bar's pill) is this screen with nothing searched yet and the old query in the field.
    val query = if (edit) "" else routeQuery
    var text by remember(routeQuery, edit) { mutableStateOf(routeQuery) }
    val store = LocalSearchStore.current
    val cached = remember(query) { if (query.isBlank()) null else store?.fresh(query, services.clock.now()) }
    var results by remember(query) { mutableStateOf(cached?.videos ?: videoPagedList()) }
    var state by remember(query) { mutableStateOf<ListState>(if (query.isBlank() || cached != null) ListState.Ready else ListState.Loading) }
    var loading by remember(query) { mutableStateOf(false) }
    var confirmClearSearches by remember { mutableStateOf(false) }
    var historyRevision by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    // Incognito neither keeps a search nor offers the earlier ones.
    val incognito = services.isPrivate
    val history = remember(historyRevision, query, incognito) { if (query.isBlank() && !incognito) services.searchHistory.recent() else emptyList() }

    var type by remember(query) { mutableStateOf(SearchType.ALL) }
    val channelFeed = remember(query) { TabFeed<ChannelRef>() }
    val playlistFeed = remember(query) { TabFeed<PlaylistRef>() }
    // The video search returns almost no Shorts, so they are looked for on their own ("<query> #shorts") and kept when YouTube marks them or they last a minute or less.
    val shortsFeed = remember(query) { TabFeed<VideoSummary>() }
    // A pasted YouTube address opens what it points at instead of being searched for.
    fun submit(q: String) { if (q.isNotBlank() && !navigator.openYoutubeLink(q)) navigator.replace(Route.Search(q.trim())) }

    fun load(more: Boolean) {
        if (loading || query.isBlank()) return
        loading = true
        if (!more) state = ListState.Loading
        scope.launch {
            when (val result = services.extractor.search(query, results.continuation.takeIf { more })) {
                is ExtractorResult.Success -> {
                    results = if (more) results.append(result.value) else results.replace(result.value)
                    state = if (results.items.isEmpty()) ListState.Empty("No results for \"$query\".") else ListState.Ready
                }
                is ExtractorResult.Failure -> if (results.items.isEmpty()) state = ListState.Error("Couldn't load results. Check your connection and try again.") { loading = false; load(false) }
            }
            loading = false
        }
    }
    /** Channel and playlist results are searched when their pill is first chosen, and paged like the videos. */
    fun <T> loadKind(feed: TabFeed<T>, more: Boolean, empty: String, idOf: (T) -> String, fetch: suspend (String?) -> ExtractorResult<com.greenaltambe.vela.extractor.Page<T>>) {
        if (feed.loading) return
        feed.loading = true
        if (!more) feed.state = ListState.Loading
        scope.launch {
            when (val r = fetch(feed.next.takeIf { more })) {
                is ExtractorResult.Success -> {
                    feed.items = if (more) (feed.items + r.value.items).distinctBy(idOf) else r.value.items
                    feed.next = r.value.continuation; feed.loaded = true
                    feed.state = if (feed.items.isEmpty()) ListState.Empty(empty) else ListState.Ready
                }
                is ExtractorResult.Failure -> if (feed.items.isEmpty()) feed.state = ListState.Error("Couldn't load these. Check your connection and try again.") { feed.loading = false; loadKind(feed, false, empty, idOf, fetch) }
            }
            feed.loading = false
        }
    }
    fun moreChannels(more: Boolean) = loadKind(channelFeed, more, "No channels for \"$query\".", { it.id }) { services.extractor.searchChannels(query, it).map { p -> p.copy(items = p.items.filterNot { c -> services.blocklist.isBlocked(c.id) }) } }
    fun morePlaylists(more: Boolean) = loadKind(playlistFeed, more, "No playlists for \"$query\".", { it.id }) { services.extractor.searchPlaylists(query, it) }
    val shortsPages = remember(query) { intArrayOf(0) }
    fun moreShorts(more: Boolean) {
        if (shortsFeed.loading) return
        if (!more) shortsPages[0] = 0
        shortsPages[0]++
        shortsFeed.loading = true
        if (!more) shortsFeed.state = ListState.Loading
        scope.launch {
            when (val r = services.extractor.search("$query #shorts", shortsFeed.next.takeIf { more })) {
                is ExtractorResult.Success -> {
                    // "#shorts" pulls in other people's Shorts: keep those whose title or channel holds every word searched for.
                    val words = query.lowercase().split(' ', '-', '_').filter { it.length >= 2 }
                    val shorts = r.value.items.filter { it.isShort || (it.durationSeconds ?: Long.MAX_VALUE) in 1..60 }
                        .filter { v -> val hay = (v.title + " " + v.channelName).lowercase(); val flat = hay.filter { c -> c.isLetterOrDigit() }; words.all { w -> w in hay } || query.lowercase().filter { c -> c.isLetterOrDigit() } in flat }
                        .map { if (it.isShort) it else it.copy(isShort = true) }
                    shortsFeed.items = if (more) (shortsFeed.items + shorts).distinctBy { it.id } else shorts
                    shortsFeed.next = r.value.continuation; shortsFeed.loaded = true
                    shortsFeed.state = if (shortsFeed.items.isEmpty() && shortsFeed.next == null) ListState.Empty("No Shorts for \"$query\".") else ListState.Ready
                }
                is ExtractorResult.Failure -> if (shortsFeed.items.isEmpty()) shortsFeed.state = ListState.Error("Couldn't load Shorts. Check your connection and try again.") { shortsFeed.loading = false; moreShorts(false) }
            }
            shortsFeed.loading = false
            // The "#shorts" search mixes in long videos; a thin page asks for the next one, a few times.
            if (shortsFeed.items.size < 8 && shortsFeed.next != null && shortsPages[0] < 4) moreShorts(true)
        }
    }
    LaunchedEffect(type, query, state) {
        if (query.isBlank()) return@LaunchedEffect
        if (type == SearchType.SHORTS && !shortsFeed.loaded) moreShorts(false)
        // The All page borrows a channel card, a channels shelf and Shorts blocks from these once the videos are in.
        if (type == SearchType.ALL && state == ListState.Ready) {
            if (!channelFeed.loaded) moreChannels(false)
            if (!shortsFeed.loaded) moreShorts(false)
        }
        if (type == SearchType.CHANNELS && !channelFeed.loaded) moreChannels(false)
        if (type == SearchType.PLAYLISTS && !playlistFeed.loaded) morePlaylists(false)
    }
    LaunchedEffect(query) {
        if (query.isNotBlank()) {
            if (!services.isPrivate) services.searchHistory.add(query, services.clock.now())
            // Coming back to a search that was just made: its results are already here.
            if (cached == null) load(more = false)
        } else runCatching { focus.requestFocus() }
    }
    // Keep what is shown for the next visit; a fresh answer stamps the time.
    androidx.compose.runtime.SideEffect { if (query.isNotBlank() && results.items.isNotEmpty() && store != null) store.put(query, results, services.clock.now(), refreshedAt = cached == null) }
    // Filters are applied to the loaded results (see SearchFilters): the source's order is "relevance".
    var filters by remember(query) { mutableStateOf(com.greenaltambe.vela.extractor.SearchFilters()) }
    val shownAll = rememberFiltered(services, results.items, DeArrowSurface.SEARCH)
    val shown = remember(shownAll, filters) { filters.apply(shownAll) }
    // Search-as-you-type: asked 250 ms after the last keystroke, only while the field differs from the searched query.
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(text) {
        suggestions = emptyList()
        if (text.trim().length < 2 || text.trim() == query) return@LaunchedEffect
        kotlinx.coroutines.delay(250)
        (services.extractor.suggestions(text.trim()) as? ExtractorResult.Success)?.let { suggestions = it.value }
    }

    var sheet by remember { mutableStateOf(false) }
    if (sheet) SearchFilterSheet(filters, { filters = it }, { sheet = false }, shown = shown.size, loaded = shownAll.size)
    val shortsOn = services.settings.shortsEnabled()
    val types = remember(shortsOn) { listOfNotNull(SearchType.ALL, SearchType.VIDEOS, SearchType.SHORTS.takeIf { shortsOn }, SearchType.LIVE, SearchType.CHANNELS, SearchType.PLAYLISTS) }
    // Videos, Shorts and Live are views of the same loaded results; when one has few entries the next pages are fetched (a few, behind the placeholders).
    val view = remember(shown, type, shortsFeed.items, filters) {
        when (type) {
            SearchType.VIDEOS -> shown.filter { !it.isShort && !it.isLive }
            SearchType.SHORTS -> filters.apply(shortsFeed.items)
            SearchType.LIVE -> shown.filter { it.isLive }
            else -> shown
        }
    }
    var autoPages by remember(query, type) { mutableStateOf(0) }
    LaunchedEffect(type, view.size, results.continuation, loading, state) {
        val isView = type == SearchType.VIDEOS || type == SearchType.LIVE
        if (isView && view.size < 8 && results.continuation != null && !loading && state == ListState.Ready && autoPages < 4) { autoPages++; load(more = true) }
    }

    val searching = loading || ((type == SearchType.VIDEOS || type == SearchType.LIVE) && view.size < 8 && results.continuation != null && autoPages < 4)
    // Desktop: the top bar's search pill leads here, so the field starts as wide as the pill and grows to the row's width.
    val desktop = com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
    // The page comes in with the app's one page motion (AppShell); the field has no entrance of its own.
    val fieldShare = 1f
    if (confirmClearSearches) com.greenaltambe.vela.ui.designsystem.VelaDialog(
        "Clear recent searches?", { confirmClearSearches = false },
        com.greenaltambe.vela.ui.designsystem.VelaAction("Clear", tag = "search.clearHistory.confirm") { services.syncService.markIntentionalDelete(); services.searchHistory.clear(); historyRevision++; confirmClearSearches = false },
        text = "This clears them here and, through Sync, on your other devices too.",
    )
    // What is showing under the field: the suggestions while typing, the recent searches while nothing is searched, or the results.
    val typing = suggestions.isNotEmpty() && text.trim() != query
    // The header: back, the field and the filters; over results also the kinds and what was hidden.
    OwnBarPage(modifier.fillMaxSize(), bar = {
        val tuneVisible = query.isNotBlank() && type != SearchType.CHANNELS && type != SearchType.PLAYLISTS
        if (desktop && query.isNotBlank()) {
            // A results page: the top bar's pill shows what was searched (and opens the typing view); here only back and the filters.
            Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).heightIn(min = 48.dp).padding(horizontal = Spacing.xs)) {
                com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.back, "Back", { navigator.back() }, Modifier.align(Alignment.CenterStart).testTag("nav.back"))
                if (tuneVisible) Box(Modifier.align(Alignment.CenterEnd)) { FilterTuneButton(filters.activeCount) { sheet = true } }
            }
        } else if (desktop) {
            // One centred column for the field and the lists under it, so their edges line up; the back and filter buttons sit at the window's sides.
            Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).heightIn(min = 64.dp).padding(horizontal = Spacing.xs)) {
                com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.back, "Back", { navigator.back() }, Modifier.align(Alignment.CenterStart).testTag("nav.back"))
                com.greenaltambe.vela.ui.components.VelaSearchField(text, { text = it }, { submit(text) }, Modifier.align(Alignment.Center).widthIn(max = SearchColumnMax).fillMaxWidth(fieldShare), focusRequester = focus)
                if (tuneVisible) Box(Modifier.align(Alignment.CenterEnd)) { FilterTuneButton(filters.activeCount) { sheet = true } }
            }
        } else Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).heightIn(min = 56.dp).padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.back, "Back", { navigator.back() }, Modifier.testTag("nav.back"))
            Box(Modifier.weight(1f).padding(end = if (tuneVisible) Spacing.xs else Spacing.gutter - Spacing.xs), contentAlignment = Alignment.CenterEnd) {
                com.greenaltambe.vela.ui.components.VelaSearchField(text, { text = it }, { submit(text) }, Modifier.fillMaxWidth(fieldShare), focusRequester = focus)
            }
            if (tuneVisible) FilterTuneButton(filters.activeCount) { sheet = true }
        }
        if (!typing && query.isNotBlank()) {
            SearchTypeChips(type, types, { type = it }, Modifier.padding(bottom = Spacing.sm))
            if (type != SearchType.CHANNELS && type != SearchType.PLAYLISTS && type != SearchType.SHORTS) {
                // Never an unexplained empty list: say when Settings > Feed rules (minimum length, hide watched, keywords) hid results.
                (results.items.size - shownAll.size).takeIf { it > 0 }?.let { Text("$it result${if (it == 1) "" else "s"} hidden by your filters or blocklist.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = Spacing.gutter).testTag("search.hiddenByFeed")) }
            }
        }
    }) { place ->
        Box(place, contentAlignment = Alignment.TopCenter) {
            if (typing) {
                LazyColumn(Modifier.then(if (desktop) Modifier.widthIn(max = SearchColumnMax) else Modifier).fillMaxSize().testTag("search.suggestions"), contentPadding = com.greenaltambe.vela.ui.nav.barPadding(if (desktop) PaddingValues(top = Spacing.sm, bottom = Spacing.lg) else Spacing.contentPadding), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    itemsIndexed(suggestions, key = { _, it -> it }) { i, q ->
                        SearchTextRow(q, AppIcons.search, i, suggestions.size, onClick = { submit(q) }) {
                            // The arrow copies the suggestion into the field to keep typing after it, without searching.
                            com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.arrowUp, "Use \"$q\" in the search field", { text = "$q " }, Modifier.testTag("search.suggestion.fill").graphicsLayer { rotationZ = -45f })
                        }
                    }
                }
            } else if (query.isBlank()) {
                // The start page: only while nothing is typed. Typing hides it, leaving the field and its suggestions.
                if (text.isBlank()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { SearchStart(navigator, history, onFill = { text = "$it " }, onRemove = { services.searchHistory.remove(it); historyRevision++ }, onClear = { if (services.syncService.config.value.isSetUp && com.greenaltambe.vela.sync.SyncKind.HISTORY in services.syncService.config.value.kinds) confirmClearSearches = true else { services.searchHistory.clear(); historyRevision++ } }) }
            } else {
                val filteredOut = !filters.isDefault && shown.isEmpty() && shownAll.isNotEmpty() && !searching && (type == SearchType.ALL || type == SearchType.VIDEOS || type == SearchType.LIVE)
                if (filteredOut) Column(Modifier.fillMaxSize().padding(top = Spacing.xl).testTag("search.filterEmpty"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    EmptyState("Nothing in the ${shownAll.size} results loaded so far matches. Filters work on what is already loaded.")
                    if (results.continuation != null) com.greenaltambe.vela.ui.designsystem.VelaButton("Load more results", { load(more = true) }, Modifier.testTag("search.filterEmpty.more"))
                    com.greenaltambe.vela.ui.designsystem.VelaButton("Clear filters", { filters = com.greenaltambe.vela.extractor.SearchFilters(shortsOnly = filters.shortsOnly) }, Modifier.testTag("search.filterEmpty.clear"), com.greenaltambe.vela.ui.designsystem.ButtonKind.TEXT)
                } else when (type) {
                    SearchType.CHANNELS -> SearchKindList(channelFeed, "search.channels.list", { moreChannels(true) }) { c -> ChannelResultRow(services, navigator, c) }
                    SearchType.PLAYLISTS -> SearchKindList(playlistFeed, "search.playlists.list", { morePlaylists(true) }) { p -> PlaylistRow(p) { navigator.push(Route.ChannelPlaylist(p.id, p.title)) } }
                    SearchType.SHORTS -> if (view.isEmpty()) SearchKindList(shortsFeed, "search.shorts.list", { moreShorts(true) }) { }
                        else ShortsGrid(view, onOpen = { v -> navigator.openFrom(view, v, com.greenaltambe.vela.ui.nav.ShortsFrom(query, com.greenaltambe.vela.ui.nav.ShortsFrom.RESULTS)) }, onEndReached = { if (shortsFeed.next != null) moreShorts(true) })
                    else -> {
                        val isAll = type == SearchType.ALL
                        val mainVideos = remember(view, isAll) { if (isAll) view.filter { !it.isShort } else view }
                        val top = remember(query, channelFeed.items, isAll) { if (isAll) com.greenaltambe.vela.search.topChannel(query, channelFeed.items) else null }
                        val latest = remember(top, mainVideos) { top?.let { com.greenaltambe.vela.search.latestFrom(it, mainVideos) } }
                        val shortsPool = shortsFeed.items
                        val slots = remember(mainVideos.size, shortsPool.size, isAll) { if (isAll) com.greenaltambe.vela.search.planShortsSlots(mainVideos.size, shortsPool.size) else emptyList() }
                        val otherChannels = remember(channelFeed.items, top, isAll) { if (isAll) channelFeed.items.filter { it.id != top?.id }.take(12) else emptyList() }
                        val injections = remember(slots, otherChannels, shortsPool, mainVideos.size) {
                            val list = ArrayList<Injection>()
                            slots.forEach { sl -> list += Injection(sl.afterVideos, "shorts-${sl.from}", "shorts") {
                                com.greenaltambe.vela.ui.designsystem.VelaShortsShelf("Shorts", shortsPool.subList(sl.from, sl.to), { v -> navigator.openFrom(shortsPool, v, com.greenaltambe.vela.ui.nav.ShortsFrom(query, com.greenaltambe.vela.ui.nav.ShortsFrom.RESULTS)) }, onSeeAll = { type = SearchType.SHORTS }, tag = "search.shorts")
                            } }
                            if (otherChannels.size >= 2 && mainVideos.size > 6) list += Injection(6, "channels", "channels") {
                                ChannelShelf(otherChannels, onSeeAll = { type = SearchType.CHANNELS }, onOpen = { c -> navigator.push(Route.Channel(c.id, c.name)) })
                            }
                            list
                        }
                        var topSubscribed by remember(top?.id) { mutableStateOf(top?.let { services.subscriptions.isSubscribed(it.id) } ?: false) }
                        val changeSubscription = rememberSubscriptionChange(services)
                        VideoCollection(
                            services, navigator, mainVideos, if (mainVideos.isEmpty() && type != SearchType.ALL && state == ListState.Ready && !searching) ListState.Empty("Nothing here for \"$query\".") else state,
                            grid = true, testTag = "search.list", sharedCards = true, trailing = { v -> VideoMenu(services, v, sharedCard = true) }, shortsFrom = com.greenaltambe.vela.ui.nav.ShortsFrom(query, com.greenaltambe.vela.ui.nav.ShortsFrom.RESULTS), scroll = store?.scrollFor(query, services.clock.now()), injections = injections,
                            // The channel card arrives after the first videos; the list jumps back up so it is not left above the view.
                            scrollToTopKey = top?.id,
                            header = if (top != null) ({
                                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                    TopChannelCard(top, topSubscribed, onSubscribe = {
                                        changeSubscription(top.id, top.name, top.avatarUrl, !topSubscribed) { topSubscribed = it }
                                    }, onOpen = { navigator.push(Route.Channel(top.id, top.name)) }, bell = { ChannelBell(services, top.id) })
                                    if (latest != null) com.greenaltambe.vela.ui.designsystem.VelaVideoShelf("From ${top.name}", latest, { v -> navigator.push(Route.Video(v)) }, tag = "search.latest", extras = rememberCardExtras(services, latest), menu = { v -> VideoMenu(services, v, sharedCard = true) })
                                }
                            }) else null,
                            // More arrives by itself a few cards before the end; while it does, a placeholder card closes the list.
                            onEndReached = { if (results.continuation != null && !loading && state == ListState.Ready) load(more = true) },
                            footer = if (results.continuation != null) ({ com.greenaltambe.vela.ui.designsystem.VelaVideoSkeleton(Modifier.testTag("search.more"), row = com.greenaltambe.vela.ui.layout.LocalWindowSize.current == com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT) }) else null,
                        )
                    }
                }
            }
        }
    }
}

/** A page of channel or playlist results with its loading state and a Load more button. */
@Composable
private fun <T> SearchKindList(feed: TabFeed<T>, tag: String, onMore: () -> Unit, row: @Composable (T) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag(tag), contentPadding = com.greenaltambe.vela.ui.nav.barPadding(Spacing.contentPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        when (val st = feed.state) {
            ListState.Loading -> item { com.greenaltambe.vela.ui.designsystem.VelaSectionHeader("Searching…") }
            is ListState.Empty -> item { EmptyState(st.message) }
            is ListState.Error -> item { com.greenaltambe.vela.ui.designsystem.ErrorState(st.message, st.onRetry) }
            ListState.Ready -> {}
        }
        items(feed.items) { row(it) }
        if (feed.next != null) item { com.greenaltambe.vela.ui.designsystem.VelaButton("Load more", onMore, Modifier.testTag("search.loadMore"), com.greenaltambe.vela.ui.designsystem.ButtonKind.TEXT, enabled = !feed.loading) }
    }
}

/** The width of the search field and the lists under it on desktop (one column, so their edges line up). */
private val SearchColumnMax = 720.dp

/** Before anything is typed: only the recent searches. Each has an arrow that puts it in the search field (to edit it before searching) and a cross that removes it. */
@Composable
private fun SearchStart(navigator: Navigator, history: List<String>, onFill: (String) -> Unit, onRemove: (String) -> Unit, onClear: () -> Unit) {
    // On desktop the recent searches are a centred list of reasonable width, not a stripe across the whole window.
    val desktop = com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
    LazyColumn(Modifier.then(if (desktop) Modifier.widthIn(max = SearchColumnMax) else Modifier).fillMaxSize().testTag("search.list"), contentPadding = com.greenaltambe.vela.ui.nav.barPadding(if (desktop) PaddingValues(top = Spacing.sm, bottom = Spacing.lg) else Spacing.contentPadding), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (history.isEmpty()) item { EmptyState("Search for videos, channels and topics.") }
        else {
            item(key = "recent-h") { Row(verticalAlignment = Alignment.CenterVertically) { com.greenaltambe.vela.ui.designsystem.VelaSectionHeader("Recent", Modifier.weight(1f)); com.greenaltambe.vela.ui.designsystem.VelaButton("Clear", onClear, Modifier.testTag("search.clearHistory"), com.greenaltambe.vela.ui.designsystem.ButtonKind.TEXT) } }
            itemsIndexed(history, key = { _, q -> "r-$q" }) { i, q ->
                SearchTextRow(q, AppIcons.history, i, history.size, onClick = { navigator.replace(Route.Search(q)) }, modifier = Modifier.testTag("search.recent")) {
                    com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.close, "Remove \"$q\" from history", { onRemove(q) }, Modifier.testTag("search.recent.remove"))
                }
            }
        }
    }
}

/** A channel in the results as a flat row, as in Library: its picture, the name, the subscribers and a line of the description, and Subscribe at the end. */
@Composable
private fun ChannelResultRow(services: AppServices, navigator: Navigator, c: com.greenaltambe.vela.extractor.ChannelRef) {
    var subscribed by remember(c.id) { mutableStateOf(services.subscriptions.isSubscribed(c.id)) }
    val change = com.greenaltambe.vela.ui.screens.rememberSubscriptionChange(services)
    Row(Modifier.fillMaxWidth().testTag("search.channel"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.smd)) {
        Row(
            Modifier.weight(1f).clip(com.greenaltambe.vela.ui.theme.VelaTheme.styles.video.pressShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { navigator.push(Route.Channel(c.id, c.name)) }.padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            com.greenaltambe.vela.ui.components.Avatar(c.name, size = 56.dp, url = c.avatarUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(c.name.colorEmoji(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                com.greenaltambe.vela.ui.components.formatCount(c.subscriberCount)?.let { Text("$it subscribers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                if (c.description.isNotBlank()) Text(c.description.colorEmoji(), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        com.greenaltambe.vela.ui.screens.ChannelSubscribeButton(subscribed, { change(c.id, c.name, c.avatarUrl, !subscribed) { subscribed = it } }, Modifier.testTag("search.channel.subscribe"))
    }
}

/** The channels besides the one the search is about: a row of pictures and names that goes on past the margin, under the shared shelf heading. */
@Composable
private fun ChannelShelf(channels: List<com.greenaltambe.vela.extractor.ChannelRef>, onSeeAll: () -> Unit, onOpen: (com.greenaltambe.vela.extractor.ChannelRef) -> Unit) =
    com.greenaltambe.vela.ui.designsystem.VelaShelf("Channels", channels, { it.id }, onSeeAll = onSeeAll, tag = "search.channelShelf", cardWidth = 88.dp) { c, width ->
        Column(
            Modifier.width(width).clip(com.greenaltambe.vela.ui.theme.VelaTheme.styles.video.pressShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { onOpen(c) }.padding(vertical = Spacing.xs).testTag("search.channelShelf.item"),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            com.greenaltambe.vela.ui.components.Avatar(c.name, size = 64.dp, url = c.avatarUrl)
            Text(c.name.colorEmoji(), Modifier.padding(horizontal = Spacing.xs), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
