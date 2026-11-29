package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.auth.AccountActions
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.auth.HomeChip
import com.greenaltambe.vela.ui.components.PrimaryButton
import com.greenaltambe.vela.ui.components.SecondaryButton
import com.greenaltambe.vela.ui.components.VelaSheet
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import kotlinx.coroutines.launch

/** Why a change did not happen, in the viewer's words; null when it did. */
private fun ActionResult.problem(): String? = when (this) {
    ActionResult.Ok -> null
    ActionResult.LocalOnly -> "Sign in to change your YouTube feeds."
    is ActionResult.Queued -> message
    is ActionResult.Failed -> message
}

/** One change at a time: [run] asks YouTube while the sheet says so, and keeps the reason when it did not happen. */
private class FeedChange(private val scope: kotlinx.coroutines.CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)

    fun run(change: suspend () -> String?) {
        if (busy) return
        busy = true; problem = null
        scope.launch {
            problem = try { change() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "That did not work. Try again in a moment." }
            busy = false
        }
    }
}

@Composable
private fun rememberFeedChange(): FeedChange {
    // The shell's scope: a change that is on its way finishes even if the page behind goes.
    val scope = LocalAccountScope.current ?: rememberCoroutineScope()
    return remember { FeedChange(scope) }
}

/** "Describe what you want to see": YouTube makes a custom feed from it. [onMade] gets the name YouTube chose. */
@Composable
internal fun NewYouTubeFeedSheet(actions: AccountActions, onDismiss: () -> Unit, onMade: suspend (String) -> Unit) {
    var description by remember { mutableStateOf("") }
    val change = rememberFeedChange()
    VelaSheet({ if (!change.busy) onDismiss() }, Modifier.testTag("ytfeed.sheet")) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("New YouTube feed", style = MaterialTheme.typography.headlineSmall)
            Text("YouTube makes it in your account, so it also shows in its own apps. This is an experimental feature of YouTube: what it picks may not always fit.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                description, { description = it; change.problem = null }, enabled = !change.busy, label = { Text("Describe what you want to see") },
                placeholder = { Text("Calm videos about chess endgames") }, minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("ytfeed.description"),
            )
            if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
            change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End)) {
                SecondaryButton("Cancel", onDismiss, enabled = !change.busy)
                PrimaryButton("Create", {
                    change.run {
                        val (result, name) = actions.createCustomFeed(description.trim())
                        val problem = result.problem()
                        if (problem == null && name != null) { onDismiss(); onMade(name) }
                        problem
                    }
                }, modifier = Modifier.testTag("ytfeed.create"), enabled = !change.busy && description.isNotBlank())
            }
        }
    }
}

/**
 * Changes what a custom feed shows: its description is read, edited and sent back. [onChanged] gets the feed's name afterwards, which YouTube may have
 * changed.
 */
@Composable
internal fun ChangeYouTubeFeedSheet(actions: AccountActions, chip: HomeChip, onDismiss: () -> Unit, onChanged: suspend (String) -> Unit) {
    // Null until read.
    var held by remember(chip) { mutableStateOf<String?>(null) }
    var description by remember(chip) { mutableStateOf("") }
    val change = rememberFeedChange()
    fun read() = change.run {
        val (result, text) = actions.customFeedDescription(chip)
        if (result.problem() == null) { held = text.orEmpty(); description = text.orEmpty() }
        result.problem()
    }
    androidx.compose.runtime.LaunchedEffect(chip) { read() }
    VelaSheet({ if (!change.busy || held == null) onDismiss() }, Modifier.testTag("ytfeed.sheet")) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("What \"${chip.label}\" shows", style = MaterialTheme.typography.headlineSmall)
            Text("YouTube picks the videos again from this description, and may give the feed a new name.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (held != null) OutlinedTextField(
                description, { description = it; change.problem = null }, enabled = !change.busy, label = { Text("Describe what you want to see") },
                minLines = 2, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("ytfeed.description"),
            )
            if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
            change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End)) {
                SecondaryButton("Cancel", onDismiss, enabled = !change.busy || held == null)
                if (held == null) PrimaryButton("Try again", { read() }, modifier = Modifier.testTag("ytfeed.retry"), enabled = !change.busy)
                else PrimaryButton("Update", {
                    change.run {
                        val (result, name) = actions.changeCustomFeed(chip, description.trim())
                        val problem = result.problem()
                        if (problem == null) { onDismiss(); onChanged(name ?: chip.label) }
                        problem
                    }
                }, modifier = Modifier.testTag("ytfeed.update"), enabled = !change.busy && description.isNotBlank() && description.trim() != held?.trim())
            }
        }
    }
}

/** Renames or deletes one of YouTube's custom feeds, or leads to changing what it shows. Deleting asks first: YouTube offers no way back. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EditYouTubeFeedSheet(
    actions: AccountActions, chip: HomeChip, onDismiss: () -> Unit, onRenamed: suspend (String) -> Unit, onDeleted: suspend () -> Unit, onChangeVideos: () -> Unit,
) {
    val handle = chip.feed ?: return
    var name by remember(chip) { mutableStateOf(chip.label) }
    var confirming by remember { mutableStateOf(false) }
    val change = rememberFeedChange()
    val toasts = LocalUndoToasts.current
    VelaSheet({ if (!change.busy) onDismiss() }, Modifier.testTag("ytfeed.sheet")) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Edit YouTube feed", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                name, { name = it.take(handle.maxNameLength); change.problem = null }, enabled = !change.busy && handle.renameParams != null, singleLine = true, label = { Text("Name") },
                supportingText = { Text("${name.length} of ${handle.maxNameLength}") }, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("ytfeed.name"),
            )
            if (chip.token != null) androidx.compose.material3.OutlinedButton(onClick = onChangeVideos, enabled = !change.busy, modifier = Modifier.fillMaxWidth().testTag("ytfeed.change")) {
                Icon(AppIcons.tune, null, Modifier.size(18.dp)); Text("  Change what it shows")
            }
            if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
            change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                if (handle.deleteToken != null) TextButton(
                    onClick = { confirming = true }, enabled = !change.busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.testTag("ytfeed.delete"),
                ) { Icon(AppIcons.delete, null, Modifier.size(18.dp)); Text("  Delete") }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End)) {
                    SecondaryButton("Cancel", onDismiss, enabled = !change.busy)
                    PrimaryButton("Save", {
                        val next = name.trim()
                        if (next == chip.label) onDismiss() else change.run {
                            val problem = actions.renameCustomFeed(chip, next).problem()
                            if (problem == null) { onDismiss(); onRenamed(next) }
                            problem
                        }
                    }, modifier = Modifier.testTag("ytfeed.save"), enabled = !change.busy && name.isNotBlank() && handle.renameParams != null)
                }
            }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Delete this feed?") },
        text = { Text("\"${chip.label}\" is removed from your YouTube account. This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = {
                confirming = false
                change.run {
                    val problem = actions.deleteCustomFeed(chip).problem()
                    if (problem == null) { onDismiss(); toasts.show("${chip.label} deleted from YouTube"); onDeleted() }
                    problem
                }
            }, modifier = Modifier.testTag("ytfeed.confirm")) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Keep") } },
    )
}
