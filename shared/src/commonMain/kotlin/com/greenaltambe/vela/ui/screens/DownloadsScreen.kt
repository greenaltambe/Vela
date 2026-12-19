@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import com.greenaltambe.vela.ui.components.CardMenuRequest
import com.greenaltambe.vela.ui.components.LocalCardMenuRequest
import com.greenaltambe.vela.ui.components.opensMenu
import com.greenaltambe.vela.ui.designsystem.SelectionAction
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.components.listHeading
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.ui.components.EmptyState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.DownloadState
import com.greenaltambe.vela.downloads.DownloadItem
import com.greenaltambe.vela.downloads.DownloadRequest
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.SectionHeader
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.rememberFolderPicker

/** 1536 -> "1.5 KB", 3_400_000 -> "3.2 MB". */
fun formatBytes(bytes: Long): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble(); var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    val tenths = (v * 10).toLong()
    return (if (i == 0 || tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}") + " " + units[i]
}

/** Quality choices of the download dialog; null is "best available". */
val DownloadHeights: List<Int?> = listOf(null, 2160, 1440, 1080, 720, 480, 360)

/** What to download, for one or many videos, in the form of the other menus: the quality, three switches and Download. Defaults come from the download settings. */
@Composable
fun DownloadDialog(services: AppServices, videos: List<VideoSummary>, /** A download these choices take the place of. */ replaces: Long? = null, onDismiss: () -> Unit) {
    val downloads = services.downloads ?: return
    var audioOnly by remember { mutableStateOf(services.settings.resolve(Settings.downloadsAudioOnlyDefault)) }
    var preferAvc by remember { mutableStateOf(services.settings.resolve(Settings.downloadsPreferAvc)) }
    var subtitles by remember { mutableStateOf(services.settings.resolve(Settings.downloadsSubtitles)) }
    var height by remember { mutableStateOf(services.settings.resolve(Settings.downloadsDefaultQuality).height) }
    fun name(h: Int?) = if (h == null) "Best" else "${h}p"

    val title = if (videos.size == 1) "Download" else "Download ${videos.size} videos"
    val start = VelaAction("Download", AppIcons.download, supporting = if (services.isPrivate) "Downloads stay in your library after incognito." else null, tag = "download.confirm") {
        services.player?.onBeforePlayback() // asks for the notification permission once on Android; no-op elsewhere
        replaces?.let { downloads.manager.remove(it) }
        videos.forEach { downloads.manager.enqueue(DownloadRequest(it, audioOnly = audioOnly, maxHeight = height, preferAvc = preferAvc, subtitles = subtitles, incognito = services.isPrivate)) }
    }
    val qualities = VelaActionPage("Quality", listOf(DownloadHeights.map { h -> VelaAction(name(h), selected = h == height, stays = true, tag = "download.quality.${h ?: "best"}") { height = h } }))
    com.greenaltambe.vela.ui.designsystem.VelaItemMenu(
        onDismiss, emptyList(),
        listOf(
            listOfNotNull(
                if (audioOnly) null else VelaAction("Quality", AppIcons.quality, value = name(height), page = qualities, tag = "download.quality"),
                VelaAction("Sound only", AppIcons.audioTrack, "A much smaller file", checked = audioOnly, tag = "download.audioOnly") { audioOnly = !audioOnly },
                VelaAction("Subtitles", AppIcons.captions, "Kept for watching offline", checked = subtitles, tag = "download.subtitles") { subtitles = !subtitles },
                if (audioOnly) null else VelaAction("Prefer H.264", AppIcons.tune, "Plays on every device", checked = preferAvc, tag = "download.preferAvc") { preferAvc = !preferAvc },
            ),
        ),
        Modifier.testTag("download.sheet"), title = title, main = start,
    ) { if (videos.size == 1) com.greenaltambe.vela.ui.designsystem.VelaVideoSubject(videos.first()) else Text(title, style = MaterialTheme.typography.titleMedium) }
}

