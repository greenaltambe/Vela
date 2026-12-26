package com.greenaltambe.vela.ui.screens

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.round
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionPage
import com.greenaltambe.vela.ui.designsystem.VelaItemMenu
import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.designsystem.VelaVideoSubject
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedContext
import com.greenaltambe.vela.feed.WatchedLookup
import com.greenaltambe.vela.feed.standardFeedPipeline
import com.greenaltambe.vela.modules.dearrow.DeArrowStep
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The three dots on a video, and everything its menu does. On a desktop a right click on the card opens it too. */
@Composable
fun VideoMenu(
    services: AppServices, video: VideoSummary, modifier: Modifier = Modifier,
    /** Home only: send this video, or its whole channel, away from Home (with an Undo there). */
    onNotInterested: (() -> Unit)? = null, onHideChannel: (() -> Unit)? = null,
    /** Continue watching only: take this video off the shelf (it returns when watched again), or delete every watch of it from this device's history. */
    onRemoveFromContinue: (() -> Unit)? = null, onRemoveFromHistory: (() -> Unit)? = null,
    /** Called after "Mark as watched" and after its Undo, for a list that shows what the history holds (Continue watching). */
    onMarkedWatched: (() -> Unit)? = null,
    /** In the queue: take it out again. */ onRemoveFromQueue: (() -> Unit)? = null,
    /** On the page of this very video, where its quick actions, the channel and sharing are in view already: what else the page offers. */ page: List<VelaAction>? = null,
    /** The dots themselves, where they are not a card's. */ button: (@Composable (String, () -> Unit) -> Unit)? = null,
    /** A page's own actions on this video: [before] stands as a group under the quick actions (moving it in a playlist), [last] ends the menu (taking it out of this list). */
    before: List<VelaAction> = emptyList(), last: List<VelaAction> = emptyList(),
) {
    var open by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var dots by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    // Where the menu opens on a desktop: at the dots, or at the pointer after a right click.
    var anchor by remember { mutableStateOf<androidx.compose.ui.unit.IntRect?>(null) }
    val request = com.greenaltambe.vela.ui.components.LocalCardMenuRequest.current
    var answered by remember(request) { mutableStateOf(request?.count ?: 0) }
    LaunchedEffect(request?.count) { if (request != null && request.count > answered) { answered = request.count; anchor = null; open = true } }

    if (download) DownloadDialog(services, listOf(video), onDismiss = { download = false })
    if (creating) {
        val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
        NewPlaylistDialog(services, onDismiss = { creating = false }) { name, synced ->
            creating = false
            services.playlistService.launch {
                val made = services.playlistService.create(name, synced)
                val id = made.id
                if (id == null || !made.ok) { toasts.show(made.message ?: "Could not create the playlist"); return@launch }
                val r = services.playlistService.add(id, listOf(video))
                if (!r.ok) toasts.show(r.message ?: "Could not save to $name") else toasts.show("Added to $name") { services.playlistService.launch { services.playlistService.remove(id, listOf(video.id)) } }
            }
        }
    }
    val show = { anchor = dots?.takeIf { it.isAttached }?.let { c -> androidx.compose.ui.unit.IntRect(c.positionInWindow().round(), c.size) }; open = true }
    Box(modifier.onGloballyPositioned { dots = it }) {
        if (button != null) button("More options for ${video.title}", show)
        else VelaMoreButton("More options for ${video.title}", show, Modifier.testTag("video.menu"))
        if (open) VideoMenuActions(
            services, video, anchor, onDismiss = { open = false }, onDownload = { download = true }, onNewPlaylist = { creating = true }, onNotInterested, onHideChannel,
            onRemoveFromContinue, onRemoveFromHistory, onMarkedWatched, onRemoveFromQueue, page, before, last,
        )
    }
}

