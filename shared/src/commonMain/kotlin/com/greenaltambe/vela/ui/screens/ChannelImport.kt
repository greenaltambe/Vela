package com.greenaltambe.vela.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.library.parseSubscriptionFile
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaNotice
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.rememberTextFilePicker
import com.greenaltambe.vela.ui.theme.AppIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The ways channels come to this device from elsewhere, as the rows of a menu. [sync] is null in incognito, where there is no account to ask. */
internal class ChannelImport(val sync: VelaAction?, val file: VelaAction) {
    val actions get() = listOfNotNull(sync, file)
}

/**
 * Bringing channels along: from the account (signed out, the row leads to signing in), or from a file, which is a YouTube Takeout subscriptions.csv or a NewPipe
 * export. What came of it is said in a message. [onAdded] runs when the list may have changed; the new channels' videos are then fetched.
 */
@Composable
internal fun rememberChannelImport(services: AppServices, navigator: Navigator, onAdded: () -> Unit): ChannelImport {
    val account by services.accounts.active.collectAsState()
    val store = navigator.subscriptionsStore
    val toasts = LocalUndoToasts.current
    val own = rememberCoroutineScope()
    val scope = LocalAccountScope.current ?: own
    fun added() {
        services.feed.reload(); onAdded()
        // A refresh that is under way does not know the new channels: theirs comes after it.
        scope.launch { services.feed.refreshing.first { !it }; services.feed.refresh() }
    }
    val pick = rememberTextFilePicker { text ->
        if (text == null) { toasts.show("No file was read."); return@rememberTextFilePicker }
        val result = parseSubscriptionFile(text)
        if (result.channels.isEmpty()) { toasts.show("No channels were found in this file."); return@rememberTextFilePicker }
        val new = services.subscriptions.import(result.channels, services.clock.now())
        val known = result.channels.size - new
        toasts.show(listOfNotNull("$new ${if (new == 1) "channel" else "channels"} added", if (known > 0) "$known you follow already" else null, if (result.skipped > 0) "${result.skipped} could not be read" else null).joinToString(", "))
        if (new > 0) added()
    }
    val canSync = account.isSignedIn && services.sync != null
    val sync = if (services.isPrivate) null else VelaAction(
        if (store.syncing) "Syncing" else "Sync with YouTube", AppIcons.refresh, if (canSync) "Adds the channels you follow there." else "Sign in to bring in the channels you follow there.", enabled = !store.syncing, short = "Sync", tag = "subs.sync",
    ) {
        if (!canSync) navigator.push(Route.Accounts) else {
            store.syncing = true
            scope.launch {
                val r = try { services.syncSubscriptionsFromAccount() } catch (e: CancellationException) { throw e } catch (e: Exception) { null } finally { store.syncing = false }
                toasts.show(r?.summary() ?: "Sync failed. Try again in a moment.")
                if (r != null && r.failure == null) added()
            }
        }
    }
    return ChannelImport(sync, VelaAction("Import from a file", AppIcons.download, "A subscriptions.csv from Google Takeout, or a NewPipe export.", short = "Import", tag = "subs.import", onClick = pick))
}

/** Said while the account is asked: it is a request to YouTube and can take some seconds. */
@Composable
internal fun SyncingNotice() = VelaNotice("Getting your channels from YouTube", Modifier.testTag("subs.syncing"), busy = true)

/** Asks where to bring the channels from: for someone who follows none here yet. */
@Composable
internal fun BringChannelsMenu(import: ChannelImport, onDismiss: () -> Unit) =
    VelaItemMenu(onDismiss, emptyList(), listOf(import.actions), Modifier.testTag("subs.bringMenu"), title = "Bring your channels") { Text("Bring your channels", style = MaterialTheme.typography.titleMedium) }
