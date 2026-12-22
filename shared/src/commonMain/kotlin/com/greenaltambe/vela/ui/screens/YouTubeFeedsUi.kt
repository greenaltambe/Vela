package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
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
import com.greenaltambe.vela.auth.AccountActions
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.auth.HomeChip
import com.greenaltambe.vela.ui.designsystem.VelaTextField
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.theme.AppIcons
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
    VelaInfoSheet("New YouTube feed", { if (!change.busy) onDismiss() }, Modifier.testTag("ytfeed.sheet"), form = true, actions = listOf(
        VelaAction("Create", enabled = !change.busy && description.isNotBlank(), tag = "ytfeed.create") {
            change.run {
                val (result, name) = actions.createCustomFeed(description.trim())
                val problem = result.problem()
                if (problem == null && name != null) { onDismiss(); onMade(name) }
                problem
            }
        },
        VelaAction("Cancel", enabled = !change.busy, onClick = onDismiss),
    )) {
        Text("YouTube makes it in your account, so it also shows in its own apps. This is an experimental feature of YouTube: what it picks may not always fit.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VelaTextField(
            description, { description = it; change.problem = null }, "Describe what you want to see", enabled = !change.busy,
            placeholder = "Calm videos about chess endgames", singleLine = false, minLines = 2, fieldTag = "ytfeed.description",
        )
        if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
        change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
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
    VelaInfoSheet("What \"${chip.label}\" shows", { if (!change.busy || held == null) onDismiss() }, Modifier.testTag("ytfeed.sheet"), form = true, actions = listOf(
        if (held == null) VelaAction("Try again", enabled = !change.busy, tag = "ytfeed.retry") { read() }
        else VelaAction("Update", enabled = !change.busy && description.isNotBlank() && description.trim() != held?.trim(), tag = "ytfeed.update") {
            change.run {
                val (result, name) = actions.changeCustomFeed(chip, description.trim())
                val problem = result.problem()
                if (problem == null) { onDismiss(); onChanged(name ?: chip.label) }
                problem
            }
        },
        VelaAction("Cancel", enabled = !change.busy || held == null, onClick = onDismiss),
    )) {
        Text("YouTube picks the videos again from this description, and may give the feed a new name.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (held != null) VelaTextField(
            description, { description = it; change.problem = null }, "Describe what you want to see", enabled = !change.busy,
            singleLine = false, minLines = 2, fieldTag = "ytfeed.description",
        )
        if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
        change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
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
    VelaInfoSheet("Edit YouTube feed", { if (!change.busy) onDismiss() }, Modifier.testTag("ytfeed.sheet"), form = true, actions = listOf(
        VelaAction("Save", enabled = !change.busy && name.isNotBlank() && handle.renameParams != null, tag = "ytfeed.save") {
            val next = name.trim()
            if (next == chip.label) onDismiss() else change.run {
                val problem = actions.renameCustomFeed(chip, next).problem()
                if (problem == null) { onDismiss(); onRenamed(next) }
                problem
            }
        },
        VelaAction("Cancel", enabled = !change.busy, onClick = onDismiss),
    )) {
        VelaTextField(
            name, { name = it.take(handle.maxNameLength); change.problem = null }, "Name", enabled = !change.busy && handle.renameParams != null,
            supporting = "${name.length} of ${handle.maxNameLength}", fieldTag = "ytfeed.name",
        )
        if (chip.token != null) VelaButton("Change what it shows", onChangeVideos, Modifier.fillMaxWidth().testTag("ytfeed.change"), ButtonKind.SECONDARY, AppIcons.tune, !change.busy)
        if (change.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("ytfeed.busy"))
        change.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("ytfeed.problem")) }
        if (handle.deleteToken != null) VelaButton("Delete", { confirming = true }, Modifier.testTag("ytfeed.delete"), ButtonKind.TEXT, AppIcons.delete, !change.busy, destructive = true)
    }
    if (confirming) VelaDialog(
        "Delete this feed?", { confirming = false },
        VelaAction("Delete", destructive = true, tag = "ytfeed.confirm") {
                confirming = false
                change.run {
                    val problem = actions.deleteCustomFeed(chip).problem()
                    if (problem == null) { onDismiss(); toasts.show("${chip.label} deleted from YouTube"); onDeleted() }
                    problem
                }
            }, dismissLabel = "Keep",
        text = "\"${chip.label}\" is removed from your YouTube account. This cannot be undone.",
    )
}
