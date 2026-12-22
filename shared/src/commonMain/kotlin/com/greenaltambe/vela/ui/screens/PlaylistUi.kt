package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.VelaCardGroup
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.AccountKind
import com.greenaltambe.vela.auth.PlaylistResult
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.data.PlaylistSummary
import com.greenaltambe.vela.data.PlaylistSync
import com.greenaltambe.vela.data.YOUTUBE_PLAYLIST_LIMIT
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaSwitchRow
import com.greenaltambe.vela.ui.designsystem.VelaTextField
import com.greenaltambe.vela.ui.theme.AppIcons
import kotlinx.coroutines.launch

/** Bumps whenever a playlist changed (here, or by a sync), so a screen showing playlists re-reads. */
@Composable
fun playlistRevision(services: AppServices): Int = services.playlistService.revision.collectAsState().value

/** The second line shown for a playlist everywhere (Library card, Save sheet row): where it lives and what is going on. */
fun playlistSupporting(p: PlaylistSummary): String = "${playlistState(p)} · ${p.itemCount} video${if (p.itemCount == 1) "" else "s"}"

/** Where a playlist lives and what is going on with it, without its count. */
fun playlistState(p: PlaylistSummary): String =
    when {
        p.isSaved -> if (p.unavailableSince != null) "Saved, no longer on YouTube" else if (p.onAccount) "Saved, on YouTube" else "Saved"
        !p.isSynced -> "On this device"
        p.syncState == PlaylistSync.ERROR -> "Sync failed, tap to retry"
        p.syncState == PlaylistSync.LINKING -> "Syncing, ${p.pendingCount} left"
        p.pendingCount > 0 -> "${p.pendingCount} change${if (p.pendingCount == 1) "" else "s"} waiting"
        p.overflowCount > 0 -> "${p.overflowCount} not on YouTube"
        else -> "Synced with YouTube"
    }