/** What can be done with a video, in the app's one order: quick actions, save and share, then less of this. */
@Composable
private fun VideoMenuActions(
    services: AppServices, video: VideoSummary, anchor: androidx.compose.ui.unit.IntRect?, onDismiss: () -> Unit, onDownload: () -> Unit, onNewPlaylist: () -> Unit,
    onNotInterested: (() -> Unit)?, onHideChannel: (() -> Unit)?, onRemoveFromContinue: (() -> Unit)?, onRemoveFromHistory: (() -> Unit)?, onMarkedWatched: (() -> Unit)?,
    onRemoveFromQueue: (() -> Unit)?, page: List<VelaAction>?, before: List<VelaAction>, last: List<VelaAction>,
) {
    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val navigator = com.greenaltambe.vela.ui.nav.LocalNavigator.current
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    val incognito = com.greenaltambe.vela.ui.LocalIncognitoActions.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val revision = playlistRevision(services)
    val lists = remember(revision) { services.playlists.all().filter { !it.isReadOnly }.map { it to services.playlists.contains(it.id, video.id) } }
    val downloaded = remember(video.id) { services.downloads?.isDownloaded(video.id) == true }
    val channels = if (page == null) rememberChannels(services, video) else video.channels
    val pictures = channels.mapNotNull { it.avatarUrl }.ifEmpty { listOfNotNull(video.channelAvatarUrl) }.take(2)
    // Hiding and blocking are about the uploader: a collaboration's own name ("A and B") names them all.
    val uploader = video.channels.firstOrNull()?.name ?: video.channelName
    val channel = uploader.ifBlank { "this channel" }
    fun openChannel(id: String, name: String) { navigator?.push(com.greenaltambe.vela.ui.nav.Route.Channel(id, name, if (id.isBlank()) video.id else "")) }

    fun queue(done: String, add: (com.greenaltambe.vela.ui.nav.Navigator) -> com.greenaltambe.vela.ui.nav.Navigator.QueueResult) {
        if (navigator == null) return
        val before = navigator.queue
        when (add(navigator)) {
            com.greenaltambe.vela.ui.nav.Navigator.QueueResult.QUEUED -> toasts.show(done) { navigator.restoreQueue(before) }
            com.greenaltambe.vela.ui.nav.Navigator.QueueResult.ALREADY_PLAYING -> toasts.show("Already playing")
            com.greenaltambe.vela.ui.nav.Navigator.QueueResult.STARTED -> {}
        }
    }
    fun toggle(list: com.greenaltambe.vela.data.PlaylistSummary, has: Boolean) = toggleInPlaylist(scope, services, toasts, list, video, has) {}

    // Queue: play it right after this one, or at the end. With nothing playing, either starts it.
    val quick = listOfNotNull(
        if (navigator != null) VelaAction("Play next", AppIcons.skipNext, tag = "video.menu.playNext") { queue("Plays next") { it.playNextUp(video) } } else null,
        if (navigator != null) VelaAction("Add to queue", AppIcons.playlist, short = "Queue", tag = "video.menu.addToQueue") { queue("Added to queue") { it.addToQueue(video) } } else null,
        lists.firstOrNull { it.first.isWatchLater }?.let { (list, has) ->
            VelaAction(if (has) "In Watch later" else "Save to Watch later", AppIcons.of(com.greenaltambe.vela.ui.theme.IconSlot.WATCH_LATER, has), short = "Watch later", selected = has, tag = "video.menu.watchLater") { toggle(list, has) }
        },
        if (services.downloads != null) VelaAction(if (downloaded) "Downloaded" else "Download", if (downloaded) AppIcons.downloaded else AppIcons.download, short = "Download", selected = downloaded, tag = "video.menu.download") { onDownload() } else null,
    )
    val playlists = VelaActionPage("Save to playlist", playlistRows(lists.map { it.first }, lists.filter { it.second }.map { it.first.id }.toSet(), { "video.menu.playlist.${it.id}" }, "video.menu.newPlaylist", onNewPlaylist, ::toggle))
    // Marking as watched, "not interested" and hiding are lasting notes about the viewer (and maybe in the account): never taken while incognito.
    val noted = !services.isPrivate
    val keep = listOfNotNull(
        VelaAction("Save to playlist", AppIcons.save, page = playlists, tag = "video.menu.save"),
        VelaAction(if (share != null) "Share" else "Copy link", AppIcons.share, tag = "video.menu.share") {
            val link = "https://youtu.be/${video.id}"
            if (share != null) share(video.title, link) else clipboard.setText(androidx.compose.ui.text.AnnotatedString(link))
        },
        if (video.channelId.isNotBlank() || video.id.isNotBlank()) VelaAction(
            "Go to channel", AppIcons.account, tag = "video.menu.channel", pictures = pictures,
            // A collaboration has several: they are listed, the uploader first.
            page = if (channels.size < 2) null else VelaActionPage("Go to channel", listOf(channels.map { c ->
                VelaAction(c.name, supporting = c.subscribersText, avatar = com.greenaltambe.vela.ui.designsystem.VelaAvatar(c.avatarUrl), tag = "video.menu.channel.${c.id}") { openChannel(c.id, c.name) }
            })),
        ) { openChannel(video.channelId, uploader) } else null,
        if (noted) VelaAction("Mark as watched", AppIcons.check, tag = "video.menu.markWatched") { markAsWatched(services, video, toasts, onChanged = onMarkedWatched) } else null,
        if (noted && incognito != null) VelaAction(incognito.openLabel, AppIcons.incognito, tag = "video.menu.incognito") { incognito.openInIncognito(video) } else null,
    )
    val block = if (video.channelId.isBlank()) null else VelaAction(
        "Block channel", AppIcons.shield, "Left out of lists and search too", destructive = true, tag = "video.menu.block",
    ) { if (services.blocklist.blockChannel(video.channelId, uploader)) toasts.show("${uploader.ifBlank { "Channel" }} is blocked") { services.blocklist.unblockChannel(video.channelId) } }
    val less = listOfNotNull(
        onRemoveFromQueue?.let { VelaAction("Remove from queue", AppIcons.close, tag = "queue.remove", onClick = it) },
        onRemoveFromContinue?.let { VelaAction("Remove from Continue watching", AppIcons.close, tag = "video.menu.removeContinue", onClick = it) },
        onRemoveFromHistory?.let { VelaAction("Remove from watch history", AppIcons.delete, tag = "video.menu.removeHistory", onClick = it) },
        if (noted) onNotInterested?.let { VelaAction("Not interested", AppIcons.close, tag = "video.menu.notInterested", onClick = it) } else null,
        // Hiding and blocking are easy to mix up, so together they stand behind one row and say what they do.
        if (noted && onHideChannel != null && block != null) VelaAction("Hide or block channel", AppIcons.shield, tag = "video.menu.less", page = VelaActionPage(channel, listOf(listOf(
            VelaAction("Hide from Home", AppIcons.home, "Still in search and Subscriptions", tag = "video.menu.hideChannel", onClick = onHideChannel), block,
        )))) else block,
    )
    if (page != null) {
        val inView = setOf("video.menu.save", "video.menu.share", "video.menu.channel")
        VelaItemMenu(onDismiss, emptyList(), listOf(page, before, keep.filter { it.tag !in inView }, less + last).filter { it.isNotEmpty() }, Modifier.testTag("video.menu.sheet"), anchor, "Options for ${video.title}") { VelaVideoSubject(video) }
    } else VelaItemMenu(onDismiss, quick, listOf(before, keep, less + last), Modifier.testTag("video.menu.sheet"), anchor, "Options for ${video.title}") { VelaVideoSubject(video) }
}

