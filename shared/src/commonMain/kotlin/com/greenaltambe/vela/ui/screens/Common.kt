package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.ZeroCornerSize
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedContext
import com.greenaltambe.vela.feed.WatchedLookup
import com.greenaltambe.vela.feed.standardFeedPipeline
import com.greenaltambe.vela.modules.dearrow.DeArrowStep
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.modules.ryd.summary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The "⋮" on a video row: Watch later and the user's playlists in a bottom sheet. */
@Composable
fun VideoMenu(services: AppServices, video: VideoSummary, modifier: Modifier = Modifier, onNotInterested: (() -> Unit)? = null, onHideChannel: (() -> Unit)? = null, onRemoveFromContinue: (() -> Unit)? = null, onRemoveFromHistory: (() -> Unit)? = null, /** On the shared cards, which have no channel picture: the dots keep to the card's edge, and the menu has "Go to channel". */ sharedCard: Boolean = false, onMarkedWatched: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf(false) }
    if (download) DownloadDialog(services, listOf(video), onDismiss = { download = false })
    Box(modifier) {
        if (sharedCard) VelaMoreButton("More options for ${video.title}", { open = true }, Modifier.testTag("video.menu"))
        else IconButton(onClick = { open = true }, modifier = Modifier.testTag("video.menu")) {
            // Three horizontal dots, drawn a little smaller and in the quieter text colour so they read thin beside the title.
            Icon(AppIcons.more, "More options for ${video.title}", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            VideoMenuSheet(
                services = services,
                video = video,
                onDismiss = { open = false },
                onDownload = { download = true },
                onNotInterested = onNotInterested,
                onHideChannel = onHideChannel,
                onRemoveFromContinue = onRemoveFromContinue,
                onRemoveFromHistory = onRemoveFromHistory,
                onMarkedWatched = onMarkedWatched,
                showChannel = sharedCard,
            )
        }
    }
}

