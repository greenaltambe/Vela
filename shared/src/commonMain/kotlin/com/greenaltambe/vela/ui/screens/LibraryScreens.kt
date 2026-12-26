@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.PlaylistResult
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.PlaylistListSort
import com.greenaltambe.vela.data.PlaylistSummary
import com.greenaltambe.vela.data.PlaylistSync
import com.greenaltambe.vela.data.WatchRecord
import com.greenaltambe.vela.data.sortPlaylists
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.playlistLink
import com.greenaltambe.vela.ui.components.CardMenuRequest
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.components.opensMenu
import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import com.greenaltambe.vela.ui.designsystem.VelaRowEnd
import com.greenaltambe.vela.ui.designsystem.VelaTextField
import com.greenaltambe.vela.ui.designsystem.largeText
import com.greenaltambe.vela.ui.layout.LocalCardSizing
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.LocalTopBarInset
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.nav.barPadding
import com.greenaltambe.vela.ui.platform.LocalShare
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.launch

/** A tappable row with a title and an optional second line; at least 48 dp tall. */
@Composable
fun ListRow(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = Spacing.minTouch).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(Modifier.weight(1f).padding(vertical = Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

/** The Library page: three shortcuts, what was watched lately, and the playlists, with Watch later as a shortcut of its own because it is the one list everyone has. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    var localRevision by remember { mutableStateOf(0) }
    val revision = localRevision + playlistRevision(services)
    val settingsRevision by services.settings.revision.collectAsState()
    val order = remember(settingsRevision) { services.settings.resolve(Settings.libraryPlaylistOrder) }
    val everything = remember(revision, order) { sortPlaylists(services.playlists.all(), order) }
    val watchLater = everything.firstOrNull { it.isWatchLater }
    // Liked videos stays first; the rest follow the chosen order.
    val playlists = remember(everything) { everything.filter { !it.isWatchLater }.sortedBy { if (it.remoteId == "LL") 0 else 1 } }
    var creating by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf<PlaylistSummary?>(null) }
    var renaming by remember { mutableStateOf<PlaylistSummary?>(null) }
    var deleting by remember { mutableStateOf<PlaylistSummary?>(null) }
    var menuFor by remember { mutableStateOf<PlaylistSummary?>(null) }
    var downloadFor by remember { mutableStateOf<List<VideoSummary>?>(null) }
    var syncBusy by remember { mutableStateOf(false) }
    var syncFailure by remember { mutableStateOf<String?>(null) }
    // How many videos the last "Sync now" on this page brought in; null before one.
    var broughtIn by remember { mutableStateOf<Int?>(null) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val compact = LocalWindowSize.current == WindowSizeClass.COMPACT
    val toasts = LocalUndoToasts.current

    // Recently watched, for the row under the shortcuts: read off the main thread, a skeleton-less empty row until it answers.
    val recent: List<WatchRecord> = rememberAsync(revision, keepWhileLoading = true, first = { emptyList<WatchRecord>() }, compute = { services.history.recent(60).distinctBy { it.videoId }.take(14) })

    val signedIn = services.reads != null && services.accounts.active.value.isSignedIn
    fun syncNow() {
        syncBusy = true; syncFailure = null; broughtIn = null
        scope.launch { val r = services.playlistService.syncNow(); syncBusy = false; syncFailure = r.failure; broughtIn = r.added.takeIf { r.failure == null }; localRevision++ }
    }

    // The whole width, from the left (a capped, centred column left empty bands either side of it on a wide desktop window).
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
        LazyVerticalGrid(
            if (compact) GridCells.Fixed(1) else GridCells.Adaptive(minSize = LocalCardSizing.current.libraryMin), Modifier.fillMaxSize().testTag("library.list"),
            contentPadding = barPadding(Spacing.contentPadding),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.sm else Spacing.md),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val tiles = buildList<LibraryTileData> {
                    add(LibraryTileData("History", "On this device", AppIcons.history, "library.history") { navigator.push(Route.History) })
                    if (services.downloads != null) add(LibraryTileData("Downloads", "Saved offline", AppIcons.downloaded, "library.downloads") { navigator.push(Route.Downloads) })
                    if (watchLater != null) add(LibraryTileData("Watch later", countOf(watchLater.itemCount), AppIcons.watchLater, "library.watchLater") { navigator.push(Route.Playlist(watchLater.id)) })
                }
                if (compact && largeText) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { tiles.forEach { LibraryTile(it, false, Modifier.fillMaxWidth()) } }
                else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compact) Spacing.sm else Spacing.md)) { tiles.forEach { LibraryTile(it, compact, Modifier.weight(1f)) } }
            }
            if (recent.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                WatchedShelf("Recently watched", recent, navigator, tag = "library.recent", menu = { v ->
                    // The card does not say that a video is a Short; what the menu notes about it has to.
                    val short = recent.any { it.videoId == v.id && it.isShort }
                    VideoMenu(services, v.copy(isShort = short), onRemoveFromHistory = { removeFromHistory(services, v.id, toasts) { localRevision++ } }, onMarkedWatched = { localRevision++ })
                })
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // With large text the title has its own line, so it is never squeezed out by the chips.
                val title = @Composable { m: Modifier -> Text("Playlists", m.semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                val chips = @Composable {
                    if (playlists.size > 2) SortChip(order, PlaylistListSort.entries, { it.label }, "library.sort") { services.settings.set(Settings.libraryPlaylistOrder, it) }
                    VelaChip(if (compact) "New" else "New playlist", false, { creating = true }, Modifier.testTag("library.newPlaylist"), AppIcons.add)
                }
                if (largeText) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    title(Modifier)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { chips() }
                } else Row(Modifier.fillMaxWidth().heightIn(min = VelaTheme.styles.target), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    title(Modifier.weight(1f)); chips()
                }
            }
            if (signedIn) item(span = { GridItemSpan(maxLineSpan) }) {
                val last = playlists.mapNotNull { it.lastSyncedAt }.maxOrNull()?.let { Instant.fromEpochMilliseconds(it) }
                val waiting = services.playlistService.waitingChanges()
                val message = when {
                    syncBusy -> "Syncing with YouTube"
                    syncFailure != null -> syncFailure!!
                    else -> (formatAge(last, Clock.System.now())?.let { "Synced with YouTube $it" } ?: "Not synced with YouTube yet") + broughtIn?.let { n -> if (n == 0) ", no new videos" else ", $n new video${if (n == 1) "" else "s"}" }.orEmpty() + if (waiting > 0) ", $waiting change${if (waiting == 1) "" else "s"} waiting" else ""
                }
                val action = if (syncBusy) null else VelaAction(if (syncFailure != null) "Try again" else "Sync now", tag = "library.syncAccount") { syncNow() }
                VelaNotice(message, Modifier.testTag("library.syncNote"), action, busy = syncBusy)
            }
            if (playlists.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState("Make one for what you want to find again, or sync the ones on your YouTube account.", Modifier.fillMaxWidth(), "New playlist", { creating = true }, "No playlists yet", AppIcons.playlist)
            }
            gridItems(playlists, key = { it.id }) { p ->
                // The cover is the first video's picture; an empty playlist gets a tonal cover and its icon.
                val cover = remember(p.id, revision) { services.playlists.firstVideoId(p.id) }
                if (compact) PlaylistRow(p, cover, onOpen = { navigator.push(Route.Playlist(p.id)) }, onMenu = { menuFor = p })
                else PlaylistCard(p, cover, onOpen = { navigator.push(Route.Playlist(p.id)) }, onMenu = { menuFor = p })
            }
        }
    }

    libraryError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = LocalTopBarInset.current).padding(horizontal = Spacing.gutter).testTag("library.error")) }
    fun report(r: PlaylistResult, done: String? = null) {
        if (!r.ok) libraryError = r.message else { libraryError = null; (r.message ?: done)?.let { toasts.show(it) } }
        localRevision++
    }
    if (creating) NewPlaylistDialog(services, onDismiss = { creating = false }) { name, synced ->
        creating = false
        scope.launch { report(services.playlistService.create(name, synced)) }
    }
    renaming?.let { p -> NameDialog("Rename playlist", p.name, onDismiss = { renaming = null }) { name ->
        renaming = null
        scope.launch { report(services.playlistService.rename(p.id, name)) }
    } }
    syncing?.let { p -> SyncSettingsDialog(services, p, onDismiss = { syncing = null }) { on ->
        syncing = null
        val done = if (p.isSaved) (if (on) "Saved to your YouTube library" else "Kept on this device") else if (on) "Syncing with YouTube" else "Stopped syncing"
        scope.launch { report(services.playlistService.setSynced(p.id, on), done) }
    } }
    downloadFor?.let { DownloadDialog(services, it, onDismiss = { downloadFor = null }) }
    deleting?.takeIf { it.isSaved }?.let { p -> RemoveSavedDialog(services, p, onDismiss = { deleting = null }) { fromAccount -> deleting = null; scope.launch { report(services.playlistService.delete(p.id, fromAccount)) } } }
    deleting?.takeIf { !it.isSaved }?.let { p ->
        VelaDialog(
            "Delete \"${p.name}\"?", { deleting = null },
            VelaAction("Delete", destructive = true, tag = "library.deleteConfirm") { deleting = null; scope.launch { report(services.playlistService.delete(p.id)) } },
        ) { Text(deleteWarning(p), Modifier.testTag("library.deleteText"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    val share = LocalShare.current
    val clipboard = LocalClipboardManager.current
    menuFor?.let { p ->
        val videos = remember(p.id, revision) { services.playlists.items(p.id).map { it.toSummary() } }
        // Your own playlist on YouTube, or the original of a saved one, has a link; Watch later and Liked videos are nobody else's to open.
        val shareable = p.sourceId ?: p.remoteId?.takeIf { it != "WL" && it != "LL" }
        val close = { menuFor = null }
        val quick = listOfNotNull(
            VelaAction("Play all", AppIcons.play, enabled = videos.isNotEmpty(), tag = "playlist.playAll") { close(); navigator.playAll(videos) },
            VelaAction("Shuffle", AppIcons.shuffle, enabled = videos.size > 1, tag = "playlist.shuffle") { close(); navigator.playAll(videos.shuffled()) },
            if (services.downloads != null) VelaAction("Download", AppIcons.download, enabled = videos.isNotEmpty(), tag = "playlist.download") { close(); downloadFor = videos } else null,
            shareable?.let { remote ->
                VelaAction("Share", AppIcons.share, tag = "playlist.share") {
                    close()
                    val link = playlistLink(remote)
                    if (share != null) share(p.name, link) else { clipboard.setText(AnnotatedString(link)); toasts.show("Link copied") }
                }
            },
        )
        val groups = when {
            p.isSaved -> listOf(
                listOf(VelaAction("Sync settings", AppIcons.cloud, tag = "playlist.syncSettings") { close(); syncing = p }),
                listOf(VelaAction("Remove from library", AppIcons.delete, destructive = true, tag = "playlist.removeSaved") { close(); deleting = p }),
            )
            p.isReadOnly -> emptyList()
            else -> listOf(
                listOfNotNull(
                    VelaAction("Rename", AppIcons.edit, tag = "playlist.rename") { close(); renaming = p },
                    VelaAction("Sync settings", AppIcons.cloud, tag = "playlist.syncSettings") { close(); syncing = p },
                ),
                listOf(VelaAction("Delete", AppIcons.delete, destructive = true, tag = "playlist.delete") { close(); deleting = p }),
            )
        }
        val cover = remember(p.id, revision) { p.coverUrl ?: videos.firstOrNull()?.id?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" } }
        VelaItemMenu(close, quick, groups, Modifier.testTag("library.menu"), title = p.name) { PlaylistSubject(p, cover) }
    }
}

private fun countOf(n: Int) = "$n video${if (n == 1) "" else "s"}"

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    VelaInfoSheet(
        title, onDismiss, Modifier.testTag("library.renameSheet"), form = true,
        actions = listOf(VelaAction("Save", enabled = name.isNotBlank(), tag = "library.nameOk") { onConfirm(name) }, VelaAction("Cancel", onClick = onDismiss)),
    ) { VelaTextField(name, { name = it }, "Name", fieldTag = "library.nameField") }
}

private class LibraryTileData(val title: String, val note: String, val icon: ImageVector, val tag: String, val onClick: () -> Unit)

/** A shortcut of the page: the icon on the palette's circle and its name. [stacked] puts them one over the other, so three share a phone's width; otherwise the name is beside the icon. */
@Composable
private fun LibraryTile(t: LibraryTileData, stacked: Boolean, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.extraLarge
    val icon = @Composable { Box(Modifier.size(44.dp).clip(CircleShape).background(Accent.brush), contentAlignment = Alignment.Center) { Icon(t.icon, null, tint = Accent.onBrush) } }
    val words = @Composable { align: TextAlign ->
        Text(t.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align)
        Text(t.note, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)
    }
    val base = modifier.clip(shape).background(VelaTheme.surfaces.card).clickable(role = Role.Button, onClick = t.onClick).testTag(t.tag)
    if (stacked) Column(base.padding(vertical = Spacing.md, horizontal = Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        icon(); words(TextAlign.Center)
    } else Row(base.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        icon(); Column(Modifier.weight(1f)) { words(TextAlign.Start) }
    }
}

/** What a playlist looks like on its cover: its first video, or a tonal cover with the icon of a list, of Watch later or of liking. */
@Composable
private fun CoverPicture(p: PlaylistSummary, videoId: String?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.clip(VelaTheme.styles.video.shape).background(c.surfaceContainerHighest)) {
        val url = videoId?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(if (p.remoteId == "LL") AppIcons.like else AppIcons.playlist, null, Modifier.align(Alignment.Center).size(28.dp), tint = c.onSurfaceVariant)
        if (url != null) Row(
            Modifier.align(Alignment.BottomEnd).padding(Spacing.xs).clip(MaterialTheme.shapes.extraSmall).background(ExtraColors.mediaScrim).padding(horizontal = Spacing.xs, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(AppIcons.playlist, null, Modifier.size(12.dp), tint = ExtraColors.onMedia)
            Text("${p.itemCount}", style = MaterialTheme.typography.labelSmall, color = ExtraColors.onMedia, maxLines = 1)
        }
    }
}

/** The cover with a second one peeking out behind it: this is a list of videos, not one. */
@Composable
private fun StackedCover(p: PlaylistSummary, videoId: String?, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(16f / 9f)) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth(0.86f).fillMaxHeight().clip(VelaTheme.styles.video.shape).background(MaterialTheme.colorScheme.outlineVariant))
        CoverPicture(p, videoId, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.86f))
    }
}

