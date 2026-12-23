package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.DownloadState
import com.greenaltambe.vela.downloads.DownloadRequest
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaHold
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaVideoSubject
import com.greenaltambe.vela.ui.theme.DarkTheme
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.theme.AppIcons

/**
 * The download button of the video page, which follows the download: a tap starts it with the download settings (the toast's "Change" offers the choices), then it
 * shows how far it is and offers pause and cancel, tries again after a failure, and once saved offers to delete it. Holding it opens the choices, until the video is saved. Null where there are no downloads.
 */
@Composable
fun rememberDownloadAction(services: AppServices, video: VideoSummary, /** Over a film that fills the screen. */ dark: Boolean = false): VelaAction? {
    val downloads = services.downloads ?: return null
    val manager = downloads.manager
    val toasts = LocalUndoToasts.current
    val all by manager.items.collectAsState()
    val current = all.firstOrNull { it.videoId == video.id }
    var choosing by remember(video.id) { mutableStateOf(false) }
    /** The download that the choices take the place of. */
    var changing by remember(video.id) { mutableStateOf<Long?>(null) }
    var askDelete by remember(video.id) { mutableStateOf(false) }
    var options by remember(video.id) { mutableStateOf(false) }
    // Read again whenever the downloads change, so a delete or a finished download shows here at once.
    val stored = remember(video.id, all) { downloads.offline(video.id) != null }

    val menus: @Composable () -> Unit = {
        if (choosing) DownloadDialog(services, listOf(video), replaces = changing, onDismiss = { choosing = false })
        if (askDelete) VelaDialog(
            "Delete this download?", { askDelete = false },
            VelaAction("Delete", destructive = true, tag = "video.download.deleteConfirm") { current?.let { manager.remove(it.id) }; askDelete = false; toasts.show("Download deleted") },
            text = "The saved copy is removed from this device. You can download it again later.", dismissLabel = "Keep",
        )
        if (options && current != null) VelaItemMenu(
            { options = false }, emptyList(),
            listOf(listOf(
                if (current.state == DownloadState.PAUSED) VelaAction("Go on downloading", AppIcons.download, tag = "video.download.resume") { manager.resume(current.id) }
                else VelaAction("Pause", AppIcons.pause, tag = "video.download.pause") { manager.pause(current.id) },
                VelaAction("Cancel the download", AppIcons.close, destructive = true, tag = "video.download.cancel") { manager.remove(current.id) },
            )),
            Modifier.testTag("video.download.menu"), title = "Download",
        ) { VelaVideoSubject(video) }
    }
    if (dark) DarkTheme(menus) else menus()

    if (current?.state == DownloadState.COMPLETED || (current == null && stored)) return VelaAction("Downloaded", AppIcons.downloaded, short = "Saved", selected = true, tag = "video.downloaded") { askDelete = true }
    val hold = VelaHold("Download options") { changing = current?.id; choosing = true }
    if (current == null) return VelaAction("Download", AppIcons.download, tag = "video.download", hold = hold) {
        val st = services.settings
        services.player?.onBeforePlayback() // asks for the notification permission once on Android; no-op elsewhere
        val audio = st.resolve(Settings.downloadsAudioOnlyDefault)
        val height = st.resolve(Settings.downloadsDefaultQuality).height
        val id = manager.enqueue(DownloadRequest(video, audioOnly = audio, maxHeight = height, preferAvc = st.resolve(Settings.downloadsPreferAvc), incognito = services.isPrivate))
        toasts.show(if (audio) "Downloading the sound only" else if (height != null) "Downloading in up to ${height}p" else "Downloading in the best quality", action = "Change") { changing = id; choosing = true }
    }
    val percent = current.progress?.let { (it * 100).toInt() }
    return when (current.state) {
        DownloadState.FAILED -> VelaAction("Download failed. Try again", AppIcons.refresh, short = "Retry", tag = "video.download.progress", hold = hold) { manager.retry(current.id) }
        DownloadState.PAUSED -> VelaAction("Download paused" + (percent?.let { " at $it percent" } ?: ""), AppIcons.pause, short = "Paused", tag = "video.download.progress", hold = hold) { options = true }
        DownloadState.DOWNLOADING -> VelaAction("Downloading" + (percent?.let { ", $it percent" } ?: ""), AppIcons.download, short = percent?.let { "$it%" } ?: "Loading", progress = current.progress ?: Float.NaN, tag = "video.download.progress", hold = hold) { options = true }
        else -> VelaAction(if (current.state == DownloadState.QUEUED) "Download waiting" else "Finishing the download", AppIcons.download, short = if (current.state == DownloadState.QUEUED) "Waiting" else "Finishing", progress = Float.NaN, tag = "video.download.progress", hold = hold) { options = true }
    }
}