/**
 * Downloads: the same page frame and rows as History. The storage line (used, free, the cap) is the subtitle with a slim wavy bar under the bar; the
 * folder, the automatic downloads and the download settings are in the menu. Rows are grouped (downloading, waiting, saved), one button does what
 * the state needs (pause, resume, retry), and everything else, Delete included, is in the row's menu or, for several at once, in the selection bar.
 * A delete shows Undo: the row is hidden at once and the files are removed after the toast.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val downloads = services.downloads
    if (downloads == null) { EmptyState("Downloads are not available on this platform.", modifier); return }
    val manager = downloads.manager
    val items by manager.items.collectAsState()
    val waiting by manager.waiting.collectAsState()
    val settingsRevision by services.settings.revision.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val removal = remember { com.greenaltambe.vela.ui.components.DeferredRemoval<Long>(scope, toasts) }
    val selected = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    val chooseFolder = rememberFolderPicker { path -> if (path != null) services.settings.set(Settings.downloadsFolder, path) }

    val storage = remember(settingsRevision) { downloads.storage() }
    val used = remember(items) { downloads.repo.completedBytes() }
    val free = remember(items, settingsRevision) { storage.freeBytes() }
    val cap = services.settings.resolve(Settings.downloadsStorageCapGb)
    val total = used + (free ?: 0L)
    val fraction = if (cap > 0) used / (cap * 1024.0 * 1024 * 1024) else if (total > 0) used.toDouble() / total else 0.0
    val subtitle = listOfNotNull("${formatBytes(used)} used", free?.let { "${formatBytes(it)} free" }, if (cap > 0) "cap ${cap.toInt()} GB" else null).joinToString(" · ")

    val visible = items.filter { it.id !in removal.hidden }
    // What needs you (a failed or paused video) comes first: the state is what the page is for.
    val needs = visible.filter { it.state == DownloadState.PAUSED || it.state == DownloadState.FAILED }
    val running = visible.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.MERGING }
    val queued = visible.filter { it.state == DownloadState.QUEUED }
    val done = visible.filter { it.state == DownloadState.COMPLETED }
    fun toggle(id: Long) { if (id in selected) selected.remove(id) else selected.add(id) }
    fun delete(ids: List<Long>) {
        selected.clear()
        removal.remove(ids, if (ids.size == 1) "Download deleted" else "${ids.size} downloads deleted") { ids.forEach { manager.remove(it) } }
    }

    val underBar = com.greenaltambe.vela.ui.nav.LocalTranslucentBars.current
    val groups = listOf("Needs you" to needs, "Downloading" to running, "Waiting" to queued, "Saved" to done)
    val savedVideos = remember(done) { done.map { VideoSummary(it.videoId, it.title, it.channelId, "") } }
    val watched = rememberCardExtras(services, savedVideos)
    val table = com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT
    com.greenaltambe.vela.ui.components.LibraryScaffold(
        "Downloads", modifier, subtitle = subtitle, onBack = { navigator.back() }, listTag = "downloads.list",
        headingOf = { key -> groups.firstOrNull { (_, rows) -> rows.any { "d-${it.id}" == key } }?.first },
        menu = buildList {
            add(com.greenaltambe.vela.ui.components.PageAction("Download settings", "downloads.openSettings") { navigator.push(Route.SettingsPage("downloads")) })
            add(com.greenaltambe.vela.ui.components.PageAction("Automatic downloads", "downloads.rules") { navigator.push(Route.DownloadRules) })
            add(com.greenaltambe.vela.ui.components.PageAction("Change folder", "downloads.chooseFolder") { chooseFolder() })
            if (services.settings.resolve(Settings.downloadsFolder).isNotEmpty()) add(com.greenaltambe.vela.ui.components.PageAction("Use the default folder", "downloads.defaultFolder") { services.settings.set(Settings.downloadsFolder, "") })
        },
        selectionCount = selected.size, onClearSelection = { selected.clear() },
        selectionActions = {
            androidx.compose.material3.IconButton(onClick = { selected.clear(); selected.addAll(visible.map { it.id }) }, modifier = Modifier.testTag("downloads.selectAll")) { androidx.compose.material3.Icon(AppIcons.check, "Select all") }
        },
        selectionBar = listOf(SelectionAction("Delete", AppIcons.delete, "downloads.deleteSelected", destructive = true) { delete(selected.toList()) }),
    ) {
        item(key = "storage-bar") {
            val over = cap > 0 && used > cap * 1024L * 1024 * 1024
            Column(
                Modifier.fillMaxWidth().padding(bottom = Spacing.sm).clip(VelaTheme.styles.field.shape).background(VelaTheme.surfaces.field).padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(if (cap > 0) "${formatBytes(used)} of your ${cap.toInt()} GB limit" else "${formatBytes(used)} used", style = MaterialTheme.typography.titleSmall)
                androidx.compose.material3.LinearWavyProgressIndicator(
                    progress = { fraction.toFloat().coerceIn(0.02f, 1f) },
                    modifier = Modifier.fillMaxWidth().testTag("downloads.storage"),
                    color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
                free?.let { Text("${formatBytes(it)} free on this device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        // Why nothing is moving: one quiet line, with Use mobile data when Wi-Fi is the reason. Download settings is in the three dots.
        waiting?.let { why ->
            item(key = "waiting") {
                VelaNotice(
                    why, Modifier.padding(bottom = Spacing.sm).testTag("downloads.waiting"),
                    if (why.contains("Wi-Fi")) VelaAction("Use mobile data", tag = "downloads.allowMobile") { services.settings.set(Settings.downloadsWifiOnly, false) }
                    else VelaAction("Settings", tag = "downloads.settings") { navigator.push(Route.SettingsPage("downloads", highlight = Settings.downloadsWifiOnly.key)) },
                )
            }
        }
        if (visible.isEmpty()) item(key = "empty") { EmptyState("Nothing downloaded yet. Use Download on a video page or in its ⋮ menu.") }
        if (table && visible.isNotEmpty()) item(key = "columns") { DownloadColumns() }
        groups.forEach { (label, rows) ->
            if (rows.isNotEmpty()) {
                listHeading("group-$label", underBar) { DayLabel(label) }
                items(rows, key = { "d-${it.id}" }, contentType = { "download" }) { item ->
                    DownloadRow(services, navigator, item, table, item.id in selected, selected.isNotEmpty(), { toggle(item.id) }, onDelete = { delete(listOf(item.id)) }, watched = watched)
                }
            }
        }
    }
}

private val QUALITY_COLUMN = 88.dp
private val SIZE_COLUMN = 96.dp

/** The heads of the two columns of a wide window, in line with what is under them. */
@Composable
private fun DownloadColumns() {
    // The picture and the gap before the title stand where a row has them; the slot at the end is 48 dp wide.
    Row(Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.xs + 34.dp)) {
        Spacer(Modifier.weight(1f))
        Text("Quality", Modifier.width(QUALITY_COLUMN), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Size", Modifier.width(SIZE_COLUMN), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DownloadRow(services: AppServices, navigator: Navigator, item: DownloadItem, table: Boolean, selected: Boolean, selecting: Boolean, toggle: () -> Unit, onDelete: () -> Unit, watched: (VideoSummary) -> com.greenaltambe.vela.ui.components.CardExtras) {
    val manager = services.downloads!!.manager
    val stored = remember(item.id, item.state) { if (item.state == DownloadState.COMPLETED) services.downloads.repo.offlineData(item.id)?.thumbnailPath else null }
    // The saved copy when there is one (works offline), otherwise YouTube's picture for the id.
    val picture = stored?.let { if (it.startsWith("/")) "file://$it" else it } ?: "https://i.ytimg.com/vi/${item.videoId}/mqdefault.jpg"
    val playable = item.state == DownloadState.COMPLETED
    val failed = item.state == DownloadState.FAILED
    val video = VideoSummary(item.videoId, item.title, item.channelId, "")
    // A right click, or a tap on a video that is not there yet, opens the menu that the three dots would.
    val request = remember { CardMenuRequest() }
    CompositionLocalProvider(LocalCardMenuRequest provides request) {
        com.greenaltambe.vela.ui.components.MediaRow(
            item.title, picture,
            onClick = { if (selecting) toggle() else if (playable) navigator.push(Route.Video(video)) else request.count++ },
            onLongClick = toggle,
            // While downloading: how much is downloaded (primary colour); once there: how much was watched (the usual red), as on every other list.
            progress = if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSED) item.progress else if (playable) watched(video).watched else null,
            progressColor = if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.PAUSED) MaterialTheme.colorScheme.primary else null,
            selected = selected, dimmed = !playable,
            supporting = listOf(statusLine(item)), supportingColor = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.opensMenu(request).testTag("downloads.row"),
            overlay = {
                if (item.state == DownloadState.DOWNLOADING || item.state == DownloadState.MERGING) androidx.compose.material3.LoadingIndicator(Modifier.align(Alignment.Center).size(36.dp))
            },
            trailing = {
              Row(verticalAlignment = Alignment.CenterVertically) {
                // On a wide window the quality and the size stand in columns, so that a long list can be run down by eye.
                if (table) {
                    Text(item.qualityLabel, Modifier.width(QUALITY_COLUMN), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text((item.bytesTotal ?: item.bytesDone.takeIf { it > 0 })?.let { formatBytes(it) } ?: "–", Modifier.width(SIZE_COLUMN), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                // One slot of one size for every row, so the rows line up: the one action that fits the state while the video is not there, the three dots once it is.
                val action: Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>? = when (item.state) {
                    DownloadState.QUEUED, DownloadState.DOWNLOADING -> Triple(AppIcons.pause, "Pause") { manager.pause(item.id) }
                    DownloadState.PAUSED -> Triple(AppIcons.play, "Resume") { manager.resume(item.id) }
                    DownloadState.FAILED -> Triple(AppIcons.refresh, "Retry") { manager.retry(item.id) }
                    else -> null
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.CenterEnd) {
                    VideoMenu(
                        services, video,
                        last = listOf(VelaAction(if (playable) "Delete download" else "Cancel and remove", AppIcons.delete, supporting = if (playable) "Frees ${formatBytes(item.bytesTotal ?: item.bytesDone)}" else null, destructive = true, tag = "downloads.remove") { onDelete() }),
                        button = { label, show ->
                            if (action != null) androidx.compose.material3.FilledTonalIconButton(onClick = action.third, shapes = androidx.compose.material3.IconButtonDefaults.shapes(), modifier = Modifier.testTag("downloads.${action.second.lowercase()}")) { androidx.compose.material3.Icon(action.first, action.second) }
                            else com.greenaltambe.vela.ui.designsystem.VelaMoreButton(label, show, Modifier.testTag("downloads.rowMenu"))
                        },
                    )
                }
              }
            },
        )
    }
}

internal fun statusLine(item: DownloadItem): String = when (item.state) {
    DownloadState.QUEUED -> "Queued · ${item.qualityLabel}"
    DownloadState.DOWNLOADING -> buildString {
        append("Downloading · ${item.qualityLabel}")
        item.progress?.let { append(" · ${(it * 100).toInt()}%") }
        append(" · ${formatBytes(item.bytesDone)}${item.bytesTotal?.let { " of ${formatBytes(it)}" } ?: ""}")
        item.speedBps?.let { append(" · ${formatBytes(it)}/s") }
    }
    DownloadState.PAUSED -> "Paused · ${formatBytes(item.bytesDone)}${item.bytesTotal?.let { " of ${formatBytes(it)}" } ?: ""}"
    DownloadState.MERGING -> "Merging video and audio..."
    DownloadState.COMPLETED -> "Downloaded · ${item.qualityLabel} · ${formatBytes(item.bytesTotal ?: item.bytesDone)}" + (item.error?.let { " · $it" } ?: "")
    DownloadState.FAILED -> "Failed: ${item.error ?: "unknown error"}"
}
