package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.ui.look.UndoToasts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A scope that outlives the screens: an account write started by a button is finished even when the viewer leaves the page at once. */
val LocalAccountScope = staticCompositionLocalOf<CoroutineScope?> { null }

/**
 * The one way a button subscribes or unsubscribes. The device's list changes at once; signed in, the same change is then sent to YouTube, and a
 * refusal puts the list back and says why. [invoke]'s onChanged tells the button what the list says now (twice when the change is put back).
 */
class SubscriptionChange(private val services: AppServices, private val toasts: UndoToasts, private val scope: CoroutineScope) {
    operator fun invoke(channelId: String, name: String, avatarUrl: String?, subscribe: Boolean, onChanged: (Boolean) -> Unit = {}) {
        val list = services.subscriptions // the account's that is active now, also for putting it back
        val before = list.all().firstOrNull { it.channelId == channelId }
        val level = list.notifyLevel(channelId)
        if (subscribe) list.subscribe(channelId, name, avatarUrl, services.clock.now()) else list.unsubscribe(channelId)
        services.feed.reload()
        onChanged(subscribe)
        if (services.isPrivate && services.accounts.active.value.isSignedIn) toasts.show("Incognito: changed on this device only, not on YouTube.")
        val actions = services.actions ?: return
        // An @handle or a blank id (an old row) is not something YouTube accepts: the device's list is all that can change.
        if (!channelId.startsWith("UC")) {
            if (services.accounts.active.value.isSignedIn) toasts.show("Changed on this device only: this channel's YouTube id is not known.")
            return
        }
        scope.launch {
            when (val r = if (subscribe) actions.subscribe(channelId) else actions.unsubscribe(channelId)) {
                is ActionResult.Queued -> toasts.show(r.message)
                is ActionResult.Failed -> {
                    if (subscribe) { if (before == null) list.unsubscribe(channelId) }
                    else if (before != null) { list.subscribe(channelId, before.name, before.avatarUrl, before.subscribedAt); list.setNotifyLevel(channelId, level) }
                    services.feed.reload()
                    onChanged(!subscribe)
                    toasts.show("Could not ${if (subscribe) "subscribe" else "unsubscribe"} on the account: ${r.message}")
                }
                else -> {}
            }
        }
    }
}

@Composable
fun rememberSubscriptionChange(services: AppServices): SubscriptionChange {
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val own = rememberCoroutineScope()
    val scope = LocalAccountScope.current ?: own
    return remember(services, toasts, scope) { SubscriptionChange(services, toasts, scope) }
}
