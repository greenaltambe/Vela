@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.data.NotifyLevel
import com.greenaltambe.vela.ui.theme.AppIcons

/**
 * The subscribed state as ONE small pill (bell + chevron) instead of a wide "Subscribed" button next to a bell: it leaves the channel name the room.
 * The bell shows the channel's notification level; tapping the pill opens the level choice (All, Personalized, None) and Unsubscribe.
 */
@Composable
fun SubscribedPill(services: AppServices, channelId: String, onUnsubscribe: () -> Unit, modifier: Modifier = Modifier) {
    var level by remember(channelId) { mutableStateOf(services.subscriptions.notifyLevel(channelId)) }
    var open by remember { mutableStateOf(false) }
    val real = services.personalizedIsReal()
    val change = rememberBellChange(services)
    val haptics = com.greenaltambe.vela.ui.player.rememberPlayerHaptics()
    Box(modifier) {
        androidx.compose.material3.Surface(
            onClick = { haptics.click(); open = true }, shape = androidx.compose.foundation.shape.CircleShape,
            color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer, contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.testTag("video.subscribed"),
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.androidx_pillPadding(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.greenaltambe.vela.ui.theme.Spacing.xs),
            ) {
                Icon(when (level) { NotifyLevel.ALL -> AppIcons.notificationsActive; NotifyLevel.PERSONALIZED -> AppIcons.notifications; NotifyLevel.NONE -> AppIcons.notificationsOff }, "Subscribed, notifications: ${level.shownLabel(real)}", Modifier.androidx_size(22))
                Icon(AppIcons.chevronDown, null, Modifier.androidx_size(18))
            }
        }
        DropdownMenu(open, { open = false }) {
            NotifyLevel.entries.forEach { l ->
                DropdownMenuItem(
                    text = { BellChoice(l, real, l == level) },
                    leadingIcon = { Icon(when (l) { NotifyLevel.ALL -> AppIcons.notificationsActive; NotifyLevel.PERSONALIZED -> AppIcons.notifications; NotifyLevel.NONE -> AppIcons.notificationsOff }, null) },
                    onClick = { open = false; change(channelId, l) { now -> level = now } },
                    modifier = Modifier.testTag("channel.bell.${l.name}"),
                )
            }
            androidx.compose.material3.HorizontalDivider()
            DropdownMenuItem(text = { Text("Unsubscribe") }, leadingIcon = { Icon(AppIcons.close, null) }, onClick = { open = false; onUnsubscribe() }, modifier = Modifier.testTag("video.unsubscribe"))
        }
    }
}

private fun Modifier.androidx_pillPadding(): Modifier = this.then(Modifier.padding(horizontal = 16.dp, vertical = 13.dp))
private fun Modifier.androidx_size(dp: Int): Modifier = this.then(Modifier.size(dp.dp))

/**
 * The bell next to Subscribe: how much this channel may notify (All, Personalized, None). Signed in it is the same bell as on YouTube (changed there
 * too, read back by the subscription sync) and Personalized is YouTube's own selection; signed out Personalized is "In app only". Shown only while subscribed.
 */
@Composable
fun ChannelBell(services: AppServices, channelId: String, modifier: Modifier = Modifier, connected: Boolean = true, onChanged: (NotifyLevel) -> Unit = {}) {
    var level by remember(channelId) { mutableStateOf(services.subscriptions.notifyLevel(channelId)) }
    var open by remember { mutableStateOf(false) }
    val real = services.personalizedIsReal()
    val change = rememberBellChange(services)
    Box(modifier) {
        // The right half of the connected pair that starts with the Subscribe button.
        com.greenaltambe.vela.ui.components.ActionChip(
            when (level) { NotifyLevel.ALL -> AppIcons.notificationsActive; NotifyLevel.PERSONALIZED -> AppIcons.notifications; NotifyLevel.NONE -> AppIcons.notificationsOff },
            "", { open = true }, Modifier.testTag("channel.bell"), position = if (connected) com.greenaltambe.vela.ui.components.ActionPosition.TRAILING else com.greenaltambe.vela.ui.components.ActionPosition.ALONE,
        )
        DropdownMenu(open, { open = false }) {
            NotifyLevel.entries.forEach { l ->
                DropdownMenuItem(
                    text = { BellChoice(l, real, l == level) },
                    leadingIcon = { Icon(when (l) { NotifyLevel.ALL -> AppIcons.notificationsActive; NotifyLevel.PERSONALIZED -> AppIcons.notifications; NotifyLevel.NONE -> AppIcons.notificationsOff }, null) },
                    onClick = { open = false; change(channelId, l) { now -> level = now; onChanged(now) } },
                    modifier = Modifier.testTag("channel.bell.${l.name}"),
                )
            }
        }
    }
}


/**
 * Whether Personalized is YouTube's own (signed in, not incognito): the account's notification inbox decides which uploads notify. Otherwise it is
 * "In app only": every new upload gets a row in Notifications and none a system notification.
 */
fun AppServices.personalizedIsReal(): Boolean = !isPrivate && accounts.active.value.isSignedIn

/** The name of [level] as the bell menus show it: Personalized is "In app only" while it cannot be YouTube's own. */
fun NotifyLevel.shownLabel(real: Boolean): String = if (this == NotifyLevel.PERSONALIZED && !real) "In app only" else label

/** One line under each choice of the bell menus, so the three are not guesses. */
fun NotifyLevel.explanation(real: Boolean): String = when (this) {
    NotifyLevel.ALL -> "Every new video, here and as a system notification."
    NotifyLevel.PERSONALIZED -> if (real) "Only the videos YouTube picks for you, here and as a system notification." else "Every new video, listed in Notifications only."
    NotifyLevel.NONE -> "No notifications."
}

@Composable
private fun BellChoice(level: NotifyLevel, real: Boolean, current: Boolean) {
    androidx.compose.foundation.layout.Column {
        Text(level.shownLabel(real) + if (current) "  ✓" else "")
        Text(level.explanation(real), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The one way a bell changes: on this device at once; signed in, then on YouTube too (a change the hourly write limit holds back waits in the queue,
 * and the subscription sync leaves it alone meanwhile). A refusal puts the level back and says why.
 */
fun changeBell(services: AppServices, toasts: com.greenaltambe.vela.ui.look.UndoToasts, scope: kotlinx.coroutines.CoroutineScope, channelId: String, level: NotifyLevel, onChanged: (NotifyLevel) -> Unit = {}) {
    val list = services.subscriptions
    val before = list.notifyLevel(channelId)
    list.setNotifyLevel(channelId, level)
    onChanged(level)
    if (services.isPrivate && services.accounts.active.value.isSignedIn) { toasts.show("Incognito: changed on this device only, not on YouTube."); return }
    val actions = services.actions ?: return
    if (!services.accounts.active.value.isSignedIn || !channelId.startsWith("UC")) return
    scope.launch {
        when (val r = actions.setNotifyLevel(channelId, level)) {
            is com.greenaltambe.vela.auth.ActionResult.Queued -> toasts.show(r.message)
            is com.greenaltambe.vela.auth.ActionResult.Failed -> { list.setNotifyLevel(channelId, before); onChanged(before); toasts.show("Could not change the bell on the account: ${r.message}") }
            else -> {}
        }
    }
}

@Composable
private fun rememberBellChange(services: AppServices): (String, NotifyLevel, (NotifyLevel) -> Unit) -> Unit {
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val own = androidx.compose.runtime.rememberCoroutineScope()
    val scope = LocalAccountScope.current ?: own
    return remember(services, toasts, scope) { { id, l, done -> changeBell(services, toasts, scope, id, l, done) } }
}