@Composable
private fun PlaylistDetail(p: PlaylistSummary, modifier: Modifier = Modifier, count: Boolean = true) {
    val failed = p.isSynced && p.syncState == PlaylistSync.ERROR
    val text = if (count) "${countOf(p.itemCount)}, ${playlistState(p)}" else playlistState(p)
    val line = @Composable {
        Text(text, style = MaterialTheme.typography.bodySmall, maxLines = if (largeText) 2 else 1, overflow = TextOverflow.Ellipsis, color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (p.isSynced || p.onAccount) Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { SyncBadge(p); line() }
    else Box(modifier) { line() }
}

/** A playlist in a phone's list: the cover, the name over its count and state, and the three dots. Holding it or a right click opens the same menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistRow(p: PlaylistSummary, coverVideoId: String?, onOpen: () -> Unit, onMenu: () -> Unit) {
    val request = remember { CardMenuRequest() }
    LaunchedEffect(request.count) { if (request.count > 0) onMenu() }
    // The press covers the cover and the name; the three dots are outside it, with a press of their own that may reach past the margin, as on the cards.
    Row(Modifier.fillMaxWidth().opensMenu(request).testTag(ComponentIds.PLAYLIST_ROW), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(VelaTheme.styles.video.pressShape).combinedClickable(role = Role.Button, onLongClickLabel = "Options", onLongClick = onMenu, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.smd),
        ) {
            StackedCover(p, coverVideoId, Modifier.width(LocalCardSizing.current.rowPicture * if (largeText) 0.8f else 1f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = if (largeText) 3 else 2, overflow = TextOverflow.Ellipsis)
                PlaylistDetail(p)
            }
        }
        VelaRowEnd { VelaMoreButton("Playlist options", onMenu) }
    }
}

/** A playlist on a wide screen: the cover over the name, the count and the state, and the three dots. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistCard(p: PlaylistSummary, coverVideoId: String?, onOpen: () -> Unit, onMenu: () -> Unit) {
    val request = remember { CardMenuRequest() }
    LaunchedEffect(request.count) { if (request.count > 0) onMenu() }
    Column(
        Modifier.fillMaxWidth().clip(VelaTheme.styles.video.pressShape).combinedClickable(role = Role.Button, onLongClickLabel = "Options", onLongClick = onMenu, onClick = onOpen).opensMenu(request).testTag(ComponentIds.PLAYLIST_ROW),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        StackedCover(p, coverVideoId, Modifier.fillMaxWidth())
        // The card's rounded press shape cuts its corners, so the last line keeps clear of them.
        Row(Modifier.padding(bottom = Spacing.smd), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(countOf(p.itemCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                PlaylistDetail(p, count = false)
            }
            VelaMoreButton("Playlist options", onMenu)
        }
    }
}

/** What the playlist's menu is about: its cover, its name and where it lives. */
@Composable
private fun PlaylistSubject(p: PlaylistSummary, coverUrl: String?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.smd), verticalAlignment = Alignment.CenterVertically) {
        val id = coverUrl?.substringAfter("/vi/", "")?.substringBefore("/")?.takeIf { it.isNotBlank() }
        if (!largeText) StackedCover(p, id, Modifier.width(VelaTheme.styles.sheet.picture))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(playlistSupporting(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
