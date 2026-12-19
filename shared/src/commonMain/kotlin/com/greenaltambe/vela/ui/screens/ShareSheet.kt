package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaVideoSubject
import com.greenaltambe.vela.ui.platform.LocalShare
import com.greenaltambe.vela.ui.theme.AppIcons

/**
 * What can be done with a video's address: send it (the system's share sheet, where there is one), copy it or open it in the browser, from the start or from the moment
 * you are watching. [onDone] gets a short message for the page to show ("Link copied: ...").
 */
@Composable
fun ShareSheet(video: VideoSummary, positionMs: Long, onDone: (String?) -> Unit, onDismiss: () -> Unit) {
    val share = LocalShare.current
    val clipboard = LocalClipboardManager.current
    val uri = LocalUriHandler.current
    val link = "https://youtu.be/${video.id}"
    // The moment the sheet was opened, also while the video plays on behind it.
    val seconds = remember { (positionMs / 1000).coerceAtLeast(0) }
    val atTime = seconds >= 2
    // Off by default (owner's choice): a shared link starts at the beginning unless "Start at" is switched on.
    var withTime by remember { mutableStateOf(false) }
    val timed = withTime && atTime
    val shown = if (timed) "$link?t=$seconds" else link
    VelaItemMenu(
        onDismiss,
        listOfNotNull(
            if (share != null) VelaAction("Share", AppIcons.share, short = "Send", tag = "video.share.send") { share(video.title, shown); onDone(null) } else null,
            VelaAction("Copy link", AppIcons.link, tag = "video.share.copy") { clipboard.setText(AnnotatedString(shown)); onDone("Link copied: $shown") },
            VelaAction("Open in browser", AppIcons.explore, short = "Browser", tag = "video.share.browser") {
                runCatching { uri.openUri("https://www.youtube.com/watch?v=${video.id}" + if (timed) "&t=${seconds}s" else "") }; onDone(null)
            },
        ),
        listOf(if (!atTime) emptyList() else listOf(VelaAction("Start at ${formatTimestamp(seconds)}", AppIcons.timer, shown.removePrefix("https://"), checked = withTime, tag = "video.share.atTime") { withTime = !withTime })),
        Modifier.testTag("video.share.sheet"), title = "Share",
    ) { VelaVideoSubject(video) }
}
