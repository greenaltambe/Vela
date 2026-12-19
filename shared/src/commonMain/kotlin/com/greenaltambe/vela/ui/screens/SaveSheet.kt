package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaActionGroup
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.launch

/**
 * "Save to...": the account's Watch later (when signed in) and every local playlist as a row you tap to add the video or take it out (a check marks the
 * ones that hold it). The sheet stays open so one visit can change several lists; [onChanged] tells the page to refresh its Save button.
 */
@Composable
fun SaveSheet(services: AppServices, video: VideoSummary, onMessage: (note: String?, error: String?) -> Unit, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    var revision by remember { mutableStateOf(0) }
    val serviceRevision = playlistRevision(services)
    val lists = remember(revision, serviceRevision) { services.playlists.all().filter { !it.isReadOnly } }
    var creating by remember { mutableStateOf(false) }

    if (creating) NewPlaylistDialog(services, onDismiss = { creating = false }) { name, synced ->
        creating = false
        scope.launch {
            val made = services.playlistService.create(name, synced)
            val id = made.id
            if (id == null || !made.ok) { onMessage(null, made.message ?: "Could not create the playlist"); return@launch }
            val r = services.playlistService.add(id, listOf(video))
            revision++; onChanged()
            if (!r.ok) onMessage(null, r.message) else toasts.show("Added to $name") { scope.launch { services.playlistService.remove(id, listOf(video.id)); onChanged() } }
        }
    }

    // A check marks the playlists that hold the video; a tap adds it or takes it out. Making a new one comes first, so it is in reach however long the list is.
    VelaInfoSheet("Save to", onDismiss, Modifier.testTag("video.save.sheet"), about = video.title) {
        VelaActionGroup(listOf(VelaAction("New playlist", AppIcons.add, tag = "video.save.new") { creating = true }))
        if (lists.isEmpty()) Text("No playlists yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else VelaActionGroup(lists.map { list ->
            val has = remember(revision, serviceRevision, list.id) { services.playlists.contains(list.id, video.id) }
            VelaAction(
                list.name, if (list.isWatchLater) AppIcons.watchLater else AppIcons.playlist, playlistSupporting(list), selected = has, tag = if (list.isWatchLater) "video.saveWatchLater" else "video.save.row",
            ) { toggleInPlaylist(scope, services, toasts, list, video, has) { revision++; onChanged() } }
        })
    }
}

/** Adds several videos (a selection) to one playlist, with a toast to say so. */
@Composable
fun SaveManySheet(services: AppServices, videos: List<VideoSummary>, onDismiss: () -> Unit) {
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val scope = rememberCoroutineScope()
    val lists = remember { services.playlists.all().filter { !it.isReadOnly } }
    var creating by remember { mutableStateOf(false) }
    if (creating) NewPlaylistDialog(services, onDismiss = { creating = false }) { name, synced ->
        creating = false
        services.playlistService.launch {
            val made = services.playlistService.create(name, synced)
            val id = made.id
            if (id == null || !made.ok) { toasts.show(made.message ?: "Could not create the playlist"); return@launch }
            val r = services.playlistService.add(id, videos)
            toasts.show(if (!r.ok) r.message ?: "Could not save to $name" else "Saved ${videos.size} to $name" + (if (r.pending) ". It will reach YouTube later." else ""))
        }
        onDismiss()
    }
    VelaInfoSheet(if (videos.size == 1) "Save to" else "Save ${videos.size} videos to", onDismiss, about = videos.firstOrNull()?.title?.takeIf { videos.size == 1 }) {
        VelaActionGroup(listOf(VelaAction("New playlist", AppIcons.add, tag = "history.saveNew") { creating = true }))
        if (lists.isEmpty()) Text("No playlists yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else VelaActionGroup(lists.map { list ->
            VelaAction(list.name, if (list.isWatchLater) AppIcons.watchLater else AppIcons.playlist, playlistSupporting(list), tag = "history.saveTo") {
                services.playlistService.launch {
                    val r = services.playlistService.add(list.id, videos)
                    toasts.show(if (!r.ok) r.message ?: "Could not save to ${list.name}" else "Saved ${videos.size} to ${list.name}" + (if (r.pending) ". It will reach YouTube later." else ""))
                }
                onDismiss()
            }
        })
    }
}