/** The cloud mark of a synced playlist (nothing for a local one). */
@Composable
fun SyncBadge(p: PlaylistSummary, modifier: Modifier = Modifier) {
    if (!p.isSynced && !p.onAccount) return
    val desc = when {
        p.onAccount -> "In your YouTube library"
        p.syncState == PlaylistSync.ERROR -> "Sync failed"
        p.syncState == PlaylistSync.LINKING -> "Syncing with YouTube"
        p.pendingCount > 0 -> "Changes waiting to reach YouTube"
        else -> "Synced with YouTube"
    }
    val tint = if (p.syncState == PlaylistSync.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Icon(AppIcons.cloud, desc, modifier.size(14.dp).testTag("playlist.syncBadge"), tint = tint)
}

/** The "Sync with my YouTube account" switch, the same wording everywhere. Hidden for the local profile; disabled with the reason when sign-in is needed. */
@Composable
fun SyncSwitch(services: AppServices, checked: Boolean, onChange: (Boolean) -> Unit, note: String) {
    if (services.accounts.active.value.kind != AccountKind.GOOGLE) return
    val reason = services.playlistService.unavailableReason()
    VelaSwitchRow("Sync with my YouTube account", checked && reason == null, onChange, Modifier.testTag("playlist.syncCheckbox"), supporting = reason ?: note, enabled = reason == null)
}

/** A new playlist: a name and, for an account, the switch for making it on YouTube too (which starts as the setting says). */
@Composable
fun NewPlaylistDialog(services: AppServices, onDismiss: () -> Unit, onCreate: (name: String, synced: Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var synced by remember { mutableStateOf(services.settings.resolve(Settings.libraryNewPlaylistSync) && services.playlistService.syncAvailable) }
    VelaInfoSheet(
        "New playlist", onDismiss, Modifier.testTag("library.newSheet"), form = true,
        actions = listOf(
            VelaAction("Create", enabled = name.isNotBlank(), tag = "library.nameOk") { onCreate(name.trim(), synced && services.playlistService.syncAvailable) },
            VelaAction("Cancel", onClick = onDismiss),
        ),
    ) {
        VelaTextField(name, { name = it }, "Name", fieldTag = "library.nameField")
        SyncSwitch(services, synced, { synced = it }, "Made there as a private playlist")
    }
}

/** An existing playlist's sync settings: the same box. Turning it off never deletes anything on YouTube. */
@Composable
fun SyncSettingsDialog(services: AppServices, p: PlaylistSummary, onDismiss: () -> Unit, onApply: (Boolean) -> Unit) {
    // For a saved playlist the box says whether it is in the account's YouTube library too.
    val now = if (p.isSaved) p.onAccount else p.isSynced
    var synced by remember { mutableStateOf(now) }
    VelaDialog(
        "Sync settings", onDismiss,
        VelaAction("Apply", enabled = synced != now, tag = "playlist.syncApply") { onApply(synced) },
    ) {
        Text("\"${p.name}\"", style = MaterialTheme.typography.titleSmall, maxLines = 2)
        VelaCardGroup { SyncSwitch(services, synced, { synced = it }, if (p.isSaved) "Also appears in your YouTube library." else "Created as a private playlist on your account.") }
        Text(
            if (p.isSaved) (if (synced) "Saved to your YouTube library. Removing it there removes it here at the next sync." else "It stays saved here. Your YouTube library is left as it is.")
            else if (synced) (if (p.isSynced) "Changes you make here are sent to YouTube, and changes there come here." else "A private YouTube playlist is made and the videos here are added to it.")
            else "The videos stay here. The YouTube playlist is left as it is; it is never deleted by turning this off.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Saving somebody else's playlist: what is saved and what that means. */
@Composable
fun SavePlaylistDialog(services: AppServices, title: String, onDismiss: () -> Unit, onSave: (onAccount: Boolean) -> Unit) {
    // The box starts where the one for a new playlist starts.
    var onAccount by remember { mutableStateOf(services.settings.resolve(Settings.libraryNewPlaylistSync) && services.playlistService.syncAvailable) }
    VelaDialog(
        "Save to library", onDismiss,
        VelaAction("Save", tag = "playlist.saveConfirm") { onSave(onAccount && services.playlistService.syncAvailable) },
    ) {
        Text("\"$title\"", style = MaterialTheme.typography.titleSmall, maxLines = 2)
        Text(
            "Added to your Library. It stays the owner's: their changes show up, and you cannot edit it.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VelaCardGroup { SyncSwitch(services, onAccount, { onAccount = it }, "Also appears in your YouTube library.") }
    }
}

/** Taking a saved playlist out of the library. */
@Composable
fun RemoveSavedDialog(services: AppServices, p: PlaylistSummary, onDismiss: () -> Unit, onRemove: (fromAccount: Boolean) -> Unit) {
    val reason = if (p.onAccount) services.playlistService.unavailableReason() else null
    var fromAccount by remember { mutableStateOf(p.onAccount && reason == null) }
    VelaDialog(
        "Remove from your library?", onDismiss,
        VelaAction("Remove", destructive = true, tag = "playlist.removeConfirm") { onRemove(fromAccount) },
    ) {
        Text(
            "\"${p.name}\" leaves your Library. " + (if (p.unavailableSince != null) "It is no longer on YouTube, so it cannot be saved again. " else "The playlist itself is not changed. ") + "Downloaded videos stay.",
            modifier = Modifier.testTag("playlist.removeText"),
        )
        if (p.onAccount) {
            VelaCardGroup { VelaSwitchRow("Also remove it from my YouTube account", fromAccount, { fromAccount = it }, Modifier.testTag("playlist.removeFromAccount"), supporting = reason, enabled = reason == null) }
        }
    }
}

/** The delete dialog's wording: plain about what also happens on YouTube. */
fun deleteWarning(p: PlaylistSummary): String =
    if (p.isSynced) "Deletes it here and on your YouTube account. To keep the YouTube copy, stop syncing it first (Sync settings)." else "Deletes it from this device."

/**
 * What to do with the videos YouTube's playlist had no room for (its limit is [YOUTUBE_PLAYLIST_LIMIT]): add them to another synced playlist that has room, or to a
 * new one made for them. [onDone] gets the outcome's message.
 */
@Composable
fun OverflowDialog(services: AppServices, p: PlaylistSummary, onDismiss: () -> Unit, onDone: (PlaylistResult) -> Unit) {
    val scope = rememberCoroutineScope()
    val targets = remember(p.id) { services.playlistService.overflowTargets(p.id) }
    var choice by remember { mutableStateOf<Long?>(null) }   // null = a new playlist
    var working by remember { mutableStateOf(false) }
    VelaDialog(
        "${p.overflowCount} video${if (p.overflowCount == 1) "" else "s"} did not fit", { if (!working) onDismiss() },
        VelaAction(if (working) "Moving…" else "Add them", enabled = !working, tag = "overflow.confirm") { working = true; scope.launch { val r = services.playlistService.moveOverflow(p.id, choice); working = false; onDone(r) } }, dismissLabel = "Not now",
    ) {
        Text("YouTube holds at most $YOUTUBE_PLAYLIST_LIMIT videos in a playlist. Add the rest to:", style = MaterialTheme.typography.bodyMedium)
        VelaCardGroup {
            VelaListItem("A new synced playlist (private)", Modifier.testTag("overflow.new"), onClick = { choice = null }, role = Role.RadioButton, leading = { RadioButton(choice == null, null) })
            targets.forEach { (t, room) ->
                VelaListItem(t.name, Modifier.testTag("overflow.target.${t.id}"), "Room for $room more", onClick = { choice = t.id }, role = Role.RadioButton, leading = { RadioButton(choice == t.id, null) })
            }
        }
    }
}

/**
 * Adds [video] to [list], or takes it out when [has], and says what happened in a toast with Undo (and why, when YouTube refused or the change waits).
 * One helper for the Save sheet and the video menu, so a playlist behaves the same from either.
 */
fun toggleInPlaylist(
    @Suppress("UNUSED_PARAMETER") scope: kotlinx.coroutines.CoroutineScope, services: AppServices, toasts: com.greenaltambe.vela.ui.look.UndoToasts,
    list: PlaylistSummary, video: com.greenaltambe.vela.extractor.VideoSummary, has: Boolean, onChanged: () -> Unit,
) {
    val svc = services.playlistService
    svc.launch {
        val r = if (has) svc.remove(list.id, listOf(video.id)) else svc.add(list.id, listOf(video))
        onChanged()
        if (!r.ok) { toasts.show(r.message ?: "Could not change \"${list.name}\""); return@launch }
        val base = (if (has) "Removed from " else "Added to ") + list.name
        val text = when {
            r.pending -> "$base. It will reach YouTube later."
            r.overflow > 0 -> "$base. Not on YouTube: that playlist is full."
            else -> base
        }
        toasts.show(text) {
            svc.launch { if (has) svc.add(list.id, listOf(video)) else svc.remove(list.id, listOf(video.id)); onChanged() }
        }
    }
}

/** The chip that sets how a list is ordered: the shared chip with its arrow, opening the [options] in a menu under a mouse and in a sheet under a thumb. [tag] names the chip and, with each option's name, the choices. */
@Composable
fun <T : Enum<T>> SortChip(current: T, options: List<T>, label: (T) -> String, tag: String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val actions = options.map { o -> com.greenaltambe.vela.ui.designsystem.VelaAction(label(o), selected = o == current, tag = "$tag.${o.name.lowercase()}") { onSelect(o) } }
    androidx.compose.foundation.layout.Box(modifier) {
        com.greenaltambe.vela.ui.designsystem.VelaChip(label(current), current.ordinal != 0, { open = true }, Modifier.testTag(tag), opensMenu = true)
        if (com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) com.greenaltambe.vela.ui.designsystem.VelaMenu(open, { open = false }, actions)
        else if (open) com.greenaltambe.vela.ui.designsystem.VelaChoiceSheet("Order", actions, { open = false })
    }
}
