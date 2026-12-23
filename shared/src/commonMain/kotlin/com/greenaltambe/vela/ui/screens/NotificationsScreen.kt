@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.EmptyState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.data.NotificationEntry
import com.greenaltambe.vela.data.NotificationKind
import com.greenaltambe.vela.data.DownloadState
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.ChipRow
import com.greenaltambe.vela.ui.components.DeferredRemoval
import com.greenaltambe.vela.ui.components.LibraryScaffold
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.components.listHeading
import com.greenaltambe.vela.ui.designsystem.ButtonKind
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaButton
import com.greenaltambe.vela.ui.designsystem.VelaCardGroup
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaIconButton
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaListItem
import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.designsystem.VelaRowEnd
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.pageGround

/** "Today", "Yesterday" or the date, for grouping the feed. */
internal fun dayLabel(at: kotlin.time.Instant, now: kotlin.time.Instant, offsetMinutes: Int): String {
    val day = (at.toEpochMilliseconds() + offsetMinutes * 60_000L).floorDiv(86_400_000L)
    val today = (now.toEpochMilliseconds() + offsetMinutes * 60_000L).floorDiv(86_400_000L)
    return when (today - day) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> java.time.LocalDate.ofEpochDay(day).toString()
    }
}

/** What the chips narrow the feed to. */
private enum class NoteFilter(val label: String, val tag: String) {
    ALL("All", "all"), UNREAD("Unread", "unread"), VIDEOS("Videos", "videos"), DOWNLOADS("Downloads", "downloads"), ALERTS("Alerts", "alerts");

    fun keeps(e: NotificationEntry): Boolean = when (this) {
        ALL -> true
        UNREAD -> !e.read
        VIDEOS -> e.isUpload
        DOWNLOADS -> e.kind == NotificationKind.DOWNLOAD_DONE || e.kind == NotificationKind.DOWNLOAD_FAILED
        ALERTS -> e.kind == NotificationKind.HEALTH || (e.kind == NotificationKind.ACCOUNT && !e.isUpload)
    }
}

private val NotificationEntry.isUpload: Boolean get() = kind == NotificationKind.UPLOAD || (kind == NotificationKind.ACCOUNT && channelName.isNotBlank())

/** Videos from one channel on one day fold into one row from this many on. */
internal const val FOLD_AT = 3

/** A line of the feed: one notification, or a channel's burst of uploads folded into one. */
internal sealed interface NoteRow {
    class Single(val entry: NotificationEntry) : NoteRow
    class Stack(val key: String, val channelId: String, val channelName: String, val entries: List<NotificationEntry>) : NoteRow
}

/** [entries] (one day, newest first) as lines: [fold] or more uploads of one channel become one [NoteRow.Stack] where the first of them stood. */
internal fun noteRows(entries: List<NotificationEntry>, day: String, fold: Int = FOLD_AT): List<NoteRow> {
    val byChannel = entries.filter { it.kind == NotificationKind.UPLOAD && it.channelId.isNotBlank() }.groupBy { it.channelId }.filterValues { it.size >= fold }
    val placed = HashSet<String>()
    val rows = ArrayList<NoteRow>()
    for (e in entries) {
        val burst = byChannel[e.channelId]
        if (e.kind == NotificationKind.UPLOAD && burst != null) { if (placed.add(e.channelId)) rows += NoteRow.Stack("$day|${e.channelId}", e.channelId, e.channelName, burst) }
        else rows += NoteRow.Single(e)
    }
    return rows
}

