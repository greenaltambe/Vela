package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.EmptyState
import androidx.compose.runtime.CompositionLocalProvider
import com.greenaltambe.vela.ui.components.CardMenuRequest
import com.greenaltambe.vela.ui.components.LocalCardMenuRequest
import com.greenaltambe.vela.ui.components.opensMenu
import com.greenaltambe.vela.ui.designsystem.SelectionAction
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.DeferredRemoval
import com.greenaltambe.vela.ui.components.LibraryScaffold
import com.greenaltambe.vela.ui.components.HeaderAction
import com.greenaltambe.vela.ui.components.MediaRow
import com.greenaltambe.vela.ui.components.mediaItems
import com.greenaltambe.vela.ui.components.PLAYLIST_SIDE_BY_SIDE
import com.greenaltambe.vela.ui.components.PlaylistActions
import com.greenaltambe.vela.ui.components.PlaylistHeader
import com.greenaltambe.vela.ui.components.SaveAction
import com.greenaltambe.vela.ui.components.PageAction
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * One playlist of the library: the library page frame, the playlist header (beside the list on a wide window), then the videos as [MediaRow]s. Long
 * press selects (Remove, Download act on all selected); a row's menu moves it or removes it; every removal shows Undo. A saved playlist (somebody
 * else's) can only be played, copied, shared and removed; opening it brings its copy up to date.
 */