/** The channels [video] is by, the uploader first. A list that does not say (history, downloads, a channel's page) has them looked up, without the account, when its menu opens. */
@Composable
private fun rememberChannels(services: AppServices, video: VideoSummary): List<com.greenaltambe.vela.extractor.VideoChannel> {
    var channels by remember(video.id) { mutableStateOf(video.channels) }
    LaunchedEffect(video.id) {
        if ((channels.isEmpty() || (channels.none { it.avatarUrl != null } && video.channelAvatarUrl == null)) && !video.isShort) (services.extractor.videoChannels(video.id) as? com.greenaltambe.vela.extractor.ExtractorResult.Success)?.let { channels = it.value }
    }
    return channels
}

/** Runs the YouTube part of [markAsWatched] and its like: it must outlive the menu, which closes as soon as the item is chosen. */
private val markWatchedScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

/** The Undo toast stays this long ([com.greenaltambe.vela.ui.look.UndoHost], 5 s) and a little more: YouTube is told only after it. */
const val MARK_WATCHED_UNDO_MS = 6_000L

/**
 * "Mark as watched": a watch played to the end goes into this device's history at once (Undo takes it out). Signed in, the account is told too, but only
 * once the Undo has had its time, because a YouTube history entry cannot be taken back from here. A failure there is shown; the local mark stays.
 */