/** Bottom sheet with video actions: preview header, download, share/copy link, and playlists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoMenuSheet(
    services: AppServices,
    video: VideoSummary,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    /** Home only: send this video, or its whole channel, away from Home (with an Undo there). */
    onNotInterested: (() -> Unit)? = null,
    onHideChannel: (() -> Unit)? = null,
    /** Continue watching only: take this video off the shelf (it returns when watched again). */
    onRemoveFromContinue: (() -> Unit)? = null,
    /** Continue watching only: delete every watch of this video from this device's history. */
    onRemoveFromHistory: (() -> Unit)? = null,
    /** Called after "Mark as watched" and after its Undo, for a list that shows what the history holds (Continue watching). */
    onMarkedWatched: (() -> Unit)? = null,
    /** Offers "Go to channel": for cards whose channel cannot be pressed itself. */
    showChannel: Boolean = false,
) {
    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var revision by remember { mutableStateOf(0) }
    val isDownloaded = remember(video.id, revision) { services.downloads?.isDownloaded(video.id) == true }
    val serviceRevision = playlistRevision(services)
    val lists = remember(revision, serviceRevision) { services.playlists.all().filter { !it.isReadOnly } }
    val menuScope = androidx.compose.runtime.rememberCoroutineScope()
    val navigator = com.greenaltambe.vela.ui.nav.LocalNavigator.current
    val toasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current

    com.greenaltambe.vela.ui.components.VelaSheet(onDismiss, Modifier.testTag("video.menu.sheet")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = Spacing.sm)
        ) {
            // Header: the picture with room around it, the whole title beside it and the channel under that.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                val thumbUrl = video.thumbnailUrl ?: "https://i.ytimg.com/vi/${video.id}/mqdefault.jpg"
                coil3.compose.AsyncImage(
                    model = thumbUrl, contentDescription = null,
                    modifier = Modifier.width(120.dp).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    // The whole title: this is where a long one is read in full.
                    Text(video.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    if (video.channelName.isNotBlank()) Text(video.channelName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(Spacing.sm))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // The four everyday actions as one row of tiles (one tap each, ~72 dp in all); the rest follow as compact rows.
                Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // Queue: play it right after this one, or at the end. With nothing playing, either starts it.
                    if (navigator != null) {
                        MenuTile(AppIcons.skipNext, "Play next", Modifier.weight(1f).testTag("video.menu.playNext")) {
                            onDismiss()
                            val before = navigator.queue
                            when (navigator.playNextUp(video)) {
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.QUEUED -> toasts.show("Plays next") { navigator.restoreQueue(before) }
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.ALREADY_PLAYING -> toasts.show("Already playing")
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.STARTED -> {}
                            }
                        }
                        MenuTile(AppIcons.playlist, "Queue", Modifier.weight(1f).testTag("video.menu.addToQueue")) {
                            onDismiss()
                            val before = navigator.queue
                            when (navigator.addToQueue(video)) {
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.QUEUED -> toasts.show("Added to queue") { navigator.restoreQueue(before) }
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.ALREADY_PLAYING -> toasts.show("Already playing")
                                com.greenaltambe.vela.ui.nav.Navigator.QueueResult.STARTED -> {}
                            }
                        }
                    }
                    if (services.downloads != null) MenuTile(if (isDownloaded) AppIcons.downloaded else AppIcons.download, if (isDownloaded) "Downloaded" else "Download", Modifier.weight(1f).testTag("video.menu.download")) { onDismiss(); onDownload() }
                    MenuTile(AppIcons.share, if (share != null) "Share" else "Copy link", Modifier.weight(1f).testTag("video.menu.share")) {
                        onDismiss()
                        val link = "https://youtu.be/${video.id}"
                        if (share != null) share(video.title, link)
                        else clipboard.setText(androidx.compose.ui.text.AnnotatedString(link))
                    }
                }
                if (showChannel && (video.channelId.isNotBlank() || video.id.isNotBlank())) VideoMenuSheetItem(
                    icon = AppIcons.account, title = "Go to channel", modifier = Modifier.testTag("video.menu.channel"),
                    onClick = { onDismiss(); navigator?.push(com.greenaltambe.vela.ui.nav.Route.Channel(video.channelId, video.channelName, if (video.channelId.isBlank()) video.id else "")) },
                )
                if (onRemoveFromContinue != null) VideoMenuSheetItem(
                    icon = AppIcons.close, title = "Remove from Continue watching", onClick = { onDismiss(); onRemoveFromContinue() }, modifier = Modifier.testTag("video.menu.removeContinue"),
                )
                if (onRemoveFromHistory != null) VideoMenuSheetItem(
                    icon = AppIcons.delete, title = "Remove from watch history", onClick = { onDismiss(); onRemoveFromHistory() }, modifier = Modifier.testTag("video.menu.removeHistory"),
                )
                // A lasting note in the history (and maybe the account): never taken while incognito.
                if (!services.isPrivate) VideoMenuSheetItem(
                    icon = AppIcons.check, title = "Mark as watched", onClick = { onDismiss(); markAsWatched(services, video, toasts, onChanged = onMarkedWatched) }, modifier = Modifier.testTag("video.menu.markWatched"),
                )
                val incognito = com.greenaltambe.vela.ui.LocalIncognitoActions.current
                if (incognito != null && !services.isPrivate) VideoMenuSheetItem(
                    icon = AppIcons.incognito, title = incognito.openLabel, onClick = { onDismiss(); incognito.openInIncognito(video) }, modifier = Modifier.testTag("video.menu.incognito"),
                )
                // What Home should show less of is a lasting note about the viewer: not taken while incognito.
                if (onNotInterested != null && !services.isPrivate) VideoMenuSheetItem(
                    icon = AppIcons.close, title = "Not interested", onClick = { onDismiss(); onNotInterested() }, modifier = Modifier.testTag("video.menu.notInterested"),
                )
                if (onHideChannel != null && !services.isPrivate && video.channelId.isNotBlank()) VideoMenuSheetItem(
                    icon = AppIcons.close, title = "Hide ${video.channelName.ifBlank { "this channel" }} from Home", onClick = { onDismiss(); onHideChannel() }, modifier = Modifier.testTag("video.menu.hideChannel"),
                )
                if (video.channelId.isNotBlank()) VideoMenuSheetItem(
                    icon = AppIcons.close, title = "Block ${video.channelName.ifBlank { "this channel" }}", modifier = Modifier.testTag("video.menu.block"),
                    onClick = {
                        onDismiss()
                        if (services.blocklist.blockChannel(video.channelId, video.channelName)) toasts.show("${video.channelName.ifBlank { "Channel" }} is blocked") { services.blocklist.unblockChannel(video.channelId) }
                    },
                )
                lists.forEach { list ->
                    val has = remember(revision, list.id) { services.playlists.contains(list.id, video.id) }
                    VideoMenuSheetItem(
                        icon = if (list.isWatchLater) AppIcons.watchLater else AppIcons.playlist,
                        title = if (list.isWatchLater && !has) "Save to Watch later" else list.name,
                        trailingIcon = if (has) AppIcons.check else null,
                        trailingContentDescription = if (has) "In this playlist" else null,
                        highlightTrailing = true,
                        onClick = {
                            toggleInPlaylist(menuScope, services, toasts, list, video, has) { revision++ }
                            onDismiss()
                        },
                        modifier = Modifier.testTag("video.menu.playlist.${list.id}")
                    )
                }
            }
        }
    }
}