@Composable
fun PlaylistScreen(services: AppServices, navigator: Navigator, playlistId: Long, modifier: Modifier = Modifier) {
    var localRevision by remember { mutableStateOf(0) }
    val revision = localRevision + playlistRevision(services)
    val scope = rememberCoroutineScope()
    val toasts = LocalUndoToasts.current
    val removal = remember { DeferredRemoval<String>(scope, toasts) }
    val selected = remember { mutableStateListOf<String>() }
    val summary = remember(revision) { services.playlists.all().firstOrNull { it.id == playlistId } }
    val items = remember(revision) { services.playlists.items(playlistId) }
    val synced = summary?.isSynced == true
    val readOnly = summary?.isReadOnly == true
    val saved = summary?.takeIf { it.isSaved }
    val reading = playlistId in services.playlistService.refreshing.collectAsState().value
    var removingSaved by remember { mutableStateOf(false) }
    var addFor by remember { mutableStateOf<List<VideoSummary>?>(null) }
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    LaunchedEffect(playlistId, saved != null) { if (saved != null) services.playlistService.launch { services.playlistService.refreshSavedIfStale(playlistId) } }
    addFor?.let { SaveManySheet(services, it, onDismiss = { addFor = null }) }
    var overflowOpen by remember { mutableStateOf(false) }
    var syncOpen by remember { mutableStateOf(false) }
    val notOnYouTube = remember(items) { items.filter { it.rowState == com.greenaltambe.vela.data.RowState.OVERFLOW }.map { it.videoId }.toSet() }
    // In playlist order, for moving videos; the page shows them as this playlist is sorted (and Play all, Shuffle, Download follow the page).
    val all = remember(items) { items.map { it.toSummary() } }
    val sort = summary?.sort ?: com.greenaltambe.vela.data.PlaylistVideoSort.PLAYLIST
    val sorted = remember(items, sort) {
        val watched = if (sort == com.greenaltambe.vela.data.PlaylistVideoSort.UNWATCHED) services.history.watchedPercents() else emptyMap()
        com.greenaltambe.vela.data.sortVideos(items, sort, com.greenaltambe.vela.data.ResumeRule.FINISHED_PERCENT) { watched[it] }.map { it.toSummary() }
    }
    // "Most popular" needs the views of every video: the ones not known here are read, and what still has none is said to come last.
    val noViews = if (sort == com.greenaltambe.vela.data.PlaylistVideoSort.POPULAR) items.count { it.viewCount == null } else 0
    var viewsProblem by remember(playlistId) { mutableStateOf<String?>(null) }
    fun readViews() { viewsProblem = null; services.playlistService.launch { viewsProblem = services.playlistService.readMissingViews(playlistId)?.takeIf { !it.ok }?.message } }
    LaunchedEffect(playlistId, noViews > 0) { if (noViews > 0) readViews() }
    val videos = sorted.filter { it.id !in removal.hidden }
    var downloadFor by remember { mutableStateOf<List<VideoSummary>?>(null) }
    downloadFor?.let { DownloadDialog(services, it, onDismiss = { downloadFor = null; selected.clear() }) }
    val extras = rememberCardExtras(services, all)

    // Watch later keeps what is still to be watched: the videos seen to the end can go in one step.
    val finished = remember(all, revision) {
        if (summary?.isWatchLater != true) emptyList()
        else services.history.watchedPercents().let { seen -> all.filter { (seen[it.id] ?: 0) >= com.greenaltambe.vela.data.ResumeRule.FINISHED_PERCENT }.map { it.id } }
    }
    fun toggle(id: String) { if (id in selected) selected.remove(id) else selected.add(id) }
    fun remove(ids: List<String>) {
        selected.clear()
        removal.remove(ids, if (ids.size == 1) "Removed from playlist" else "Removed ${ids.size} from playlist") {
            services.playlistService.launch { val r = services.playlistService.remove(playlistId, ids); if (!r.ok) toasts.show(r.message ?: "Could not remove it"); localRevision++ }
        }
    }

    overflowOpen.takeIf { it }?.let { summary?.let { s -> OverflowDialog(services, s, onDismiss = { overflowOpen = false }) { r -> overflowOpen = false; toasts.show(r.message ?: "Done"); localRevision++ } } }
    if (syncOpen && summary != null) SyncSettingsDialog(services, summary, onDismiss = { syncOpen = false }) { on ->
        syncOpen = false
        val done = if (saved != null) (if (on) "Saved to your YouTube library" else "Kept on this device") else if (on) "Syncing with YouTube" else "Stopped syncing"
        services.playlistService.launch { val r = services.playlistService.setSynced(playlistId, on); toasts.show(r.message ?: if (r.ok) done else "Could not change it"); localRevision++ }
    }

    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    if (removingSaved && saved != null) RemoveSavedDialog(services, saved, onDismiss = { removingSaved = false }) { fromAccount ->
        removingSaved = false
        scope.launch {
            val r = services.playlistService.delete(playlistId, fromAccount)
            toasts.show(r.message ?: if (r.ok) "Removed from your library" else "Could not remove it")
            if (r.ok) navigator.back()
        }
    }
    // The original of a saved playlist, or your own playlist on YouTube, has a link; Watch later and Liked videos are nobody else's to open.
    val shareable = saved?.sourceId ?: summary?.remoteId?.takeIf { it != "WL" && it != "LL" }
    val header: @Composable (Boolean) -> Unit = { beside ->
        PlaylistHeader(
            compact = !beside,
            title = if (beside) null else summary?.name,
            facts = if (beside) null else "${videos.size} video${if (videos.size == 1) "" else "s"}" + (summary?.takeIf { it.isSynced || it.isSaved }?.let { ", " + playlistState(it).substringBefore(" · ") } ?: ""),
            coverIcon = if (summary?.isWatchLater == true) AppIcons.of(com.greenaltambe.vela.ui.theme.IconSlot.WATCH_LATER, false) else null,
            coverUrl = saved?.coverUrl ?: videos.firstOrNull()?.let { "https://i.ytimg.com/vi/${it.id}/hqdefault.jpg" },
            owner = saved?.ownerName,
            onOwner = saved?.ownerChannelId?.let { id -> { navigator.push(Route.Channel(id, saved.ownerName.orEmpty())) } },
            actions = PlaylistActions(
                playAll = HeaderAction(videos.isNotEmpty()) { navigator.playAll(videos) },
                shuffle = HeaderAction(videos.size > 1) { navigator.playAll(videos.shuffled()) },
                download = if (services.downloads != null) HeaderAction(videos.isNotEmpty()) { downloadFor = videos } else null,
                share = shareable?.let { remote ->
                    HeaderAction {
                        val link = com.greenaltambe.vela.library.playlistLink(remote)
                        if (share != null) share(summary?.name ?: "Playlist", link)
                        else { clipboard.setText(androidx.compose.ui.text.AnnotatedString(link)); toasts.show(if (saved != null) "Link copied" else "Link copied. A private playlist opens only for you.") }
                    }
                },
                save = saved?.let { SaveAction(true) { removingSaved = true } },
                menu = saved?.sourceId?.let { source ->
                    buildList {
                        if (videos.isNotEmpty()) add(PageAction("Add all to a playlist", "playlist.addAll") { addFor = videos })
                        add(PageAction("Open in browser", "playlist.openInBrowser") { runCatching { uri.openUri(com.greenaltambe.vela.library.playlistLink(source)) } })
                        add(PageAction("Refresh", "playlist.refresh") { services.playlistService.launch { val r = services.playlistService.refreshSaved(playlistId); toasts.show(r.message ?: "Up to date") } })
                    }
                }.orEmpty(),
            ),
            modifier = Modifier.padding(bottom = Spacing.sm),
        )
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val beside = maxWidth >= PLAYLIST_SIDE_BY_SIDE
        LibraryScaffold(
            summary?.name ?: "Playlist", Modifier, subtitle = "${videos.size} video${if (videos.size == 1) "" else "s"}" + (summary?.takeIf { it.isSynced || it.isSaved }?.let { " · " + playlistSupporting(it).substringBefore(" · ") } ?: ""), onBack = { navigator.back() }, listTag = "playlist.list", videos = true,
            menu = buildList {
                if (services.downloads != null && videos.isNotEmpty()) add(PageAction("Download all", "playlist.downloadAll") { downloadFor = videos })
                if (summary?.isWatchLater == true && finished.isNotEmpty()) add(PageAction("Remove videos you finished", "playlist.removeFinished") { remove(finished) })
                if (summary != null && (!readOnly || summary.isSaved)) add(PageAction("Sync settings", "playlist.syncSettings") { syncOpen = true })
                if (synced) add(PageAction(if (summary?.syncState == com.greenaltambe.vela.data.PlaylistSync.ERROR) "Retry sync" else "Sync now", "playlist.syncNow") {
                    services.playlistService.launch { val r = if (summary?.syncState == com.greenaltambe.vela.data.PlaylistSync.ERROR) services.playlistService.retry(playlistId) else services.playlistService.syncPlaylist(playlistId); toasts.show(r.message ?: if (r.ok) "Synced" else "Could not sync"); localRevision++ }
                })
            },
            side = if (beside) ({ header(true) }) else null,
            selectionCount = selected.size, onClearSelection = { selected.clear() },
            selectionActions = {
                IconButton(onClick = { selected.clear(); selected.addAll(videos.map { it.id }) }, modifier = Modifier.testTag("playlist.selectAll")) { Icon(AppIcons.check, "Select all") }
            },
            selectionBar = buildList {
                add(SelectionAction("Save", AppIcons.save, "playlist.saveSelected") { addFor = videos.filter { it.id in selected } })
                if (services.downloads != null) add(SelectionAction("Download", AppIcons.download, "playlist.downloadSelected") { downloadFor = videos.filter { it.id in selected } })
                if (!readOnly) add(SelectionAction("Remove", AppIcons.delete, "playlist.removeSelected", destructive = true) { remove(selected.toList()) })
            },
        ) { columns ->
            if (!beside) item(key = "actions") { header(false) }
            if (summary != null && synced) {
                val err = summary.syncState == com.greenaltambe.vela.data.PlaylistSync.ERROR
                if (err || summary.pendingCount > 0 || summary.syncState == com.greenaltambe.vela.data.PlaylistSync.LINKING) item(key = "syncstate") {
                    VelaNotice(
                        if (err) "Sync failed: ${summary.syncError ?: "try again"}" else if (summary.syncState == com.greenaltambe.vela.data.PlaylistSync.LINKING) "Syncing, ${summary.pendingCount} left" else "${summary.pendingCount} change${if (summary.pendingCount == 1) "" else "s"} waiting to sync",
                        Modifier.padding(bottom = Spacing.sm).testTag("playlist.syncState"),
                        if (err) VelaAction("Retry", tag = "playlist.retry") {
                            services.playlistService.launch { val r = services.playlistService.retry(playlistId); toasts.show(r.message ?: if (r.ok) "Synced" else "Could not sync"); localRevision++ }
                        } else null,
                        busy = summary.syncState == com.greenaltambe.vela.data.PlaylistSync.LINKING,
                    )
                }
                if (summary.overflowCount > 0) item(key = "overflow") {
                    VelaNotice(
                        "${summary.overflowCount} video${if (summary.overflowCount == 1) "" else "s"} did not fit on YouTube (its limit is ${com.greenaltambe.vela.data.YOUTUBE_PLAYLIST_LIMIT}). They are kept here.",
                        Modifier.padding(bottom = Spacing.sm).testTag("playlist.overflowNote"),
                        VelaAction("Add the rest to another playlist", tag = "playlist.overflowAction") { overflowOpen = true },
                    )
                }
            }
            if (saved?.unavailableSince != null) item(key = "unavailable") {
            VelaNotice("This playlist is no longer available on YouTube. This is the copy kept here.", Modifier.padding(bottom = Spacing.sm).testTag("playlist.unavailable"))
        }
        if (all.size > 1) item(key = "sort") {
            SortChip(sort, com.greenaltambe.vela.data.PlaylistVideoSort.entries, { it.label }, "playlist.sort", Modifier.padding(bottom = Spacing.sm)) {
                services.playlists.setSort(playlistId, it); localRevision++
            }
        }
        if (noViews > 0) item(key = "views") {
            val last = if (noViews == 1) "1 video has no view count and comes last." else "$noViews videos have no view count and come last."
            VelaNotice(
                if (reading) "Reading view counts…" else listOfNotNull(viewsProblem, last).joinToString(" "),
                Modifier.padding(bottom = Spacing.sm).testTag("playlist.views"),
                if (!reading && viewsProblem != null) VelaAction("Retry", tag = "playlist.viewsRetry") { readViews() } else null,
                busy = reading,
            )
        }
        if (videos.isEmpty()) item(key = "empty") {
            EmptyState(if (saved == null) "This playlist is empty. Add videos from the ⋮ menu on any video." else if (reading) "Reading the playlist…" else "No videos here yet. Choose Refresh to read it from YouTube.")
        }
            mediaItems(videos, columns, { "p-${it.id}" }, "video") { v ->
                val position = all.indexOfFirst { it.id == v.id }
                val ordered = sort == com.greenaltambe.vela.data.PlaylistVideoSort.PLAYLIST
                // This page's own actions on a video: where it stands in a playlist of your own, and taking it out.
                val moves = buildList {
                    if (summary?.isLocal == true && !ordered && all.size > 1) add(VelaAction("Show playlist order", AppIcons.arrowUp, supporting = "Sorted by ${sort.label.lowercase()}, so videos cannot be moved", tag = "playlist.showOrder") { services.playlists.setSort(playlistId, com.greenaltambe.vela.data.PlaylistVideoSort.PLAYLIST); localRevision++ })
                    if (ordered && summary?.isLocal == true && position > 1) add(VelaAction("Move to top", AppIcons.arrowUp, tag = "playlist.moveTop") { services.playlists.move(playlistId, position, 0); localRevision++ })
                    if (ordered && summary?.isLocal == true && position > 0) add(VelaAction("Move up", AppIcons.arrowUp, tag = "playlist.moveUp") { services.playlists.move(playlistId, position, position - 1); localRevision++ })
                    if (ordered && summary?.isLocal == true && position < all.lastIndex) add(VelaAction("Move down", AppIcons.arrowDown, tag = "playlist.moveDown") { services.playlists.move(playlistId, position, position + 1); localRevision++ })
                }
                val request = remember { CardMenuRequest() }
                CompositionLocalProvider(LocalCardMenuRequest provides request) {
                    MediaRow(
                        v.title, v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/mqdefault.jpg",
                        onClick = { if (selected.isNotEmpty()) toggle(v.id) else navigator.openFrom(videos, v, com.greenaltambe.vela.ui.nav.ShortsFrom(summary?.name ?: "Playlist", com.greenaltambe.vela.ui.nav.ShortsFrom.LIST)) }, onLongClick = { toggle(v.id) },
                        duration = com.greenaltambe.vela.ui.components.formatDuration(v.durationSeconds), progress = extras(v).watched, selected = v.id in selected,
                        supporting = listOfNotNull(v.channelName.takeIf { it.isNotBlank() }, com.greenaltambe.vela.ui.components.formatViews(v.viewCount), "Not on YouTube".takeIf { v.id in notOnYouTube }),
                        modifier = Modifier.opensMenu(request).testTag("playlist.row"),
                        trailing = {
                            VideoMenu(
                                services, v, before = moves,
                                last = if (readOnly) emptyList() else listOf(VelaAction("Remove from playlist", AppIcons.delete, destructive = true, tag = "playlist.remove") { remove(listOf(v.id)) }),
                                button = { label, show -> com.greenaltambe.vela.ui.designsystem.VelaMoreButton(label, show, Modifier.testTag("playlist.itemMenu")) },
                            )
                        },
                    )
                }
            }
        }
    }
}