internal fun markAsWatched(services: AppServices, video: VideoSummary, toasts: com.greenaltambe.vela.ui.look.UndoToasts, undoWindowMs: Long = MARK_WATCHED_UNDO_MS, onChanged: (() -> Unit)? = null) {
    val undoLocal = services.history.markWatched(video.id, video.channelId, video.title, (video.durationSeconds ?: 0L) * 1000, services.clock.now(), video.isShort)
    val actions = services.actions?.takeIf { services.accounts.active.value.isSignedIn }
    val undone = kotlinx.coroutines.flow.MutableStateFlow(false)
    onChanged?.invoke()
    toasts.show(if (actions != null) "Marked as watched, also on YouTube" else "Marked as watched") { undone.value = true; undoLocal(); onChanged?.invoke() }
    if (actions == null) return
    markWatchedScope.launch {
        kotlinx.coroutines.delay(undoWindowMs)
        if (undone.value) return@launch
        val r = actions.markWatched(video.id, (video.durationSeconds ?: 0L) * 1000)
        if (r is com.greenaltambe.vela.auth.ActionResult.Failed) toasts.show("Not marked on YouTube: ${r.message}")
    }
}

/** The word a toast adds when a removal from the history reaches YouTube too. */
internal fun historyRemovedText(services: AppServices, count: Int): String =
    (if (count == 1) "Removed from history" else "Removed $count from history") + if (services.accountHistory.removesOnYouTube()) ", also on YouTube" else ""

/** The YouTube part of removing [videoIds] from the history, after the Undo has had its time: YouTube has none. A failure there is shown. */
internal fun removeFromYouTubeHistory(services: AppServices, videoIds: List<String>, toasts: com.greenaltambe.vela.ui.look.UndoToasts, undone: () -> Boolean = { false }, undoWindowMs: Long = 0L) {
    val account = services.activeId
    val history = services.accountHistory
    if (!history.removesOnYouTube()) { history.forgetRemovals(videoIds, account); return }
    markWatchedScope.launch {
        kotlinx.coroutines.delay(undoWindowMs)
        // Another account by now: the note stays, and the removal is carried out when this one is used again.
        if (services.activeId != account) return@launch
        if (undone()) { history.forgetRemovals(videoIds, account); return@launch }
        val problem = history.remove(videoIds)
        history.forgetRemovals(videoIds, account)
        if (problem != null) toasts.show("Not removed on YouTube: $problem")
    }
}

/** "Remove from watch history" on a card of a shelf: every watch of the video goes at once, and Undo brings them back. [onChanged] runs after each change here. */
internal fun removeFromHistory(services: AppServices, videoId: String, toasts: com.greenaltambe.vela.ui.look.UndoToasts, onChanged: () -> Unit) {
    val undo = services.history.removeVideo(videoId)
    onChanged()
    val undone = kotlinx.coroutines.flow.MutableStateFlow(false)
    services.accountHistory.noteRemovals(listOf(videoId))
    toasts.show(historyRemovedText(services, 1)) { undone.value = true; services.accountHistory.forgetRemovals(listOf(videoId)); undo(); onChanged() }
    removeFromYouTubeHistory(services, listOf(videoId), toasts, { undone.value }, MARK_WATCHED_UNDO_MS)
}

/**
 * "Not interested" on Home: hidden here at once (Undo brings it back). When YouTube suggested it to the signed-in account, YouTube is told as well,
 * once the Undo has had its time. [onChanged] runs after each change here.
 */
