package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.feed.SubscriptionGroup
import com.greenaltambe.vela.feed.SubscriptionGroups
import com.greenaltambe.vela.feed.matchingChannels
import com.greenaltambe.vela.feed.selectShown
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.ChipRow
import com.greenaltambe.vela.ui.components.VelaSearchField
import com.greenaltambe.vela.ui.components.onHold
import com.greenaltambe.vela.ui.components.sheetListMaxHeight
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionGroup
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaCheckRow
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaInfoSheet
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaTextField
import com.greenaltambe.vela.ui.look.LocalUndoToasts
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

internal fun channelCount(n: Int) = "$n ${if (n == 1) "channel" else "channels"}"

/** The Subscriptions page's group chips: All, each group (holding one opens its menu), and a plus for a new one. [selected] null means All. */
@Composable
internal fun GroupChips(groups: List<SubscriptionGroup>, selected: String?, onSelect: (String?) -> Unit, onNew: () -> Unit, onMenu: (SubscriptionGroup) -> Unit) {
    ChipRow(Modifier.testTag("subs.groups")) {
        item(key = "all") { VelaChip("All", selected == null, { onSelect(null) }, Modifier.testTag("subs.group.all")) }
        items(groups, key = { it.id }) { g -> Box(Modifier.onHold("Options for ${g.name}") { onMenu(g) }) { VelaChip(g.name, selected == g.id, { onSelect(g.id) }, Modifier.testTag("subs.group.${g.id}")) } }
        // The plus alone once there are groups: their names need the room. Before that it says what it makes.
        item(key = "new") { VelaChip(if (groups.isEmpty()) "New group" else "", false, onNew, Modifier.testTag("subs.group.new"), AppIcons.add, iconLabel = if (groups.isEmpty()) null else "New group") }
    }
}

