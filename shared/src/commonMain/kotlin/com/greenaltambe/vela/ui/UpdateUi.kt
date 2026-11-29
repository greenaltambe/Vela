package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.update.AppUpdater
import com.greenaltambe.vela.update.versionLabel

/** This build's version, what is known about newer ones, and what can be done about it. [offerCheck] adds the "Check for updates" button. */
@Composable
fun UpdateSection(updater: AppUpdater, offerCheck: Boolean = true) {
    val state by updater.state.collectAsState()
    val uri = LocalUriHandler.current
    val release = state.release
    Column(Modifier.fillMaxWidth().testTag("update.section"), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text("Vela ${versionLabel(updater.currentVersion)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("update.current"))
        val status = when {
            state.checking -> "Checking for updates…"
            release != null -> "Version ${versionLabel(release.version)} is available."
            state.checkedAt != null && state.problem == null -> "No newer version was found."
            else -> null
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("update.status")) }
        if (release != null && !updater.canDownload(release)) Text("This copy is not updated from a file: get the new version from the release page.", style = MaterialTheme.typography.bodySmall)
        else if (release != null) updater.caveat?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (state.downloading) {
            val progress = state.progress
            if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("update.progress"))
            else LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().testTag("update.progress"))
        }
        state.file?.let { Text("Downloaded and checked: $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("update.file")) }
        state.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("update.note")) }
        state.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("update.problem")) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (release != null && updater.canDownload(release) && !state.downloading) {
                if (state.file == null) OutlinedButton(updater::download, Modifier.testTag("update.download")) { Text("Download and open") }
                else OutlinedButton(updater::openDownloaded, Modifier.testTag("update.open")) { Text("Open the file") }
            }
            if (release != null) TextButton({ runCatching { uri.openUri(release.pageUrl) } }, Modifier.testTag("update.page")) { Text("Release page") }
            if (offerCheck && !state.checking && !state.downloading) TextButton(updater::checkNow, Modifier.testTag("update.check")) { Text("Check for updates") }
        }
    }
}

/** Says once, over whatever is open, that the automatic check found a newer version. "Later" does not stop a download that is running. */
@Composable
fun UpdatePrompt(updater: AppUpdater) {
    val state by updater.state.collectAsState()
    if (!state.announce || state.release == null) return
    AlertDialog(
        onDismissRequest = updater::dismiss,
        title = { Text("Update available") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()).testTag("update.prompt")) { UpdateSection(updater, offerCheck = false) } },
        confirmButton = { TextButton(updater::dismiss, Modifier.testTag("update.later")) { Text(if (state.file == null && !state.downloading) "Later" else "Close") } },
    )
}