internal fun sendAway(services: AppServices, video: VideoSummary, toasts: com.greenaltambe.vela.ui.look.UndoToasts, undoWindowMs: Long = MARK_WATCHED_UNDO_MS, onChanged: () -> Unit) {
    services.homePrefs.dismissVideo(video.id); onChanged()
    val account = services.activeId
    val token = video.notInterestedToken
    val actions = services.actions?.takeIf { token != null && services.accounts.active.value.isSignedIn }
    val undone = kotlinx.coroutines.flow.MutableStateFlow(false)
    toasts.show(if (actions != null) "Not interested. YouTube will suggest less like it." else "Not interested. Hidden from Home.") { undone.value = true; services.homePrefs.restoreVideo(video.id); onChanged() }
    if (actions == null || token == null) return
    markWatchedScope.launch {
        kotlinx.coroutines.delay(undoWindowMs)
        if (undone.value || services.activeId != account) return@launch
        val r = actions.notInterested(video.id, token)
        if (r is com.greenaltambe.vela.auth.ActionResult.Failed) toasts.show("YouTube was not told: ${r.message}")
    }
}

/** The standard feed pipeline (Shorts, watched, length, keywords) and then DeArrow for [surface], applied to a list. */
fun AppServices.filterFeed(videos: List<VideoSummary>, surface: DeArrowSurface = DeArrowSurface.FEED): List<VideoSummary> =
    standardFeedPipeline(watchedLookup(), blocklist.rules())
        .with(DeArrowStep(modules.dearrow, surface))
        .run(videos, FeedContext(settings))

/** The same pipeline without asking the database which videos were watched: cheap enough for the first frame. */
fun AppServices.filterFeedQuick(videos: List<VideoSummary>, surface: DeArrowSurface = DeArrowSurface.FEED): List<VideoSummary> =
    standardFeedPipeline(WatchedLookup.None, blocklist.rules()).with(DeArrowStep(modules.dearrow, surface)).run(videos, FeedContext(settings))

/**
 * Shows [first] at once and replaces it with [compute] (run on [Dispatchers.Default], never on the main thread) when it is ready.
 * With [keepWhileLoading] a change of [keys] keeps showing the previous result until the new one arrives (stale-while-revalidate:
 * a refreshed feed does not blink back to a skeleton); without it a change of [keys] starts again from [first].
 */
@Composable
fun <T> rememberAsync(vararg keys: Any?, keepWhileLoading: Boolean = false, first: () -> T, compute: () -> T): T {
    var value by (if (keepWhileLoading) remember { mutableStateOf(first()) } else remember(*keys) { mutableStateOf(first()) })
    LaunchedEffect(*keys) { value = withContext(Dispatchers.Default) { compute() } }
    return value
}

/**
 * [videos] through the feed pipeline for [surface]. Lists show at once with what is known; DeArrow (and, if enabled,
 * Return YouTube Dislike) are fetched afterwards for the ids on screen and the list recomputes when they arrive.
 * The watched-history lookup and the full pass run off the main thread; the first frame uses [filterFeedQuick].
 */
@Composable
fun rememberFiltered(services: AppServices, videos: List<VideoSummary>, surface: DeArrowSurface): List<VideoSummary> {
    val branding by services.modules.dearrow.revision.collectAsState()
    val blocked by services.blocklist.revision.collectAsState()
    val watched = rememberWatchedRule(services)
    val ids = remember(videos) { videos.take(PREFETCH_LIMIT).map { it.id } }
    LaunchedEffect(ids) {
        launch { services.modules.dearrow.prefetch(ids) }
        if (services.settings.resolve(Settings.rydInFeed)) launch { services.modules.ryd.prefetch(ids) }
    }
    return rememberAsync(videos, branding, blocked, watched, keepWhileLoading = true, first = { services.filterFeedQuick(videos, surface) }, compute = { services.filterFeed(videos, surface) })
}

/** Only the ids this many deep are prefetched (DeArrow, RYD): the rest are fetched when the list is scrolled that far. */
const val PREFETCH_LIMIT = 60

fun <T> ExtractorResult<T>.errorText(): String? =
    (this as? ExtractorResult.Failure)?.error?.let { "${it.reason}: ${it.message}" }
