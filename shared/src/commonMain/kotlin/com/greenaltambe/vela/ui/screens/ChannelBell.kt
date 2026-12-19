@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.ui.player.rememberPlayerHaptics
import com.greenaltambe.vela.ui.player.HapticKind
import com.greenaltambe.vela.ui.look.VelaMotion
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.PlatformTarget
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.extractor.VideoChannel
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
 * Subscribe on the video page: one button that keeps its place and shape. Near black it asks; once subscribed it is as quiet as the tiles under it, and its bell shows
 * how much the channel may notify. Pressed then, it opens what can be done with the subscription. [tight] drops the word for the arrow of a menu, where a long name needs the room.
 */
@Composable
fun SubscribeControl(services: AppServices, channel: VideoChannel, subscribed: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, tight: Boolean = false) {
    var level by remember(channel.id, subscribed) { mutableStateOf(services.subscriptions.notifyLevel(channel.id)) }
    var open by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val real = services.personalizedIsReal()
    val change = rememberBellChange(services)
    Box(Modifier.onGloballyPositioned { place = it }, propagateMinConstraints = true) {
        SubscribePill(
            subscribed, { if (subscribed) open = true else onToggle() }, modifier.testTag(if (subscribed) "video.subscribed" else "video.subscribe"), level.bell(), tight,
            if (subscribed) "Subscribed, notifications: ${level.shownLabel(real)}" else null,
        )
        if (open) VelaItemMenu(
            { open = false }, emptyList(),
            listOf(bellChoices(level, real) { l -> change(channel.id, l) { now -> level = now } }, listOf(VelaAction("Unsubscribe", AppIcons.close, destructive = true, tag = "video.unsubscribe", onClick = onToggle))),
            Modifier.testTag("channel.bell.sheet"), place?.inWindow(), "Subscription to ${channel.name}",
        ) { ChannelSubject(channel) }
    }
}

/** The look of every Subscribe button on the video page: near black with the word, or quiet once [subscribed], with an optional [bell]. */
@Composable
fun SubscribePill(subscribed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, bell: ImageVector? = null, tight: Boolean = false, spoken: String? = null) {
    val haptics = rememberPlayerHaptics()
    val c = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val s = VelaTheme.styles.button
    val fill by animateColorAsState(if (subscribed) VelaTheme.surfaces.sheetGroup else c.primary, VelaMotion.tween(motion), label = "subscribe")
    val ink by animateColorAsState(if (subscribed) c.onSurface else c.onPrimary, VelaMotion.tween(motion), label = "subscribe text")
    PlatformTarget {
        Surface(
            { haptics.perform(if (subscribed) HapticKind.TICK else HapticKind.CONFIRM); onClick() },
            modifier.semantics { if (spoken != null) contentDescription = spoken }, shape = s.shape, color = fill, contentColor = ink,
        ) {
            AnimatedContent(
                subscribed, contentAlignment = Alignment.Center, label = "subscribe word",
                transitionSpec = { fadeIn(VelaMotion.tween(motion)) togetherWith fadeOut(VelaMotion.tween(motion, VelaMotion.Level.QUICK)) using SizeTransform(clip = false) { _, _ -> VelaMotion.tween(motion) } },
            ) { on ->
                Row(
                    Modifier.heightIn(min = VelaTheme.styles.videoPage.control).padding(horizontal = VelaTheme.spacing.md), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (on && bell != null) Icon(bell, null, Modifier.size(s.icon))
                    if (on && bell != null && tight) Icon(AppIcons.chevronDown, null, Modifier.size(s.icon))
                    else Text(if (on) "Subscribed" else "Subscribe", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Every channel of a collaboration: press one to open it, or subscribe to any of them here. */
@Composable
fun ChannelsSheet(services: AppServices, channels: List<VideoChannel>, onDismiss: () -> Unit, onOpen: (VideoChannel) -> Unit) {
    val change = rememberSubscriptionChange(services)
    VelaInfoSheet("Channels in this video", onDismiss, Modifier.testTag("video.channels")) {
        Column(Modifier.fillMaxWidth().clip(VelaTheme.styles.sheet.groupShape).background(VelaTheme.surfaces.sheetGroup)) {
            channels.forEach { c ->
                var on by remember(c.id) { mutableStateOf(services.subscriptions.isSubscribed(c.id)) }
                Row(
                    Modifier.testTag("video.channels.${c.id}").fillMaxWidth().clickable(role = Role.Button) { onOpen(c) }.padding(VelaTheme.spacing.smd),
                    horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChannelSubject(c, Modifier.weight(1f))
                    SubscribePill(on, { change(c.id, c.name, c.avatarUrl, !on) { on = it } }, Modifier.testTag("video.channels.subscribe.${c.id}"))
                }
            }
        }
    }
}

private fun LayoutCoordinates.inWindow(): IntRect? = if (isAttached) IntRect(positionInWindow().round(), size) else null

/** A channel as the subject of a menu or a row: its picture, name and subscribers. */
@Composable
private fun ChannelSubject(channel: VideoChannel, modifier: Modifier = Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically) {
    Avatar(channel.name, size = VelaTheme.styles.videoPage.avatar, url = channel.avatarUrl)
    Column {
        Text(channel.name, style = MaterialTheme.typography.titleSmall)
        if (channel.subscribersText != null) Text(channel.subscribersText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun NotifyLevel.bellSlot() = when (this) { NotifyLevel.ALL -> IconSlot.NOTIFICATIONS_ACTIVE; NotifyLevel.PERSONALIZED -> IconSlot.NOTIFICATIONS; NotifyLevel.NONE -> IconSlot.NOTIFICATIONS_OFF }

@Composable
private fun NotifyLevel.bell(): ImageVector = AppIcons.of(bellSlot())

/** How much a channel may notify, as the rows of a menu. */
@Composable
private fun bellChoices(level: NotifyLevel, real: Boolean, onChange: (NotifyLevel) -> Unit): List<VelaAction> =
    NotifyLevel.entries.map { l -> VelaAction(l.shownLabel(real), l.bell(), l.explanation(real), selected = l == level, tag = "channel.bell.${l.name}") { onChange(l) } }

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
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(modifier.onGloballyPositioned { place = it }) {
        // The right half of the connected pair that starts with the Subscribe button.
        com.greenaltambe.vela.ui.components.ActionChip(
            level.bell(),
            "", { open = true }, Modifier.testTag("channel.bell"), position = if (connected) com.greenaltambe.vela.ui.components.ActionPosition.TRAILING else com.greenaltambe.vela.ui.components.ActionPosition.ALONE,
        )
        if (open) VelaItemMenu(
            { open = false }, emptyList(), listOf(bellChoices(level, real) { l -> change(channelId, l) { now -> level = now; onChanged(now) } }),
            Modifier.testTag("channel.bell.sheet"), place?.inWindow(), "Notifications",
        ) { Text("Notifications from this channel", style = MaterialTheme.typography.titleSmall) }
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