/** The notification feed: new uploads, downloads, health alerts, newest first, grouped by day; unread rows are bold with a dot. */
@Composable
fun NotificationsScreen(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val revision by services.notificationsRevision.collectAsState()
    val blockedRevision by services.blocklist.revision.collectAsState()
    val scope = rememberCoroutineScope()
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val removal = remember { DeferredRemoval<Long>(scope, toasts) }
    var filter by remember { mutableStateOf(NoteFilter.ALL) }
    var open by remember { mutableStateOf(setOf<String>()) }
    val all = remember(revision, services.activeId, blockedRevision) { services.notifications.recent().filterNot { it.channelId.isNotBlank() && services.blocklist.isBlocked(it.channelId) } }
    val items = all.filter { it.id !in removal.hidden }
    val shown = items.filter(filter::keeps)
    val now = services.clock.now()
    val offset = services.utcOffsetMinutes()
    val unread = items.count { !it.read }
    val days = remember(shown, offset) { shown.groupBy { dayLabel(it.createdAt, now, offset) }.map { (label, rows) -> label to noteRows(rows, label) } }
    // The pictures of the channels you subscribe to, to put on the rows of their uploads.
    val avatars = remember(revision, services.activeId) { services.subscriptions.all().associate { it.channelId to it.avatarUrl } }
    val underBar = com.greenaltambe.vela.ui.nav.LocalTranslucentBars.current
    val wide = com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT

    // As it was when the page opened, so the arrow does not come and go while another page slides over this one.
    val canGoBack = remember { navigator.canGoBack }
    LibraryScaffold(
        "Notifications", modifier, subtitle = if (unread > 0) "$unread unread" else "Nothing new", onBack = if (canGoBack) ({ navigator.back() }) else null, listTag = "notifications.list",
        barActions = {
            VelaIconButton(AppIcons.check, "Mark all as read", { services.notifications.markAllRead(services.clock.now()) }, Modifier.testTag("notifications.markAll"), enabled = unread > 0)
            VelaIconButton(AppIcons.settings, "Notification settings", { navigator.push(Route.SettingsPage("notifications")) }, Modifier.testTag("notifications.settings"))
        },
        endSide = if (wide) ({ NotificationShortcuts(services, navigator) }) else null,
    ) {
        item(key = "chips", contentType = "chips") {
            ChipRow(Modifier.testTag("notifications.chips")) {
                items(NoteFilter.entries.size) { i ->
                    val f = NoteFilter.entries[i]
                    VelaChip(f.label, f == filter, { filter = f }, Modifier.testTag("notifications.filter.${f.tag}"))
                }
            }
        }
        if (shown.isEmpty()) item(key = "empty") {
            when {
                items.isEmpty() -> EmptyState("Nothing yet. New videos from your subscriptions, finished downloads and alerts show up here.")
                filter == NoteFilter.UNREAD -> EmptyState("You are up to date.", actionLabel = "Notification settings", onAction = { navigator.push(Route.SettingsPage("notifications")) })
                else -> EmptyState("Nothing here.")
            }
        }
        days.forEach { (label, rows) ->
            listHeading("h-$label", underBar) { DayLabel(label) }
            items(rows.size, key = { i -> when (val r = rows[i]) { is NoteRow.Single -> "n-${r.entry.id}"; is NoteRow.Stack -> "s-${r.key}" } }, contentType = { "row" }) { i ->
                when (val r = rows[i]) {
                    is NoteRow.Single -> {
                        val remove = { removal.remove(listOf(r.entry.id), "Notification removed") { services.notifications.delete(r.entry.id) } }
                        SwipeAway(r.entry, remove) { NotificationLine(services, navigator, r.entry, avatars[r.entry.channelId], onRemove = remove) }
                    }
                    is NoteRow.Stack -> Column {
                        val expanded = r.key in open
                        StackLine(services, r, avatars[r.channelId], expanded) { open = if (expanded) open - r.key else open + r.key }
                        if (expanded) Column(Modifier.padding(start = 56.dp).testTag("notification.stackRows")) {
                            r.entries.forEach { e ->
                                NotificationLine(services, navigator, e, null, child = true) { removal.remove(listOf(e.id), "Notification removed") { services.notifications.delete(e.id) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A row that is removed by swiping it to the start (with Undo from the toast), for a touch screen; with a mouse the menu has Remove. */
@Composable
private fun SwipeAway(e: NotificationEntry, onRemove: () -> Unit, content: @Composable () -> Unit) {
    if (com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) { content(); return }
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { if (it == SwipeToDismissBoxValue.EndToStart) { onRemove(); true } else false })
    SwipeToDismissBox(
        state, enableDismissFromStartToEnd = false, modifier = Modifier.testTag("notification.swipe"),
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer), contentAlignment = Alignment.CenterEnd) {
                Icon(AppIcons.delete, "Remove", Modifier.padding(end = Spacing.lg), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) { Box(Modifier.pageGround()) { content() } }
}

private fun open(services: AppServices, navigator: Navigator, e: NotificationEntry) {
    services.notifications.markRead(e.id, services.clock.now())
    when (e.kind) {
        NotificationKind.UPLOAD -> navigator.push(Route.Video(VideoSummary(e.videoId, e.title, e.channelId, e.channelName)))
        NotificationKind.DOWNLOAD_DONE, NotificationKind.DOWNLOAD_FAILED -> navigator.push(Route.Downloads)
        NotificationKind.HEALTH -> navigator.push(Route.Health)
        NotificationKind.ACCOUNT -> if (e.videoId.isNotBlank()) navigator.push(Route.Video(VideoSummary(e.videoId, e.title, e.channelId, e.channelName)))
    }
}

/** The dot that says unread: it always takes its place, so read and unread rows line up. */
@Composable
private fun UnreadDot(unread: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp), contentAlignment = Alignment.Center) {
        if (unread) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape).testTag("notification.unread"))
    }
}

/** One notification as a flat row of the page: the dot, who it is from, what happened and when, the video's picture, and the three dots. */
@Composable
private fun NotificationLine(services: AppServices, navigator: Navigator, e: NotificationEntry, channelAvatarUrl: String?, child: Boolean = false, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var place by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val scheme = MaterialTheme.colorScheme
    val isUpload = e.isUpload
    val thumb = e.thumbnailUrl ?: if (e.videoId.isNotBlank()) "https://i.ytimg.com/vi/${e.videoId}/mqdefault.jpg" else null
    val press = VelaTheme.styles.video.pressShape
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    if (menu) NotificationMenu(services, navigator, e, place?.inWindow(), { menu = false }, onRemove)
    Row(Modifier.fillMaxWidth().testTag("notification.row"), verticalAlignment = Alignment.Top) {
        Row(
            Modifier.weight(1f).clip(press).clickable(role = Role.Button, onClick = { open(services, navigator, e) }).padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.smd),
        ) {
            UnreadDot(!e.read, Modifier.padding(top = 18.dp))
            if (!child) {
                if (isUpload) Box(Modifier.testTag("notification.channelAvatar")) { com.greenaltambe.vela.ui.components.Avatar(e.channelName, size = 44.dp, url = channelAvatarUrl) }
                else KindIcon(e.kind)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // A notification saved without a title (a download of a video that had none) leads with its message instead of an empty line.
                val headline = if (isUpload && !child) e.channelName else e.title.ifBlank { e.body.ifBlank { "Notification" } }
                Text(headline.colorEmoji(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = if (e.read) FontWeight.Medium else FontWeight.Bold)
                val body = if (isUpload) (if (child) null else "Uploaded: ${e.title}") else e.body.takeIf { it.isNotBlank() && it != headline }
                if (body != null) Text(body.colorEmoji(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                formatAge(e.createdAt, services.clock.now())?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1) }
                NoteButtons(services, navigator, e, toasts)
            }
            if (isUpload && thumb != null) {
                AsyncImage(thumb, null, Modifier.size(width = if (child) 80.dp else 96.dp, height = if (child) 45.dp else 54.dp).clip(MaterialTheme.shapes.medium).background(scheme.surfaceContainerHigh), contentScale = ContentScale.Crop)
            }
        }
        VelaRowEnd(Modifier.padding(top = Spacing.xs)) {
            Box(Modifier.onGloballyPositioned { place = it }) { VelaMoreButton("Options", { menu = true }, Modifier.testTag("notification.menu")) }
        }
    }
}

@Composable
private fun KindIcon(kind: NotificationKind) {
    val scheme = MaterialTheme.colorScheme
    val failed = kind == NotificationKind.DOWNLOAD_FAILED
    Box(Modifier.size(44.dp).clip(CircleShape).background(if (failed) scheme.errorContainer else scheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(
            when (kind) { NotificationKind.DOWNLOAD_DONE -> AppIcons.downloaded; NotificationKind.DOWNLOAD_FAILED, NotificationKind.HEALTH -> AppIcons.info; else -> AppIcons.notifications },
            null, tint = if (failed) scheme.onErrorContainer else scheme.onSecondaryContainer,
        )
    }
}

/** The one button that fixes what a row is about: a failed download is tried again, an alert is opened. */
@Composable
private fun NoteButtons(services: AppServices, navigator: Navigator, e: NotificationEntry, toasts: com.greenaltambe.vela.ui.look.UndoToasts) {
    when (e.kind) {
        NotificationKind.DOWNLOAD_FAILED -> Row(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            VelaButton("Try again", {
                val manager = services.downloads?.manager
                val failed = manager?.items?.value?.firstOrNull { it.state == DownloadState.FAILED && it.title == e.title }
                services.notifications.markRead(e.id, services.clock.now())
                if (failed != null) { manager.retry(failed.id); toasts.show("Trying again") } else navigator.push(Route.Downloads)
            }, Modifier.testTag("notification.retry"), ButtonKind.SECONDARY)
            VelaButton("Open Downloads", { open(services, navigator, e) }, Modifier.testTag("notification.openDownloads"), ButtonKind.TEXT)
        }
        NotificationKind.HEALTH -> VelaButton("Open Health", { open(services, navigator, e) }, Modifier.padding(top = Spacing.xs).testTag("notification.openHealth"), ButtonKind.SECONDARY)
        else -> {}
    }
}

/** A channel's burst of uploads as one row: its picture with the count, the first titles, and a chevron that opens the videos in place. */
@Composable
private fun StackLine(services: AppServices, r: NoteRow.Stack, avatarUrl: String?, expanded: Boolean, onToggle: () -> Unit) {
    val unread = r.entries.any { !it.read }
    Row(
        Modifier.fillMaxWidth().clip(VelaTheme.styles.video.pressShape).clickable(role = Role.Button, onClickLabel = if (expanded) "Fold" else "Show the videos", onClick = onToggle).padding(vertical = Spacing.sm).testTag("notification.stack"),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.smd),
    ) {
        UnreadDot(unread, Modifier.padding(top = 18.dp))
        Box {
            com.greenaltambe.vela.ui.components.Avatar(r.channelName, size = 44.dp, url = avatarUrl)
            Text(
                "${r.entries.size}", Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(r.channelName.colorEmoji(), style = MaterialTheme.typography.titleSmall, fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${r.entries.size} new videos: ${r.entries.first().title} and ${r.entries.size - 1} more".colorEmoji(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            formatAge(r.entries.first().createdAt, services.clock.now())?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
        Box(Modifier.size(VelaTheme.styles.target), contentAlignment = Alignment.Center) { Icon(if (expanded) AppIcons.chevronUp else AppIcons.chevronDown, if (expanded) "Fold" else "Show the videos", Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What holding a row or its dots opens: read or unread, the channel, its bell, and Remove. The same menu as a video's. */
@Composable
private fun NotificationMenu(services: AppServices, navigator: Navigator, e: NotificationEntry, anchor: androidx.compose.ui.unit.IntRect?, onClose: () -> Unit, onRemove: () -> Unit) {
    val bell = rememberBellChange(services)
    var level by remember(e.channelId) { mutableStateOf(if (e.channelId.isBlank()) null else services.subscriptions.notifyLevel(e.channelId)) }
    val real = services.personalizedIsReal()
    val channel = e.channelId.isNotBlank() && e.isUpload
    val first = listOfNotNull(
        if (e.read) VelaAction("Mark as unread", AppIcons.notifications, tag = "notification.menu.unread") { services.notifications.markUnread(e.id) }
        else VelaAction("Mark as read", AppIcons.check, tag = "notification.menu.read") { services.notifications.markRead(e.id, services.clock.now()) },
        if (channel) VelaAction("Go to channel", AppIcons.account, tag = "notification.menu.channel") { navigator.push(Route.Channel(e.channelId, e.channelName)) } else null,
        level?.takeIf { channel }?.let { l ->
            VelaAction(
                "Notifications from this channel", l.bell(), value = l.shownLabel(real), tag = "notification.menu.bell",
                page = VelaActionPage("Notifications", listOf(bellChoices(l, real, stays = true) { n -> bell(e.channelId, n) { level = it } })),
            )
        },
    )
    VelaItemMenu(
        onClose, emptyList(), listOf(first, listOf(VelaAction("Remove", AppIcons.delete, destructive = true, tag = "notification.menu.remove") { onRemove() })),
        Modifier.testTag("notification.menu.sheet"), anchor, e.title.ifBlank { "Notification" },
    ) { Text((if (e.isUpload) e.title else e.title.ifBlank { e.body }).colorEmoji(), style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis) }
}

/** On a wide window: the settings that already exist, one press away. */
@Composable
private fun NotificationShortcuts(services: AppServices, navigator: Navigator) {
    val revision by services.settings.revision.collectAsState()
    val on = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.notifySystem) }
    VelaCardGroup(Modifier.testTag("notifications.shortcuts")) {
        if (com.greenaltambe.vela.core.settings.Settings.notifySystem in services.shownSettings) VelaListItem("System notifications", supporting = "New videos and alerts on this device", value = if (on) "On" else "Off", onClick = { navigator.push(Route.SettingsPage("notifications")) })
        VelaListItem("Bell for every channel", supporting = "Opens All channels", onClick = { navigator.push(Route.ManageSubscriptions) }, trailing = { Icon(AppIcons.chevronRight, null) })
        VelaListItem("All notification settings", onClick = { navigator.push(Route.SettingsPage("notifications")) }, trailing = { Icon(AppIcons.chevronRight, null) })
    }
}
