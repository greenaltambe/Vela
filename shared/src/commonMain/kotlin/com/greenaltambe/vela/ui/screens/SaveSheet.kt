package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.data.PlaylistSummary
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaVideoSubject
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary

/** The rows of "Save to playlist", the same in the three-dot menu and here: every playlist, a check at the ones in [has], then "New playlist". */
@Composable
internal fun playlistRows(lists: List<PlaylistSummary>, has: Set<Long>, tag: (PlaylistSummary) -> String, newTag: String, onNew: () -> Unit, onPick: (PlaylistSummary, Boolean) -> Unit): List<List<VelaAction>> = listOf(
    lists.map { l -> VelaAction(l.name, if (l.isWatchLater) AppIcons.watchLater else AppIcons.playlist, selected = l.id in has, tag = tag(l)) { onPick(l, l.id in has) } },
    listOf(VelaAction("New playlist", AppIcons.add, tag = newTag, onClick = onNew)),
)

/**
 * Save: the playlists, in the form of the three-dot menu's "Save to playlist". A check marks the ones that hold the video; a tap adds it or takes it out and closes the
 * menu, and the message has an Undo. [onChanged] tells the page to refresh its Save button.
 */
@Composable
fun SaveSheet(services: AppServices, video: VideoSummary, onMessage: (note: String?, error: String?) -> Unit, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val revision = playlistRevision(services)
    val lists = remember(revision) { services.playlists.all().filter { !it.isReadOnly } }
    val has = remember(revision, video.id) { lists.filter { services.playlists.contains(it.id, video.id) }.map { it.id }.toSet() }
    SaveMenu(services, lists, has, "video.save", "Save to playlist", onDismiss, { VelaVideoSubject(video) }, onPick = { list, held -> toggleInPlaylist(scope, services, toasts, list, video, held, onChanged) }) { name, synced ->
        services.playlistService.launch {
            val made = services.playlistService.create(name, synced)
            val id = made.id
            if (id == null || !made.ok) { onMessage(null, made.message ?: "Could not create the playlist"); return@launch }
            val r = services.playlistService.add(id, listOf(video))
            onChanged()
            if (!r.ok) onMessage(null, r.message) else toasts.show("Added to $name") { services.playlistService.launch { services.playlistService.remove(id, listOf(video.id)); onChanged() } }
        }
    }
}

/** Adds several videos (a selection) to one playlist, with a toast to say so. */
@Composable
fun SaveManySheet(services: AppServices, videos: List<VideoSummary>, onDismiss: () -> Unit) {
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val lists = remember { services.playlists.all().filter { !it.isReadOnly } }
    val title = if (videos.size == 1) "Save to playlist" else "Save ${videos.size} videos to"
    SaveMenu(
        services, lists, emptySet(), "history.save", title, onDismiss, { if (videos.size == 1) VelaVideoSubject(videos[0]) else Text(title, style = MaterialTheme.typography.titleMedium) },
        onPick = { list, _ ->
            services.playlistService.launch {
                val r = services.playlistService.add(list.id, videos)
                toasts.show(if (!r.ok) r.message ?: "Could not save to ${list.name}" else "Saved ${videos.size} to ${list.name}" + (if (r.pending) ". It will reach YouTube later." else ""))
            }
        },
    ) { name, synced ->
        services.playlistService.launch {
            val made = services.playlistService.create(name, synced)
            val id = made.id
            if (id == null || !made.ok) { toasts.show(made.message ?: "Could not create the playlist"); return@launch }
            val r = services.playlistService.add(id, videos)
            toasts.show(if (!r.ok) r.message ?: "Could not save to $name" else "Saved ${videos.size} to $name" + (if (r.pending) ". It will reach YouTube later." else ""))
        }
    }
}

/** The menu of playlists, and the question for a new one after it: the menu has closed by then, so the two are never on top of each other. */
@Composable
private fun SaveMenu(
    services: AppServices, lists: List<PlaylistSummary>, has: Set<Long>, tag: String, title: String, onDismiss: () -> Unit, subject: @Composable () -> Unit,
    onPick: (PlaylistSummary, Boolean) -> Unit, onCreate: (name: String, synced: Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    if (open) VelaItemMenu({ open = false }, emptyList(), playlistRows(lists, has, { if (it.isWatchLater) "$tag.watchLater" else "$tag.row" }, "$tag.new", { creating = true }, onPick), Modifier.testTag("$tag.sheet"), title = title, subject = subject)
    if (creating) NewPlaylistDialog(services, onDismiss = { creating = false }) { name, synced -> creating = false; onCreate(name, synced) }
    LaunchedEffect(open, creating) { if (!open && !creating) onDismiss() }
}
