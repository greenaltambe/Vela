package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntRect
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.data.NotifyLevel
import com.greenaltambe.vela.data.SubscribedChannel
import com.greenaltambe.vela.feed.SubscriptionGroup
import com.greenaltambe.vela.feed.SubscriptionGroups
import com.greenaltambe.vela.feed.hasInk
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** "3 days ago", or that no video has been seen: what a channel of the list says about itself. [before] begins it, such as "Newest". */
@Composable
internal fun newestText(services: AppServices, channel: SubscribedChannel, before: String): String {
    val age = formatAge(channel.newestAt, services.clock.now())
    val looking by services.feed.refreshing.collectAsState()
    val checkedAt by services.feed.checkedAt.collectAsState()
    return if (age != null) "$before $age" else if (looking) "Looking for videos" else if (checkedAt == null) "Not checked yet" else "No video found"
}

/** The channel's name, or a word in its place: YouTube can list a channel without one, which a later refresh fills in. */
internal val SubscribedChannel.shownName: String get() = if (name.hasInk()) name else "Channel without a name"

/**
 * What can be done with a channel you follow: [channel], or none while that is null. The notifications and the groups open inside it. Unsubscribing happens at
 * once and can be undone, with its bell. [onChanged] runs after every change. Keep it in the page also while it is closed: a new group is made after it has gone.
 */
@Composable
internal fun ChannelMenu(services: AppServices, navigator: Navigator, channel: SubscribedChannel?, onClose: () -> Unit, onChanged: (SubscribedChannel) -> Unit, anchor: IntRect? = null) {
    var grouping by remember { mutableStateOf<SubscribedChannel?>(null) }
    grouping?.let { c -> GroupEditorSheet(services, null, { grouping = null }, initialMembers = setOf(c.channelId)) }
    val unsubscribe = rememberUnsubscribe(services, onChanged)
    val bell = rememberBellChange(services)
    val c = channel ?: return
    var level by remember(c.channelId) { mutableStateOf(services.subscriptions.notifyLevel(c.channelId)) }
    val real = services.personalizedIsReal()
    val store = services.subscriptionGroups
    val revision by SubscriptionGroups.revision.collectAsState()
    val groups = remember(revision) { store.groups() }
    VelaItemMenu(
        onClose, emptyList(),
        listOf(
            listOf(
                VelaAction("Go to channel", AppIcons.account, tag = "subs.menu.open") { navigator.push(Route.Channel(c.channelId, c.name)) },
                VelaAction("Notifications", level.bell(), value = level.shownLabel(real), tag = "subs.menu.bell", page = VelaActionPage("Notifications", listOf(bellChoices(level, real, stays = true) { l -> bell(c.channelId, l) { level = it; onChanged(c) } }))) {},
                VelaAction("Groups", AppIcons.playlist, value = groups.filter { c.channelId in it.channelIds }.joinToString(", ") { it.name }.ifEmpty { "None" }, tag = "subs.menu.groups", page = VelaActionPage("Groups", groupRows(groups, c.channelId, { store.toggle(it.id, c.channelId) }) { grouping = c })) {},
            ),
            listOf(VelaAction("Unsubscribe", AppIcons.close, destructive = true, tag = "subs.unsubscribe") { unsubscribe(c) }),
        ),
        Modifier.testTag("subs.menu"), anchor, c.name,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.name, size = VelaTheme.styles.sheet.avatar, url = c.avatarUrl)
            Column {
                Text(c.shownName.colorEmoji(), style = MaterialTheme.typography.titleSmall)
                Text(newestText(services, c, "Newest video"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The groups a channel can be in, as switches, and a new one that already has it. */
@Composable
internal fun groupRows(groups: List<SubscriptionGroup>, channelId: String, onToggle: (SubscriptionGroup) -> Unit, onNew: () -> Unit): List<List<VelaAction>> = listOf(
    groups.map { g -> VelaAction(g.name, checked = channelId in g.channelIds, tag = "group.pick.${g.id}") { onToggle(g) } },
    listOf(VelaAction("New group", AppIcons.add, tag = "group.pick.new", onClick = onNew)),
)

/** Unsubscribes at once, with an Undo that also brings the bell back. */
@Composable
private fun rememberUnsubscribe(services: AppServices, onChanged: (SubscribedChannel) -> Unit): (SubscribedChannel) -> Unit {
    val change = rememberSubscriptionChange(services)
    val bell = rememberBellChange(services)
    val toasts = LocalUndoToasts.current
    return { c ->
        val level = services.subscriptions.notifyLevel(c.channelId)
        change(c.channelId, c.name, c.avatarUrl, false) { onChanged(c) }
        val where = if (services.isPrivate && services.accounts.active.value.isSignedIn) " on this device only" else ""
        toasts.show("Unsubscribed from ${c.name}$where") {
            change(c.channelId, c.name, c.avatarUrl, true) { onChanged(c) }
            c.newestAt?.let { services.subscriptions.setNewest(mapOf(c.channelId to it)) }
            if (level != NotifyLevel.PERSONALIZED) bell(c.channelId, level) { onChanged(c) }
            onChanged(c)
        }
    }
}
