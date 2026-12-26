@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.components.listHeading
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.HistorySyncStatus
import com.greenaltambe.vela.core.settings.AccountHistorySync
import com.greenaltambe.vela.data.AccountWatchedEntry
import com.greenaltambe.vela.data.WatchRecord
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.groupHistoryByDay
import com.greenaltambe.vela.library.mergeHistory
import com.greenaltambe.vela.ui.components.LibraryScaffold
import com.greenaltambe.vela.ui.components.MediaRow
import com.greenaltambe.vela.ui.components.mediaItems
import com.greenaltambe.vela.ui.components.MediaRowSkeleton
import com.greenaltambe.vela.ui.components.PageAction
import com.greenaltambe.vela.ui.components.CardMenuRequest
import com.greenaltambe.vela.ui.components.LocalCardMenuRequest
import com.greenaltambe.vela.ui.components.opensMenu
import com.greenaltambe.vela.ui.designsystem.SelectionAction
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.pageGround
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Watch history: one list of rows grouped by day under sticky day labels. Long press selects rows (then Delete, Save, Download act on all of them);
 * every removal shows an Undo toast; "Clear all" asks once. What the sync read from the YouTube account's history stands among this device's watches,
 * each video on the day YouTube gives; removing one removes it on YouTube too.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    var revision by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var limit by remember { mutableStateOf(PAGE) }   // older history is loaded a page of rows at a time as the list is scrolled, never all at once
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    // Opening the search goes to the top, where the field is, and puts the cursor in it: in a long history scrolled down, the field opened out of
    // sight and the button seemed to do nothing (owner's report).
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(searching) {
        if (!searching) return@LaunchedEffect
        listState.scrollToItem(0)
        kotlinx.coroutines.delay(50)
        runCatching { searchFocus.requestFocus() }
    }
    val scope = rememberCoroutineScope()
    val toasts = LocalUndoToasts.current
    val removal = remember(toasts) { toasts.removals<String>("history") }
    val selected = remember { mutableStateListOf<String>() }   // video ids
    var saveFor by remember { mutableStateOf<List<VideoSummary>?>(null) }
    var downloadFor by remember { mutableStateOf<List<VideoSummary>?>(null) }

    val accountRevision by services.accountHistory.revision.collectAsState()
    // Read off the main thread; null until the first answer (placeholders meanwhile, never a false "Nothing watched yet").
    // A search looks through all of it, however little the list shows.
    val reach = if (query.isBlank()) limit else Int.MAX_VALUE
    val answer = rememberAsync(revision, removal.carriedOut, accountRevision, services.activeId, reach, keepWhileLoading = true, first = { null as Pair<Int, List<WatchRecord>>? }, compute = { reach to services.history.recent(reach.toLong()) })
    val loaded = answer?.second
    // This device has more than the list holds. Told by what was asked for when the rows were read, not by what is being asked for now.
    val more = answer != null && answer.second.size >= answer.first
    val progress = rememberAsync(revision, removal.carriedOut, reach, keepWhileLoading = true, first = { emptyMap<String, Float>() }, compute = { services.history.progress() })
    // The account's own history as stored by the sync (setting history.accountSync); a failed read keeps what is stored and says so here only.
    val signedIn = services.accounts.active.value.isSignedIn
    val syncStatus by services.accountHistory.status.collectAsState()
    val accountRows = rememberAsync(revision, removal.carriedOut, accountRevision, services.activeId, keepWhileLoading = true, first = { emptyList<AccountWatchedEntry>() }, compute = { if (signedIn && services.accountHistory.mode() != AccountHistorySync.OFF) services.accountWatched.recent(ACCOUNT_ROWS) else emptyList() })
    var askedHere by remember { mutableStateOf(false) }   // the "N on your account" line is only for a read the viewer asked for on this screen
    val hereIds = remember(loaded) { loaded.orEmpty().mapTo(HashSet()) { it.videoId } }
    val offset = services.utcOffsetMinutes()
    val merged = remember(loaded, accountRows, more) {
        val here = loaded ?: return@remember null
        // While older rows of this device are not in the list yet, the account's list ends where they begin: rows would appear in the middle otherwise.
        val end = here.lastOrNull()?.watchedAt?.takeIf { more }
        mergeHistory(here, if (end == null) accountRows else accountRows.filter { it.seenAt >= end }, offset)
    }
    // Every video saved on this device, from either history, in the list yet or not.
    val hereAll = rememberAsync(revision, removal.carriedOut, accountRevision, services.activeId, keepWhileLoading = true, first = { null as Set<String>? }, compute = { services.history.watchedPercents().keys })
    val total = remember(hereAll, accountRows, removal.hidden.size) { hereAll?.let { ids -> (ids + accountRows.map { it.videoId }).count { it !in removal.hidden } } }
    val accountPercent = remember(accountRows) { accountRows.associate { it.videoId to it.percent } }

    val records = remember(merged, removal.hidden.size, query) {
        merged.orEmpty().filter { it.videoId !in removal.hidden && (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
    }
    val days = remember(records) { groupHistoryByDay(records, services.clock.now(), offset) }
    fun summary(r: WatchRecord) = VideoSummary(r.videoId, r.title, r.channelId, "", durationSeconds = (r.durationMs / 1000).takeIf { !r.fromAccount }, isShort = r.isShort)
    fun keyOf(r: WatchRecord): String = if (r.fromAccount) "a-${r.videoId}" else "h-${r.id}"
    // The next page of rows is read before the end is reached, so scrolling does not stop there.
    androidx.compose.runtime.LaunchedEffect(answer, query.isBlank()) {
        if (!more || query.isNotBlank()) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos {}   // the rows just read are laid out first, or their end would still be the old one
        androidx.compose.runtime.snapshotFlow { listState.layoutInfo.let { l -> l.totalItemsCount > 0 && (l.visibleItemsInfo.lastOrNull()?.index ?: 0) >= l.totalItemsCount - AHEAD } }.first { it }
        limit = maxOf(limit, answer.first + PAGE)
    }
    val underBar = com.greenaltambe.vela.ui.nav.LocalTranslucentBars.current
    // Which heading each row sits under, by the row's key.
    val headings: Map<Any, String> = remember(days) {
        buildMap { days.forEach { day -> day.records.forEach { put(keyOf(it), day.label) } } }
    }
    fun toggle(id: String) { if (id in selected) selected.remove(id) else selected.add(id) }
    fun delete(ids: List<String>) {
        selected.clear()
        val account = services.activeId
        val history = services.history
        services.accountHistory.noteRemovals(ids)
        removal.remove(ids, historyRemovedText(services, ids.size), onUndo = { services.accountHistory.forgetRemovals(ids, account) }) {
            if (ids.size >= 10) services.syncService.markIntentionalDelete()
            services.database.transaction { ids.forEach(history::deleteVideo) }
            if (services.activeId == account) removeFromYouTubeHistory(services, ids, toasts)
        }
    }

    LibraryScaffold(
        "History", modifier, subtitle = total?.let { if (it == 1) "1 video" else "$it videos" }, onBack = { navigator.back() }, listTag = "history.list", state = listState,
        headingOf = { headings[it] }, videos = true,
        barActions = { IconButton(onClick = { searching = !searching; if (!searching) query = "" }, modifier = Modifier.testTag("history.search")) { Icon(AppIcons.search, "Search history") } },
        menu = buildList {
            if (services.reads != null && signedIn && services.accountHistory.mode() != AccountHistorySync.OFF)
                add(PageAction("Update from YouTube account", "history.loadAccount") {
                    askedHere = true
                    scope.launch { services.accountHistory.sync() }
                })
            add(PageAction("Clear all", "history.clear") { confirmClear = true })
        },
        selectionCount = selected.size, onClearSelection = { selected.clear() },
        selectionActions = {
            IconButton(onClick = { selected.clear(); selected.addAll(records.map { it.videoId }.distinct()) }, modifier = Modifier.testTag("history.selectAll")) { Icon(AppIcons.check, "Select all") }
        },
        selectionBar = buildList {
            add(SelectionAction("Save", AppIcons.save, "history.saveSelected") { saveFor = records.filter { it.videoId in selected }.map(::summary).distinctBy { it.id } })
            if (services.downloads != null) add(SelectionAction("Download", AppIcons.download, "history.downloadSelected") { downloadFor = records.filter { it.videoId in selected }.map(::summary).distinctBy { it.id } })
            add(SelectionAction("Remove", AppIcons.delete, "history.deleteSelected", destructive = true) { delete(selected.toList()) })
        },
    ) { columns ->
        if (searching) item(key = "search") {
            com.greenaltambe.vela.ui.components.VelaSearchField(query, { query = it }, {}, Modifier.fillMaxWidth().padding(bottom = Spacing.sm), placeholder = "Search your history", focusRequester = searchFocus)
        }
        if (syncStatus is HistorySyncStatus.Running) mediaItems(listOf("account-loading"), columns, { it }, "skeleton") { MediaRowSkeleton() }
        if (syncStatus is HistorySyncStatus.Failed) item(key = "account-failed") { AccountNote("Could not read your YouTube history right now.", "history.accountFailed") }
        else if (askedHere && syncStatus is HistorySyncStatus.Done)
            item(key = "account-done") { AccountNote("${accountRows.size} on your account, ${accountRows.count { it.videoId in hereIds }} also watched here.", "history.accountDone") }
        if (loaded == null || (records.isEmpty() && answer.first < reach)) mediaItems((0 until 5).toList(), columns, { "sk-$it" }, "skeleton") { MediaRowSkeleton() }
        else if (records.isEmpty()) item(key = "empty") { EmptyState(if (query.isBlank()) "Nothing watched yet." else "Nothing in your history matches \"$query\".") }
        days.forEach { day ->
            listHeading("day-${day.label}", underBar) { DayLabel(day.label) }
            mediaItems(day.records, columns, { keyOf(it) }, "history") { r ->
                HistoryRow(services, r, if (r.fromAccount) accountPercent[r.videoId]?.let { it / 100f } else progress[r.videoId], r.videoId in selected, selected.isNotEmpty(), { toggle(r.videoId) },
                    onOpen = { navigator.openFrom(records.map(::summary).distinctBy { it.id }, summary(r), com.greenaltambe.vela.ui.nav.ShortsFrom("History", com.greenaltambe.vela.ui.nav.ShortsFrom.LIST)) },
                    onRemove = { delete(listOf(r.videoId)) })
            }
        }
        if (loaded != null && query.isBlank()) {
            if (more) mediaItems(listOf("loading-older"), columns, { it }, "skeleton") { MediaRowSkeleton() }
            else if (accountRows.isNotEmpty() && services.accountHistory.hasOlder()) item(key = "load-older-account") {
                val busy = syncStatus is HistorySyncStatus.Running
                VelaButton(if (busy) "Loading…" else "Load older from YouTube", {
                    scope.launch { if (services.accountHistory.loadOlder() is HistorySyncStatus.Failed) toasts.show("Could not read your YouTube history right now.") }
                }, Modifier.testTag("history.olderAccount"), ButtonKind.TEXT, enabled = !busy)
            }
        }
    }

    if (confirmClear) VelaDialog(
        "Clear all watch history?", { confirmClear = false },
        VelaAction("Clear", destructive = true, tag = "history.clearConfirm") { services.syncService.markIntentionalDelete(); services.history.clear(); services.accountHistory.clearHere(); revision++; confirmClear = false },
        text = if (services.syncService.config.value.isSetUp && com.greenaltambe.vela.sync.SyncKind.HISTORY in services.syncService.config.value.kinds) "This clears your watch history here and, through Sync, on your other devices too. Automatic backups keep the last copies." else if (accountRows.isNotEmpty()) "This clears the list in Vela. Your history on YouTube stays." else "This only removes the history on this device.",
    )
    saveFor?.let { list -> SaveManySheet(services, list, onDismiss = { saveFor = null; selected.clear() }) }
    downloadFor?.let { list -> DownloadDialog(services, list, onDismiss = { downloadFor = null; selected.clear() }) }
}

/** A status line about reading the account's history: one quiet notice inside the list, never a popup. */
@Composable
private fun AccountNote(text: String, tag: String) {
    VelaNotice(text, Modifier.padding(vertical = Spacing.xs).testTag(tag))
}

/** Rows of this device's history read at a time, and how many rows before the end the next ones are asked for. */
private const val PAGE = 500
private const val AHEAD = 60

/** All of them: "Load older" adds to them a thousand at a time, and the rows are small. */
private const val ACCOUNT_ROWS = 1_000_000L

/** A day label that stays at the top while its rows scroll: a small tonal pill. [floating] over the rows, it is the pill alone, without the strip behind it. */
@Composable
internal fun DayLabel(text: String, modifier: Modifier = Modifier, floating: Boolean = false) {
    Box(modifier.fillMaxWidth().then(if (floating) Modifier else Modifier.pageGround()).padding(vertical = Spacing.xs)) {
        Text(
            text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1,
            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
    }
}

@Composable
private fun HistoryRow(
    services: AppServices, r: WatchRecord, watched: Float?, selected: Boolean, selecting: Boolean,
    toggle: () -> Unit, onOpen: () -> Unit, onRemove: () -> Unit,
) {
    val v = VideoSummary(r.videoId, r.title, r.channelId, "", durationSeconds = (r.durationMs / 1000).takeIf { !r.fromAccount }, isShort = r.isShort)
    // A right click on the row opens the same menu as its three dots.
    val request = remember { CardMenuRequest() }
    CompositionLocalProvider(LocalCardMenuRequest provides request) {
        MediaRow(
            r.title, "https://i.ytimg.com/vi/${r.videoId}/mqdefault.jpg",
            onClick = { if (selecting) toggle() else onOpen() }, onLongClick = toggle,
            duration = if (r.fromAccount) null else com.greenaltambe.vela.ui.components.formatDuration(r.durationMs / 1000), progress = watched, selected = selected,
            supporting = listOf(if (r.fromAccount) "Watched on YouTube" else com.greenaltambe.vela.ui.components.formatAge(r.watchedAt, services.clock.now())?.let { "Watched $it" } ?: ""),
            modifier = Modifier.opensMenu(request).testTag("history.row"),
            trailing = { VideoMenu(services, v, onRemoveFromHistory = onRemove, button = { label, show -> com.greenaltambe.vela.ui.designsystem.VelaMoreButton(label, show, Modifier.testTag("history.rowMenu")) }) },
        )
    }
}