/** One everyday action of the video menu: Material's expressive tonal button (its shape morphs while pressed), the icon over its word. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MenuTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    androidx.compose.material3.FilledTonalButton(
        onClick = onClick, shapes = androidx.compose.material3.ButtonDefaults.shapes(), modifier = modifier.heightIn(min = 84.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.xs, vertical = Spacing.sm),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically)) {
            Icon(icon, null, Modifier.size(26.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VideoMenuSheetItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingContentDescription: String? = null,
    highlightTrailing: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = trailingContentDescription,
                tint = if (highlightTrailing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** A menu entry that opens the share sheet where the platform has one; on desktop (none) it copies the video's link instead. */
@Composable
fun ShareMenuItem(video: VideoSummary, onDone: () -> Unit) {
    val share = com.greenaltambe.vela.ui.platform.LocalShare.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    DropdownMenuItem(
        text = { Text(if (share != null) "Share" else "Copy link") },
        leadingIcon = { androidx.compose.material3.Icon(AppIcons.share, null) },
        onClick = {
            onDone()
            val link = "https://youtu.be/${video.id}"
            if (share != null) share(video.title, link) else clipboard.setText(androidx.compose.ui.text.AnnotatedString(link))
        },
        modifier = Modifier.testTag("video.menu.share"),
    )
}

/** Runs the YouTube part of [markAsWatched]: it must outlive the menu, which closes as soon as the item is chosen. */
private val markWatchedScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

/** The Undo toast stays this long ([com.greenaltambe.vela.ui.look.UndoHost], 5 s) and a little more: YouTube is told only after it. */
const val MARK_WATCHED_UNDO_MS = 6_000L

/**
 * "Mark as watched": a watch played to the end goes into this device's history at once (Undo takes it out). Signed in, the account is told too, but only
 * once the Undo has had its time, because a YouTube history entry cannot be taken back from here. A failure there is shown; the local mark stays.
 */
internal fun markAsWatched(services: AppServices, video: VideoSummary, toasts: com.greenaltambe.vela.ui.look.UndoToasts, undoWindowMs: Long = MARK_WATCHED_UNDO_MS, onChanged: (() -> Unit)? = null) {
    val undoLocal = services.history.markWatched(video.id, video.channelId, video.title, (video.durationSeconds ?: 0L) * 1000, services.clock.now())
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
    val ids = remember(videos) { videos.take(PREFETCH_LIMIT).map { it.id } }
    LaunchedEffect(ids) {
        launch { services.modules.dearrow.prefetch(ids) }
        if (services.settings.resolve(Settings.rydInFeed)) launch { services.modules.ryd.prefetch(ids) }
    }
    return rememberAsync(videos, branding, blocked, keepWhileLoading = true, first = { services.filterFeedQuick(videos, surface) }, compute = { services.filterFeed(videos, surface) })
}

/** Only the ids this many deep are prefetched (DeArrow, RYD): the rest are fetched when the list is scrolled that far. */
const val PREFETCH_LIMIT = 60

/** "👍 1.2K  👎 12" for a card when the setting is on and the numbers are known; null otherwise. */
@Composable
fun rydBadge(services: AppServices, videoId: String): String? {
    val revision by services.modules.ryd.revision.collectAsState()
    if (!services.settings.resolve(Settings.rydInFeed) || !services.modules.ryd.isEnabled(services.settings)) return null
    return remember(revision, videoId) { services.modules.ryd.cached(videoId)?.summary() }
}

fun <T> ExtractorResult<T>.errorText(): String? =
    (this as? ExtractorResult.Failure)?.error?.let { "${it.reason}: ${it.message}" }