/** What can be done with a group itself. */
@Composable
internal fun GroupMenu(services: AppServices, group: SubscriptionGroup, onDismiss: () -> Unit, onEdit: () -> Unit, onDeleted: () -> Unit) {
    val delete = rememberGroupDelete(services, onDeleted)
    VelaItemMenu(
        onDismiss, emptyList(),
        listOf(
            listOf(VelaAction("Edit group", AppIcons.edit, tag = "subs.group.menu.edit", onClick = onEdit)),
            listOf(VelaAction("Delete group", AppIcons.delete, destructive = true, tag = "subs.group.menu.delete") { delete(group) }),
        ),
        Modifier.testTag("subs.group.menu"), title = group.name,
    ) {
        Column {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            Text(channelCount(group.channelIds.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Deletes a group at once, with Undo. The channels in it stay subscribed. */
@Composable
private fun rememberGroupDelete(services: AppServices, onDeleted: () -> Unit): (SubscriptionGroup) -> Unit {
    val toasts = LocalUndoToasts.current
    val store = services.subscriptionGroups
    return { g -> val before = store.groups(); store.delete(g.id); onDeleted(); toasts.show("${g.name} deleted") { store.restore(before) } }
}

/** One channel to choose: its picture, its name and a check box. */
@Composable
internal fun ChannelCheckRow(name: String, avatarUrl: String?, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) =
    VelaCheckRow(name, checked, { onToggle() }, modifier, leading = { Avatar(name, size = VelaTheme.styles.sheet.avatar, url = avatarUrl) })

/**
 * Create a group (when [group] is null) or edit one: its name and which of the subscribed channels are in it ([initialMembers] pre-ticks channels for a
 * new group). Saving with a name that is blank or taken says so instead of closing; Delete removes the group (the channels stay subscribed) and offers Undo.
 */
@Composable
internal fun GroupEditorSheet(
    services: AppServices, group: SubscriptionGroup?, onDismiss: () -> Unit, onSaved: (SubscriptionGroup) -> Unit = {}, onDeleted: () -> Unit = {},
    initialMembers: Set<String> = emptySet(),
) {
    val store = services.subscriptionGroups
    val space = VelaTheme.spacing
    // The channels already in the group come first. The order is set when the editor opens: a row does not move when it is ticked.
    val channels = remember(group) {
        val first = group?.channelIds ?: initialMembers
        services.subscriptions.all().sortedWith(compareBy({ it.channelId !in first }, { it.name.lowercase() }))
    }
    var query by remember(group) { mutableStateOf("") }
    // Only the members, as they were when it was switched on: a row unticked there stays until it is switched off, so it can be ticked again.
    var reviewing by remember(group) { mutableStateOf<Set<String>?>(null) }
    val shown = remember(channels, query, reviewing) { matchingChannels(reviewing?.let { only -> channels.filter { it.channelId in only } } ?: channels, query) { it.name } }
    val shownIds = shown.map { it.channelId }
    val searching = query.isNotBlank()
    val listState = rememberLazyListState()
    // What is found stands right under the field it is typed in, however little room the keyboard leaves.
    LaunchedEffect(query, reviewing) { if (query.isNotEmpty()) listState.requestScrollToItem(1) else if (reviewing != null) listState.requestScrollToItem(0) }
    val focus = LocalFocusManager.current
    var name by remember(group) { mutableStateOf(group?.name.orEmpty()) }
    var members by remember(group) { mutableStateOf(group?.channelIds ?: initialMembers) }
    var problem by remember { mutableStateOf<String?>(null) }
    val delete = rememberGroupDelete(services, onDeleted)
    val save = VelaAction("Save", tag = "group.save") {
        val saved = if (group == null) store.create(name, members)
        else if (store.rename(group.id, name)) { store.setMembers(group.id, members); store.groups().firstOrNull { it.id == group.id } } else null
        if (saved == null) problem = if (name.isBlank()) "Give the group a name" else "There is already a group with this name" else { onSaved(saved); onDismiss() }
    }
    VelaInfoSheet(
        if (group == null) "New group" else "Edit group", onDismiss, Modifier.testTag("group.sheet"), form = true, scrolls = false,
        actions = listOf(save, if (group == null) VelaAction("Cancel", onClick = onDismiss) else VelaAction("Delete group", destructive = true, tag = "group.delete") { onDismiss(); delete(group) }),
    ) {
        val nameField = @Composable { VelaTextField(name, { name = it; problem = null }, "Name", placeholder = "On the water", error = problem, fieldTag = "group.name") }
        if (channels.isEmpty()) { nameField(); Text("You are not subscribed to any channel yet.", style = MaterialTheme.typography.bodyMedium); return@VelaInfoSheet }
        // All of it is one list, so that on a low screen, or over the keyboard, the fields make room for the channels. A long one keeps its height while it is searched: the sheet does not move under the typing.
        val most = sheetListMaxHeight(LIST_HEIGHT, 0.75f)
        LazyColumn(Modifier.weight(1f, fill = false).then(if (channels.size > 5) Modifier.height(most) else Modifier.heightIn(max = most)).testTag("group.channels"), state = listState) {
            item(key = "name") { Box(Modifier.padding(bottom = space.smd)) { nameField() } }
            item(key = "search") { VelaSearchField(query, { query = it }, onSubmit = { focus.clearFocus() }, modifier = Modifier.fillMaxWidth(), placeholder = "Search your channels", compact = true, tag = "group.search") }
            item(key = "count") {
                Row(Modifier.fillMaxWidth().padding(vertical = space.xs), horizontalArrangement = Arrangement.spacedBy(space.sm), verticalAlignment = Alignment.CenterVertically) {
                    // The number is also the way to see only those.
                    Box(Modifier.weight(1f)) {
                        VelaChip(channelCount(members.size), reviewing != null, { reviewing = if (reviewing == null) members else null }, Modifier.testTag("group.selectedOnly"), if (reviewing != null) AppIcons.check else null, enabled = members.isNotEmpty() || reviewing != null)
                    }
                    if (shown.isNotEmpty()) {
                        val every = members.containsAll(shownIds)
                        VelaButton(if (searching || reviewing != null) (if (every) "Unselect shown" else "Select shown") else if (every) "Select none" else "Select all", { members = selectShown(members, shownIds) }, Modifier.testTag("group.all"), ButtonKind.TEXT)
                    }
                }
            }
            if (shown.isEmpty()) item(key = "none") { Text(if (searching) "No ${if (reviewing != null) "selected " else ""}channel matches \"${query.trim()}\"." else "No channel is selected.", Modifier.testTag("group.noMatch"), style = MaterialTheme.typography.bodyMedium) }
            itemsIndexed(shown, key = { _, c -> c.channelId }, contentType = { _, _ -> "channel" }) { i, c ->
                ChannelCheckRow(
                    c.name, c.avatarUrl, c.channelId in members, { members = if (c.channelId in members) members - c.channelId else members + c.channelId },
                    Modifier.clip(groupPart(i, shown.size)).background(VelaTheme.surfaces.sheetGroup).testTag("group.channel.${c.channelId}"),
                )
            }
        }
    }
}

/** The shape of one row of a card that is as long as a list: only the first and the last have its corners. */
@Composable
private fun groupPart(index: Int, count: Int): Shape {
    val whole = VelaTheme.styles.sheet.groupShape as? CornerBasedShape ?: return VelaTheme.styles.sheet.groupShape
    val none = CornerSize(0)
    return whole.copy(
        topStart = if (index == 0) whole.topStart else none, topEnd = if (index == 0) whole.topEnd else none,
        bottomStart = if (index == count - 1) whole.bottomStart else none, bottomEnd = if (index == count - 1) whole.bottomEnd else none,
    )
}

/** The editor's fields and about six channels. */
private val LIST_HEIGHT = 540.dp

/** From a channel's page: the groups this channel belongs to, or a new one that already has it. */
@Composable
internal fun GroupPickerSheet(services: AppServices, channelId: String, channelName: String, onDismiss: () -> Unit) {
    val store = services.subscriptionGroups
    val revision by SubscriptionGroups.revision.collectAsState()
    val groups = remember(revision) { store.groups() }
    var creating by remember { mutableStateOf(false) }
    if (creating) { GroupEditorSheet(services, null, { creating = false }, initialMembers = setOf(channelId)); return }
    VelaInfoSheet("Groups", onDismiss, Modifier.testTag("group.picker"), listOf(VelaAction("Done", tag = "group.pick.done", onClick = onDismiss)), about = channelName) {
        groupRows(groups, channelId, { store.toggle(it.id, channelId) }, { creating = true }).filter { it.isNotEmpty() }.forEach { VelaActionGroup(it) }
    }
}
