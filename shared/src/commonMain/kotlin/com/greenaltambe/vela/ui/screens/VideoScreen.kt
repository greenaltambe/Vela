package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.ErrorRow
import com.greenaltambe.vela.extractor.VideoChannel
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.IntRect
import com.greenaltambe.vela.ui.designsystem.ActionPill
import com.greenaltambe.vela.ui.designsystem.PanelForm
import com.greenaltambe.vela.ui.designsystem.PanelPage
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaLink
import com.greenaltambe.vela.ui.designsystem.VelaLinkCard
import com.greenaltambe.vela.ui.designsystem.VelaMoreButton
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.designsystem.VelaSectionHeader
import com.greenaltambe.vela.ui.designsystem.VelaTooltip
import com.greenaltambe.vela.ui.designsystem.VelaVideoListItem
import com.greenaltambe.vela.ui.designsystem.VelaVideoSkeleton
import com.greenaltambe.vela.ui.layout.LocalPhoneSideways
import com.greenaltambe.vela.ui.layout.TWO_COLUMNS_DP
import com.greenaltambe.vela.ui.layout.VideoPageLayout
import com.greenaltambe.vela.ui.layout.videoPageLayoutFor
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.player.ChaptersPart
import com.greenaltambe.vela.ui.theme.DarkTheme
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.IconSlot
import androidx.compose.ui.input.pointer.pointerInput
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.auth.VideoRating
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.downloads.OfflineVideo
import com.greenaltambe.vela.extractor.Chapter
import com.greenaltambe.vela.extractor.Comment
import com.greenaltambe.vela.extractor.CommentSort
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoInfo
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.library.currentChapter
import com.greenaltambe.vela.library.effectiveChapters
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.modules.ryd.compact
import com.greenaltambe.vela.modules.sponsorblock.SkipNotice
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.player.videoIdOrNull
import com.greenaltambe.vela.ui.components.formatViews
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.LocalWindowWidthDp
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.components.formatCount
import com.greenaltambe.vela.ui.nav.startVideo
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalInPictureInPicture
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.ui.player.PlayerView
import com.greenaltambe.vela.ui.player.playerVerticalSwipe
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import com.greenaltambe.vela.ui.player.SeekMarker
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** A part of the page that opens in its one panel. */
internal enum class VideoPart(val id: String, val label: String) { ABOUT("about", "About"), COMMENTS("comments", "Comments"), CHAT("chat", "Chat"), CHAPTERS("chapters", "Chapters"), NEXT("next", "Up next") }

/**
 * The video page. The picture keeps its place and never scrolls away. On a phone the title, the channel, the actions and a card lie under it, then the queue and what
 * comes next; the description, the comments, the chapters and the chat open in one panel that fills the room under the picture. A phone held sideways has the page
 * beside the picture. From [com.greenaltambe.vela.ui.layout.TWO_COLUMNS_DP] wide the panel is a column of the page that is always there, with the next videos first.
 * In full screen the panel is a dark card beside the picture. See [VideoPageLayout]; the pieces are in VideoPageParts.kt.
 */
@Composable
fun VideoScreen(
    services: AppServices,
    navigator: Navigator,
    video: VideoSummary,
    startSeconds: Long?,
    /** Where the page is between mini player (0) and full (1). A provider, so each animation frame is read in layout/draw only and never recomposes this page. */
    sheetProgress: () -> Float = { 1f },
    onBack: (() -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** The width the open page has, in pixels, when it is not the whole window (beside the desktop rail). Null: the window's width. */
    pageWidthPx: Float? = null,
    /** The height the page has (the sheet's), when that is less than the window's. */
    pageHeightPx: Float? = null,
    /** Where the picture sits while minimised, in the sheet's pixels (read at layout time), and its corners there. Null: the page is never minimised. */
    miniPicture: (() -> androidx.compose.ui.geometry.Rect)? = null,
    miniCorner: androidx.compose.ui.unit.Dp = 0.dp,
    /** Told what the page's previous and next are, for the buttons of the minimised player. */
    skips: com.greenaltambe.vela.ui.player.PlayerSkips? = null,
) {
    val scope = rememberCoroutineScope()
    val tabPlayer = com.greenaltambe.vela.ui.nav.LocalTabPlayer.current
    val host = tabPlayer?.host ?: services.player
    // On desktop each tab has its own SponsorBlock addon (it follows one session); elsewhere the app's one.
    val sponsorBlock = tabPlayer?.sponsorBlock ?: services.modules.sponsorBlock
    val window = LocalWindowControls.current
    val inPip = LocalInPictureInPicture.current
    val size = LocalWindowSize.current
    val progressNow = { sheetProgress().coerceIn(0f, 1f) }
    // Coarse flags for composition: they flip at a threshold, so the page recomposes then and not on every frame in between.
    val fullyExpanded by remember { derivedStateOf { progressNow() > 0.85f } }
    val notFullyOpen by remember { derivedStateOf { progressNow() < 0.99f } }
    val showDetailsPane by remember { derivedStateOf { progressNow() > 0.15f } }
    val detailsScrollable by remember { derivedStateOf { progressNow() > 0.95f } }
    val detailsKept = remember { mutableStateOf(false) }
    val tapToExpand by remember { derivedStateOf { progressNow() < 0.5f } }

    // A finished download plays from its file and shows its stored page: no stream, info, comment or related request is made.
    val offline = remember(video.id) { services.downloads?.offline(video.id) }
    val pageCache = com.greenaltambe.vela.ui.screens.LocalVideoPageCache.current
    val cached = remember(video.id) { if (offline == null) pageCache?.get(video.id, services.clock.now()) else null }
    var info by remember(video.id) { mutableStateOf<VideoInfo?>(offline?.let(::storedVideoInfo) ?: cached?.info) }
    var infoError by remember(video.id) { mutableStateOf<String?>(null) }
    var related by remember(video.id) { mutableStateOf<List<VideoSummary>>(cached?.related.orEmpty()) }
    // Digital wellbeing: with these on, related videos and comments are neither shown nor fetched.
    // Focus mode (switched on, on its schedule, or at bedtime) can hide them too.
    val wellbeingRevision by services.settings.revision.collectAsState()
    val wellbeingNow by services.wellbeing.now.collectAsState()
    val hideRelated = remember(wellbeingRevision, wellbeingNow) { services.wellbeing.hideRelated() }
    val hideComments = remember(wellbeingRevision, wellbeingNow) { services.wellbeing.hideComments() }
    var comments by remember(video.id) { mutableStateOf<List<Comment>>(offline?.comments ?: cached?.comments.orEmpty()) }
    var commentsNext by remember(video.id) { mutableStateOf<String?>(cached?.commentsNext) }
    var commentTotal by remember(video.id) { mutableStateOf<Long?>(cached?.commentTotal) }
    // What the panel shows: [part] where it opens and closes, [sidePart] in the column that is always there. The transcript opens inside either.
    var part by remember(video.id) { mutableStateOf<VideoPart?>(null) }
    var sidePart by remember(video.id) { mutableStateOf(VideoPart.NEXT) }
    var transcript by remember(video.id) { mutableStateOf(false) }
    var contributing by remember(video.id) { mutableStateOf(false) }
    var relatedState by remember(video.id) { mutableStateOf<ListState>(if (offline != null || cached?.related?.isNotEmpty() == true) ListState.Ready else ListState.Loading) }
    var relatedTry by remember(video.id) { mutableStateOf(0) }
    var commentsState by remember(video.id) { mutableStateOf<ListState>(if (offline != null) (if (offline.comments.isEmpty()) ListState.Empty("No saved comments.") else ListState.Ready) else if (cached?.comments?.isNotEmpty() == true) ListState.Ready else ListState.Loading) }
    var commentsLoading by remember(video.id) { mutableStateOf(false) }
    var sort by remember(video.id) { mutableStateOf(cached?.commentSort ?: CommentSort.TOP) }
    // The order the shown list really has (a tier can fall back to Top), and what to tell the viewer when it differs from what they asked for.
    var appliedSort by remember(video.id) { mutableStateOf(cached?.commentSort ?: CommentSort.TOP) }
    var sortNote by remember(video.id) { mutableStateOf<String?>(null) }
    var moreCommentsFailed by remember(video.id) { mutableStateOf(false) }
    var skipFirstComments by remember(video.id) { mutableStateOf(cached?.comments?.isNotEmpty() == true) }
    val replies = remember(video.id) { RepliesModel(services, scope, video.id) }
    var downloadDialog by remember(video.id) { mutableStateOf(false) }
    var shareOpen by remember(video.id) { mutableStateOf(false) }
    var saveMenu by remember(video.id) { mutableStateOf(false) }
    var saveRevision by remember(video.id) { mutableStateOf(0) }
    var subscribed by remember(video.id, video.channelId) { mutableStateOf(services.subscriptions.isSubscribed(video.channelId)) }
    LaunchedEffect(info?.channelId) { info?.channelId?.takeIf { it.startsWith("UC") }?.let { subscribed = services.subscriptions.isSubscribed(it) } }
    var liked by remember(video.id) { mutableStateOf(false) }
    var disliked by remember(video.id) { mutableStateOf(false) }
    var actionError by remember(video.id) { mutableStateOf<String?>(null) }
    var actionNote by remember(video.id) { mutableStateOf<String?>(null) }
    val changeSubscription = rememberSubscriptionChange(services)
    // Messages about what you did (queued, saved to the account, could not rate...) come as a toast over the page, not as a line that pushes the buttons down.
    val actionToasts = com.greenaltambe.vela.ui.look.LocalUndoToasts.current
    LaunchedEffect(actionError) { actionError?.let { actionToasts.show(it) } }
    LaunchedEffect(actionNote) { actionNote?.let { actionToasts.show(it) } }
    LaunchedEffect(actionNote) {
        if (actionNote != null) {
            delay(4_000)
            actionNote = null
        }
    }
    LaunchedEffect(actionError) {
        if (actionError != null) {
            delay(5_000)
            actionError = null
        }
    }
    // Created before any early return so the scroll positions survive fullscreen and Picture-in-Picture.
    // One for each arrangement: they begin with different blocks, and a list keeps its place by the block on top. Turning the phone for full screen and back would
    // otherwise come back with the title scrolled away.
    val detailsStates = VideoPageLayout.entries.associateWith { rememberLazyListState() }
    val sideState = rememberLazyListState()
    val containerSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val density = androidx.compose.ui.platform.LocalDensity.current

    val seekStep = services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.seekStepSeconds).toInt()
    // Read again when a setting changes: in Settings, in another tab, or by sync.
    val captionStyle = remember(wellbeingRevision) { com.greenaltambe.vela.core.settings.CaptionStyle.read(services.settings) }
    val holdSpeedSetting = services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.holdSpeed)
    val swipeBrightness = services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.swipeBrightness)
    val swipeVolume = services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.swipeVolume)

    fun loadComments(more: Boolean) {
        if (commentsLoading) return
        commentsLoading = true
        if (!more) commentsState = ListState.Loading
        scope.launch {
            when (val r = services.extractor.comments(video.id, sort, commentsNext.takeIf { more })) {
                is ExtractorResult.Success -> {
                    comments = if (more) (comments + r.value.comments).distinctBy { it.id } else r.value.comments
                    commentsNext = r.value.continuation
                    if (!more) r.value.totalCount?.let { commentTotal = it }
                    if (!more) {
                        appliedSort = r.value.appliedSort ?: sort
                        sortNote = if (appliedSort != sort) "Newest first is not available right now. Showing top comments." else null
                    }
                    moreCommentsFailed = false
                    commentsState = if (comments.isEmpty()) ListState.Empty("No comments yet.") else ListState.Ready
                }
                is ExtractorResult.Failure -> when {
                    more -> moreCommentsFailed = true
                    comments.isEmpty() -> commentsState = ListState.Error("Comments unavailable: ${r.error.message}") { loadComments(false) }
                    else -> {
                        // The new order could not be loaded: keep the list that is on screen and say so, so the order shown and the chip agree.
                        commentsState = ListState.Ready
                        sortNote = "Could not load that order. Showing ${if (appliedSort == CommentSort.NEWEST) "newest" else "top"} comments."
                        skipFirstComments = true; sort = appliedSort
                    }
                }
            }
            commentsLoading = false
        }
    }

    // Start (or keep) playback. Coming back from the mini player must not restart a video that is already playing. A link with a time to the video
    // already open (in a comment) comes here again and only seeks.
    LaunchedEffect(video.id, startSeconds) {
        host ?: return@LaunchedEffect
        val current = host.session.state.value
        // Already on the right video and, when a download exists, already playing that file rather than a stream of it.
        val rightSource = current.videoIdOrNull() == video.id &&
            (offline == null || (current as? SessionState.Ready)?.client == PlaybackSession.OFFLINE_CLIENT)
        if (!rightSource) host.startVideo(video, offline) { !(navigator.playerSheetState?.takeRestored(video.id) ?: false) }
        if (startSeconds != null) host.session.seekTo(startSeconds * 1000)
    }
    LaunchedEffect(video.id) {
        if (offline != null || cached?.info != null) return@LaunchedEffect
        when (val r = services.extractor.videoInfo(video.id)) {
            is ExtractorResult.Success -> info = r.value
            is ExtractorResult.Failure -> infoError = r.error.message
        }
    }
    LaunchedEffect(video.id, hideRelated, relatedTry) {
        if (offline != null || related.isNotEmpty() || hideRelated) return@LaunchedEffect
        relatedState = ListState.Loading
        relatedState = when (val r = services.related(video.id)) {
            is ExtractorResult.Success -> { related = r.value; ListState.Ready }
            is ExtractorResult.Failure -> ListState.Error("The next videos could not be loaded.") { relatedTry++ }
        }
    }
    LaunchedEffect(video.id, sort, hideComments) {
        if (hideComments) return@LaunchedEffect
        if (offline == null) { if (skipFirstComments) skipFirstComments = false else loadComments(more = false) }
    }
    // What this page loaded is kept for the next time it is opened (see VideoPageCache).
    androidx.compose.runtime.SideEffect {
        if (offline == null && pageCache != null && (info != null || related.isNotEmpty() || comments.isNotEmpty())) pageCache.put(video.id, VideoPageCache.Entry(info, related, comments, commentsNext, services.clock.now(), commentTotal, appliedSort))
    }

    val chapters: List<Chapter> = remember(info) { info?.let { effectiveChapters(it.chapters, com.greenaltambe.vela.extractor.plainDescription(it.description), it.durationSeconds) }.orEmpty() }

    // ---- modules: none of these may delay or break anything above; each fills in when its answer arrives ----
    val modules = services.modules
    val markerColors = com.greenaltambe.vela.ui.theme.ExtraColors.markers
    val markerFallback = com.greenaltambe.vela.ui.theme.ExtraColors.onMedia
    val brandingRevision by modules.dearrow.revision.collectAsState()
    val votesRevision by modules.ryd.revision.collectAsState()
    val segments by sponsorBlock.segments.collectAsState()
    val prompt by sponsorBlock.prompt.collectAsState()
    var notice by remember(video.id) { mutableStateOf<SkipNotice?>(null) }
    var showOriginalTitle by remember(video.id) { mutableStateOf(false) }
    LaunchedEffect(video.id) { if (offline == null) modules.dearrow.prefetch(listOf(video.id)) }
    LaunchedEffect(video.id) { if (offline == null) modules.ryd.votes(video.id) }
    LaunchedEffect(video.id) { sponsorBlock.notices.collectLatest { notice = it; delay(6_000); notice = null } }
    val markers = remember(segments, markerColors) {
        segments.map { s ->
            val color = markerColors[s.category] ?: markerFallback
            SeekMarker(s.startMs, if (s.isPoint) s.startMs + 1_500 else s.endMs, color)
        }
    }
    val originalTitle = info?.title ?: video.title
    // Offline, DeArrow's title is the one saved with the download; online it is looked up (and cached).
    val brandedTitle = if (offline != null) offline.branding?.title ?: originalTitle
    else remember(brandingRevision, originalTitle) { modules.dearrow.title(video.id, originalTitle, DeArrowSurface.VIDEO_PAGE) }
    val shownTitle = if (showOriginalTitle) originalTitle else brandedTitle
    val titleReplaced = brandedTitle != originalTitle
    val votes = remember(votesRevision) { modules.ryd.cached(video.id) }
    val relatedShown = rememberFiltered(services, if (hideRelated) emptyList() else related, DeArrowSurface.VIDEO_PAGE)
    val relatedExtras = rememberCardExtras(services, relatedShown)
    // Previous: the video played before this one (none: starts this one over). Next: the queue's next, else the first related video.
    val nextRelated = relatedShown.firstOrNull { it.id != video.id && !it.isShort }
    val onNextVideo: (() -> Unit)? = if (navigator.queue.isNotEmpty() || nextRelated != null) ({ if (navigator.playNext() == null) nextRelated?.let { navigator.replaceWithVideo(it) } }) else null
    val onPreviousVideo: () -> Unit = { if (navigator.playPrevious() == null) host?.session?.seekTo(0) }
    androidx.compose.runtime.SideEffect { skips?.set(onPreviousVideo, onNextVideo) }
    var submitting by remember(video.id) { mutableStateOf<String?>(null) }

    // Fullscreen belongs to the expanded page. Turning the phone sideways while the video plays in the mini player used to switch the window to
    // fullscreen and draw the fullscreen player into the little card (a stretched poster across the bar): leave fullscreen when the page is not open.
    val fullscreenNow = window?.isFullscreen == true && fullyExpanded
    // Fullscreen is one thing, whichever way it is left (back arrow, exit button, swipe down, the Back key): the window turns upright and you are on the
    // video page. Minimising to the mini player is a separate, portrait-only move (swipe the page down).
    val minimised by remember { derivedStateOf { progressNow() < 0.05f } }
    LaunchedEffect(window?.isFullscreen, minimised) { if (window?.isFullscreen == true && minimised && !inPip) window.toggleFullscreen() }
    val leaveFullscreen: () -> Unit = { window?.toggleFullscreen() }
    // A phone held sideways opens a video straight in fullscreen (turning the phone while one plays already did; opening one while it is sideways did not). It happens
    // once per video and expanding: leaving fullscreen with the close button keeps the phone sideways without bringing it back.
    val phoneSideways = window != null && !com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer && containerSize.width > containerSize.height
    LaunchedEffect(video.id, fullyExpanded, phoneSideways) { if (fullyExpanded && phoneSideways && !inPip && window?.isFullscreen == false) window.toggleFullscreen() }
    // The minimise button: the video goes to the mini player. From fullscreen the screen is not turned (landscape stays landscape, portrait stays portrait).
    val minimiseVideo: () -> Unit = {
        if (window?.isFullscreen == true) window.exitFullscreenKeepOrientation()
        val sheet = navigator.playerSheetState
        if (sheet != null) sheet.collapse() else if (onBack != null) onBack() else navigator.back()
    }
    // The cross beside the back arrow: leave fullscreen if in it, stop the video and close the page, with an Undo (the same as Ctrl+X).
    val closeVideo: () -> Unit = {
        // The screen is not turned: closing from landscape fullscreen stays in landscape.
        if (window?.isFullscreen == true) window.exitFullscreenKeepOrientation()
        navigator.playerSheetState?.dismiss { closed -> actionToasts.show("Player closed") { navigator.playerSheetState?.reopen(closed) } }
    }
    PlatformBackHandler(enabled = fullscreenNow) { leaveFullscreen() }

    // What a video that would not play offers, in the page and in fullscreen alike.
    val openAgeSetting: () -> Unit = {
        if (window?.isFullscreen == true) window.exitFullscreenKeepOrientation()
        val setting = com.greenaltambe.vela.core.settings.Settings.allowAgeRestricted
        navigator.push(com.greenaltambe.vela.ui.nav.Route.SettingsPage(com.greenaltambe.vela.core.settings.SettingsPages.pageOf(setting)?.id ?: "safety", highlight = setting.key))
    }
    val incognitoActions = com.greenaltambe.vela.ui.LocalIncognitoActions.current
    val openNormally: (() -> Unit)? = incognitoActions?.takeIf { services.isPrivate }?.let { a -> { a.openNormally(video) } }
    val tryAccountNow: (() -> Unit)? = services.accounts.active.value.takeIf { it.isSignedIn && !services.isPrivate }?.let { a -> { services.governors.forAccount(a.id).tryNow() } }
    // Back from switching the setting on: the video that was refused for it starts, without a button to find.
    LaunchedEffect(video.id, minimised) {
        val refused = host?.session?.state?.value as? com.greenaltambe.vela.player.SessionState.Failed ?: return@LaunchedEffect
        if (!minimised && refused.videoId == video.id && refused.extractorError is com.greenaltambe.vela.extractor.ExtractorError.AgeRestrictedDisabled &&
            services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.allowAgeRestricted)) host?.session?.start(video.id, video)
    }

    // The page reads the player state rounded to 2 s: the seek bar and the time have their own live reads, and the rest of this big page
    // (lists, cards, panels) is not rebuilt twice a second while a video plays.
    val playerRaw = host?.controllerState?.collectAsState()
    val player by remember(playerRaw) { androidx.compose.runtime.derivedStateOf { playerRaw?.value?.let { it.copy(positionMs = it.positionMs / 2000 * 2000) } } }
    val position = player?.positionMs ?: 0
    // An ended stream is recognised by its chat, not by NewPipe's stream type (measured: a real stream replay came back as a normal video).
    // One anonymous request per long non-live video page; live streams show the panel at once.
    val liveNow = video.isLive || info?.isLive == true
    var replayChat by remember(video.id) { mutableStateOf<com.greenaltambe.vela.extractor.ChatChannel?>(null) }
    LaunchedEffect(video.id, info) {
        val i = info
        if (services.liveChat != null && !liveNow && i != null && (i.wasLive || i.durationSeconds > 900)) replayChat = runCatching { services.liveChat.open(video.id) }.getOrNull()?.takeIf { it.isReplay }
    }
    val fullscreenShown = host != null && (fullscreenNow || inPip)
    val winW = (pageWidthPx ?: containerSize.width.toFloat()).coerceAtLeast(100f)
    val winH = (pageHeightPx ?: containerSize.height.toFloat()).coerceAtLeast(100f)
    val layout = videoPageLayoutFor(LocalWindowWidthDp.current, with(density) { winH.toDp().value }, VelaTheme.spacing)

    // ---- the panel: a part that is hidden, or that this video does not have, is neither in its switch nor on the page's card ----
    val queued = navigator.queue
    // While a video is live its chat comes first; the comments are beside it.
    val talk = listOfNotNull(VideoPart.COMMENTS.takeIf { !hideComments }, VideoPart.CHAT.takeIf { services.liveChat != null && (liveNow || replayChat != null) }).let { if (liveNow) it.reversed() else it }
    val next = VideoPart.NEXT.takeIf { queued.isNotEmpty() || (!hideRelated && (relatedShown.isNotEmpty() || relatedState != ListState.Ready)) }
    val chaptersPart = VideoPart.CHAPTERS.takeIf { chapters.isNotEmpty() }
    val canWiden = layout == VideoPageLayout.WIDE && !fullscreenShown && com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer
    // Without the right column the panel opens beside the picture, as in full screen. The strip under a wide picture is low, so the description opens in the panel too.
    val wide = canWiden && navigator.wideVideo
    val column = layout == VideoPageLayout.WIDE && !fullscreenShown && !wide
    val parts = when {
        column -> (listOf(next, VideoPart.ABOUT) + talk + chaptersPart).filterNotNull()
        wide -> (listOf(VideoPart.ABOUT) + talk + chaptersPart + next).filterNotNull()
        fullscreenShown -> (listOf(VideoPart.ABOUT) + talk + chaptersPart + next).filterNotNull()
        else -> (listOf(VideoPart.ABOUT) + talk + chaptersPart).filterNotNull()
    }
    val shownPart = if (column) sidePart.takeIf { it in parts } ?: parts.firstOrNull { it != VideoPart.ABOUT } ?: VideoPart.ABOUT else part?.takeIf { it in parts }
    val show: (VideoPart) -> Unit = { p ->
        transcript = false
        if (column) sidePart = p else part = p
    }
    val closePanel = { part = null; transcript = false }
    // What the player's own button opens.
    val openFirst = (talk + chaptersPart).filterNotNull().firstOrNull() ?: parts.first()
    val watching = if (liveNow) formatCount(info?.viewCount ?: video.viewCount)?.let { "$it watching" } else null
    // A player button closes the part it opened.
    val toggle: (VideoPart) -> Unit = { p -> if (!column && shownPart == p) closePanel() else show(p) }
    // What was open over the page goes on in the column when the window gets one (leaving full screen, a wider window).
    LaunchedEffect(column) { if (column) { part?.let { sidePart = it }; part = null } }
    PlatformBackHandler(enabled = !column && shownPart != null) { closePanel() }
    PlatformBackHandler(enabled = transcript && shownPart != null) { transcript = false }

    val chat = rememberLiveChat(services.liveChat, video.id, shown = shownPart == VideoPart.CHAT && fullyExpanded, replay = !liveNow, position = position, preopened = replayChat)
    val captionTracks by (host?.session?.captions ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.greenaltambe.vela.extractor.CaptionTrack>()) }).collectAsState()
    val channelName = info?.channelName?.takeIf { it.isNotBlank() } ?: video.channelName
    val subscribers = formatCount(info?.subscriberCount)?.let { "$it subscribers" }
    // The picture: the one the listing carried, else the video's own details, else the channel's picture from your subscriptions (a library or history entry has none).
    val avatarUrl = video.channelAvatarUrl ?: info?.channelAvatarUrl ?: remember(info?.channelId, video.channelId) { services.subscriptions.all().firstOrNull { it.channelId == (info?.channelId?.takeIf { c -> c.isNotBlank() } ?: video.channelId) }?.avatarUrl }
    // Most listings name every channel of a collaboration; where one does not, the watch page is asked, without the account.
    var listed by remember(video.id) { mutableStateOf(video.channels) }
    LaunchedEffect(video.id, info != null) { if (offline == null && info != null && listed.isEmpty() && !video.isShort) (services.extractor.videoChannels(video.id) as? ExtractorResult.Success)?.let { listed = it.value } }
    // The channel id the video's own details give (a real UC… id) beats what a listing carried, which can be empty or a @handle: the account rejects those with HTTP 400.
    val channels = if (listed.size > 1) listed else listOf(VideoChannel(info?.channelId?.takeIf { it.isNotBlank() } ?: video.channelId, channelName, avatarUrl ?: listed.firstOrNull()?.avatarUrl, subscribers))
    var channelsOpen by remember(video.id) { mutableStateOf(false) }
    val openOne: (VideoChannel) -> Unit = { c -> navigator.push(Route.Channel(c.id, c.name, if (c.id.isBlank()) video.id else "")) }
    val openChannel: () -> Unit = { if (channels.size > 1) channelsOpen = true else openOne(channels[0]) }
    val about = VideoAbout(video.id, shownTitle, info?.description.orEmpty(), channels, info?.viewCount ?: video.viewCount, info?.likeCount, info?.uploadDate ?: video.uploadedAt, info?.tags.orEmpty())
    val aboutActions = AboutActions(
        onSeek = { ms -> host?.session?.seekTo(ms) }, onLink = navigator::openYoutubeLink, onChannel = openOne, onTag = { navigator.push(Route.Search(it)) },
        onTranscript = if (captionTracks.isEmpty()) null else ({ transcript = true }),
    )

    val settingsRevision by services.settings.revision.collectAsState()
    val autoplay = remember(settingsRevision) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.autoplayNext) }
    val setAutoplay: (Boolean) -> Unit = { services.settings.set(com.greenaltambe.vela.core.settings.Settings.autoplayNext, it) }
    // What plays after this video: the queue in order, then the videos YouTube suggests. [named] is false where the panel's switch has the name already.
    val upNext: LazyListScope.(Boolean) -> Unit = { named ->
        val suggested = !hideRelated && (relatedShown.isNotEmpty() || relatedState != ListState.Ready)
        if (!named && offline == null) item(key = "autoplay") { UpNextHeader(autoplay, setAutoplay, named = false) }
        if (queued.isNotEmpty()) {
            item(key = "queue-header") {
                QueueHeader(
                    queued.size, onShuffle = { val old = navigator.queue; navigator.shuffleQueue(); actionToasts.show("Queue shuffled") { navigator.restoreQueue(old) } },
                    onClear = { val old = navigator.queue; navigator.clearQueue(); actionToasts.show("Queue cleared") { navigator.restoreQueue(old) } },
                )
            }
            item(key = "queue-list") {
                QueueRows(
                    services, queued, relatedExtras, onPlay = { navigator.playFromQueue(it) }, onMove = { from, to -> navigator.moveInQueue(from, to) },
                    onRemove = { v -> val old = navigator.queue; navigator.removeFromQueue(v.id); actionToasts.show("Removed from queue") { navigator.restoreQueue(old) } },
                )
            }
        }
        if (suggested) {
            if (named) item(key = "next-header") { UpNextHeader(autoplay, setAutoplay) }
            else if (queued.isNotEmpty()) item(key = "next-header") { VelaSectionHeader("Up next") }
            when (val state = relatedState) {
                is ListState.Error -> if (relatedShown.isEmpty()) item(key = "next-error") { ErrorRow(state.message, state.onRetry) }
                ListState.Loading -> if (relatedShown.isEmpty()) items(4, key = { "next-loading-$it" }) { VelaVideoSkeleton(row = true) }
                else -> {}
            }
            items(relatedShown, key = { "rel-${it.id}" }) { v ->
                VelaVideoListItem(v, { navigator.replaceWithVideo(v) }, extras = relatedExtras(v), onChannelClick = { navigator.push(Route.Channel(v.channelId, v.channelName)) }) { VideoMenu(services, v) }
            }
        }
    }
    val skipOverlay: @Composable () -> Unit = { SponsorBlockOverlay(prompt, notice, onAccept = sponsorBlock::acceptPrompt, onUndo = { n -> sponsorBlock.undo(n); notice = null }) }
    val rowGap = Arrangement.spacedBy(VelaTheme.styles.videoPage.gap)
    // The viewer's own like and dislike need the account; the counts are Return YouTube Dislike's. With it off or out of reach the words stand there.
    fun rate(target: VideoRating) {
        val actions = services.actions?.takeIf { services.accounts.active.value.isSignedIn }
        if (actions == null) { actionNote = if (services.isPrivate) "Rating is not available in incognito" else "Sign in to rate videos"; return }
        val before = liked to disliked
        liked = target == VideoRating.LIKE; disliked = target == VideoRating.DISLIKE
        scope.launch {
            when (val done = actions.rate(video.id, target)) {
                is ActionResult.Failed -> { liked = before.first; disliked = before.second; actionError = "Could not rate on the account: ${done.message}" }
                else -> { if (done is ActionResult.Queued) actionNote = done.message; services.playlistService.noteRating(video, target) }
            }
        }
    }
    val isSaved = rememberAsync(video.id, saveRevision, keepWhileLoading = true, first = { false }, compute = { services.playlists.all().any { services.playlists.contains(it.id, video.id) } })
    val pageActions = VideoActions(
        like = VelaAction(votes?.let { "Like, ${compact(it.likes)}" } ?: "Like", AppIcons.of(IconSlot.LIKE, liked), short = votes?.let { compact(it.likes) }, selected = liked, tag = "video.votes") { rate(if (liked) VideoRating.NONE else VideoRating.LIKE) },
        dislike = VelaAction(votes?.let { "Dislike, ${compact(it.dislikes)}" } ?: "Dislike", AppIcons.of(IconSlot.DISLIKE, disliked), short = votes?.let { compact(it.dislikes) }, selected = disliked, tag = "video.dislike") { rate(if (disliked) VideoRating.NONE else VideoRating.DISLIKE) },
        save = VelaAction(if (isSaved) "Saved" else "Save", AppIcons.of(IconSlot.SAVE, isSaved), tag = "video.save") { saveMenu = true },
        share = VelaAction("Share", AppIcons.share, tag = "video.share") { shareOpen = true },
        download = rememberDownloadAction(services, video, dark = fullscreenShown),
    )
    val panel: @Composable (VideoPart, PanelForm, Modifier) -> Unit = { open, form, m ->
        VelaPanel(
            parts.map { PanelPart(it.id, if (it == VideoPart.NEXT && form == PanelForm.CARD) "Next" else it.label) }, open.id, { id -> parts.firstOrNull { it.id == id }?.let(show) }, m.testTag("video.panel"), form,
            onClose = if (column) null else closePanel, tag = "video.panel",
            page = if (transcript) PanelPage(TRANSCRIPT) { transcript = false } else if (open == VideoPart.COMMENTS) repliesPage(replies) else null,
        ) { id, page, padding ->
            when {
                page == TRANSCRIPT -> TranscriptPart(captionTracks, position, aboutActions.onSeek, padding)
                id == VideoPart.ABOUT.id -> AboutPart(about, aboutActions, padding, extra = if (!fullscreenShown) null else ({
                    // The page's own buttons are not on screen beside a full-screen picture.
                    VideoTiles(pageActions)
                }))
                id == VideoPart.COMMENTS.id -> CommentsPart(
                    comments, commentsState, hasMore = commentsNext != null, loadingMore = commentsLoading,
                    canSort = services.extractor.capabilities.supportsCommentSort && offline == null, sort = appliedSort, onSort = { sortNote = null; sort = it }, replies = replies,
                    onLoadMore = { loadComments(more = true) }, padding = padding, inThread = page != null, onSeek = { seconds -> host?.session?.seekTo(seconds * 1000) },
                    creatorName = channelName, creatorAvatarUrl = video.channelAvatarUrl ?: info?.channelAvatarUrl, sortNote = sortNote, loadMoreFailed = moreCommentsFailed,
                )
                id == VideoPart.CHAT.id -> ChatPart(chat, padding)
                id == VideoPart.CHAPTERS.id -> ChaptersPart(chapters, position, aboutActions.onSeek, padding, videoThumbnailUrl = video.thumbnailUrl ?: info?.thumbnailUrl)
                else -> LazyColumn(Modifier.fillMaxSize().testTag("video.side"), state = sideState, contentPadding = padding, verticalArrangement = rowGap) { upNext(false) }
            }
        }
    }
    if (fullscreenShown && host != null) {
        // Swipe down on the picture brings the video back to portrait: it follows the finger, then either leaves or springs back.
        var fsDrag by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        val leaveAt = with(density) { 90.dp.toPx() }
        // The seek bar's gesture lock: a swipe may not start on the bar or within 12 dp of it, nor continue while a finger is on it.
        val gestureLock = com.greenaltambe.vela.ui.components.LocalPlayerGestureLock.current
        var swipeRoot by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        val bandPx = with(density) { com.greenaltambe.vela.ui.components.PlayerGestureLock.BAND_DP.dp.toPx() }
        // The captions are away from the first movement of that swipe until the finger lifts, also when it goes back up: a way to hide them for a moment.
        var fsSwiped by remember { mutableStateOf(false) }
        // The title, the comments or the chapters button opens the panel at the right, and the picture gets smaller beside it and stays whole.
        val sidePanel = shownPart != null
        val panelStyle = VelaTheme.styles.panel
        val windowW = LocalWindowWidthDp.current
        val endInset = with(density) { WindowInsets.safeDrawing.getRight(density, androidx.compose.ui.platform.LocalLayoutDirection.current).toDp() }
        val sideWidth = (if (windowW >= TWO_COLUMNS_DP) panelStyle.wideWidth else panelStyle.width).coerceAtMost((windowW * 0.46f).dp) + panelStyle.margin * 2 + endInset
        androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().background(com.greenaltambe.vela.ui.theme.ExtraColors.mediaBackground)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
        PlayerView(
            host, video, chapters, markers, storyboard = info?.storyboard,
            onTitleClick = if (inPip) null else ({ toggle(VideoPart.ABOUT) }),
            // The panel's own switch leads to the comments while it is open, and a small picture has no room for the button.
            onOpenComments = if (inPip || talk.isEmpty() || sidePanel) null else ({ toggle(talk.first()) }),
            onOpenPanel = if (inPip || sidePanel || !com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) null else ({ show(openFirst) }), beside = sidePanel && !inPip,
            isLive = liveNow, watching = watching, overlay = skipOverlay, overlayShown = prompt != null || notice != null,
            // Chapters open beside the picture, like the description and the comments.
            onOpenChapters = if (inPip || chapters.isEmpty()) null else ({ toggle(VideoPart.CHAPTERS) }),
            autoplay = autoplay, onAutoplayChange = setAutoplay,
            repeat = navigator.repeatOne, onRepeatChange = { navigator.repeatOne = it },
            seekStepSeconds = seekStep, holdSpeed = holdSpeedSetting, swipeBrightness = swipeBrightness, swipeVolume = swipeVolume, onPrevious = onPreviousVideo, onNext = onNextVideo,
            captionStyle = captionStyle, onCaptionStyleChange = { it.write(services.settings) },
            captionsShown = { !fsSwiped && progressNow() > CAPTIONS_FROM },
                boost = host?.takeIf { it.session.canBoost }?.session?.boost?.collectAsState()?.value, onBoostChange = { host?.session?.setBoost(it) },
            modifier = modifier.fillMaxSize()
                .onGloballyPositioned { swipeRoot = it.positionInRoot() }
                .then(if (inPip) Modifier else Modifier.playerVerticalSwipe(
                    startsOn = { at -> gestureLock?.onBar(swipeRoot + at, bandPx) != true },
                    lock = gestureLock,
                    onDelta = { dy -> fsDrag = (fsDrag + dy).coerceAtLeast(0f); fsSwiped = true },
                    onEnd = { total, v ->
                        val leaves = total > leaveAt || v > 1200f
                        fsSwiped = leaves
                        if (leaves) leaveFullscreen()
                        else scope.launch { androidx.compose.animation.core.animate(fsDrag, 0f) { x, _ -> fsDrag = x } }
                    },
                ))
                .graphicsLayer { translationY = fsDrag; alpha = 1f - (fsDrag / (leaveAt * 4f)).coerceIn(0f, 0.4f) },
            openAgeSetting = openAgeSetting, openNormally = openNormally, tryAccountNow = tryAccountNow,
            fullscreen = true, controlsEnabled = !inPip, onBack = if (inPip) null else minimiseVideo,
            onClose = if (inPip) null else closeVideo,
        )
        }
        // The panel opens and closes with the picture: one progress value (0 closed .. 1 open) sets the panel's width and so the picture's. A swipe on the panel
        // drives the same value, and on release it finishes closing or springs back. Its width is read at layout time, so no frame recomposes the player.
        val motion = com.greenaltambe.vela.ui.theme.LocalMotion.current
        val panelProgress = remember { androidx.compose.animation.core.Animatable(0f) }
        // What it showed stays in it while it closes.
        val lastPart = remember { mutableStateOf(VideoPart.ABOUT) }
        if (shownPart != null) lastPart.value = shownPart
        LaunchedEffect(sidePanel) {
            panelProgress.animateTo(if (sidePanel) 1f else 0f, com.greenaltambe.vela.ui.look.VelaMotion.tween(motion, com.greenaltambe.vela.ui.look.VelaMotion.Level.STANDARD))
        }
        val panelFullPx = with(density) { sideWidth.toPx() }
        val panelDismissAt = with(density) { 72.dp.toPx() }
        var panelDrag by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        if (!inPip && (sidePanel || panelProgress.value > 0f)) Box(
            Modifier
                .layout { measurable, constraints ->
                    val w = (panelFullPx * panelProgress.value).toInt().coerceAtLeast(0)
                    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(w, placeable.height) { placeable.place(0, 0) }
                }
                .fillMaxHeight().clipToBounds()
                .pointerInput(panelFullPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { panelDrag = 0f },
                        onDragEnd = {
                            if (panelDrag > panelDismissAt) closePanel()
                            else scope.launch { panelProgress.animateTo(1f, com.greenaltambe.vela.ui.look.VelaMotion.tween(motion, com.greenaltambe.vela.ui.look.VelaMotion.Level.QUICK)) }
                        },
                        onDragCancel = { scope.launch { panelProgress.animateTo(1f) } },
                    ) { _, d ->
                        panelDrag = (panelDrag + d).coerceAtLeast(0f)
                        scope.launch { panelProgress.snapTo((1f - panelDrag / panelFullPx).coerceIn(0f, 1f)) }
                    }
                },
        ) {
            // The content keeps its full width and is cut off at the right as the panel narrows, so it slides away instead of being squeezed.
            Box(Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true)) {
                Box(
                    Modifier.width(sideWidth).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                        .padding(top = panelStyle.margin, bottom = panelStyle.margin, start = panelStyle.margin, end = panelStyle.margin + endInset).testTag("video.sidePanel"),
                ) { DarkTheme { panel(lastPart.value, PanelForm.CARD, Modifier.fillMaxSize()) } }
            }
        }
        }
        // Dark like the panel, so a sheet over a film does not light up the room.
        DarkTheme {
            if (saveMenu) SaveSheet(
                services, video, onMessage = { note, error -> actionNote = note; actionError = error },
                onChanged = { saveRevision++ }, onDismiss = { saveMenu = false },
            )
            if (shareOpen) ShareSheet(
                video = video.copy(title = shownTitle), positionMs = host.controllerState.value.positionMs,
                onDone = { message -> actionError = null; if (message != null) actionNote = message; shareOpen = false }, onDismiss = { shareOpen = false },
            )
        }
        return
    }

    val current = currentChapter(chapters, position)
    val attemptLog by services.log.attempts.collectAsState()
    val resolveStart = androidx.compose.runtime.remember(video.id) { kotlin.time.Clock.System.now() }
    val resolvingNote = resolveNote(attemptLog, video.id, resolveStart, services.accounts.active.value.isSignedIn && !services.isPrivate, services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.accountFallbackMode) != com.greenaltambe.vela.core.settings.AccountFallbackMode.NEVER)

    val sheetNow = navigator.playerSheetState
    // Out of full screen the window turns and the picture finds its new place first; the captions come back after that.
    var captionsBack by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(CAPTIONS_WAIT_MS); captionsBack = true }
    val playerBox: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().testTag("video.player")) {
            if (host != null) PlayerView(
                host, video, chapters, markers, Modifier.fillMaxSize(), onBack = minimiseVideo, onClose = closeVideo, seekStepSeconds = seekStep, holdSpeed = holdSpeedSetting, swipeBrightness = swipeBrightness, swipeVolume = swipeVolume, onPrevious = onPreviousVideo, onNext = onNextVideo,
                onOpenChapters = if (chapters.isNotEmpty()) ({ show(VideoPart.CHAPTERS) }) else null,
                autoplay = autoplay, onAutoplayChange = setAutoplay,
                repeat = navigator.repeatOne, onRepeatChange = { navigator.repeatOne = it },
                captionStyle = captionStyle, onCaptionStyleChange = { it.write(services.settings) },
                captionsShown = { captionsBack && sheetNow?.dragged != true && progressNow() > CAPTIONS_FROM },
                boost = host?.takeIf { it.session.canBoost }?.session?.boost?.collectAsState()?.value, onBoostChange = { host?.session?.setBoost(it) },
                controlsEnabled = (fullyExpanded && !inPip),
                isLive = liveNow, resolvingNote = resolvingNote, storyboard = info?.storyboard,
                openAgeSetting = openAgeSetting, openNormally = openNormally, tryAccountNow = tryAccountNow,
                wide = wide, onToggleWide = if (canWiden) ({ navigator.wideVideo = !wide }) else null, onOpenPanel = if (wide && shownPart == null) ({ show(openFirst) }) else null, watching = watching,
                overlay = skipOverlay, overlayShown = prompt != null || notice != null,
            ) else Box(Modifier.fillMaxSize().padding(Spacing.gutter), contentAlignment = Alignment.Center) {
                Text("No video player is available on this system: nothing will play. (On Linux install mpv-libs.)", Modifier.testTag("video.noPlayer"), maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    // A failed details request is a passing notice, not text on the page.
    LaunchedEffect(infoError) { if (infoError != null) actionToasts.show("Some details couldn't be loaded right now.") }
    val loadingInfo = info == null && infoError == null
    val meta = listOfNotNull(formatViews(info?.viewCount ?: video.viewCount), formatAge(info?.uploadDate ?: video.uploadedAt, services.clock.now()) ?: video.publishedText?.takeIf { it.isNotBlank() }).joinToString(", ")
    val toggleSubscription: () -> Unit = { changeSubscription(channels[0].id, channelName, avatarUrl, !subscribed) { subscribed = it } }
    val subscribe: @Composable (Modifier, Boolean) -> Unit = { m, tight ->
        if (channels.size > 1) SubscribePill(channels.all { c -> remember(c.id, channelsOpen) { services.subscriptions.isSubscribed(c.id) } }, { channelsOpen = true }, m.testTag("video.subscribe"))
        else SubscribeControl(services, channels[0], subscribed, toggleSubscription, m, tight)
    }
    if (channelsOpen) ChannelsSheet(services, channels, { channelsOpen = false }) { c -> channelsOpen = false; openOne(c) }

    // What is rarely needed is in the three dots beside the title.
    val canContribute = host != null && !services.isPrivate && services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.showContribute)
    val rare = listOfNotNull(
        if (titleReplaced) VelaAction(if (showOriginalTitle) "Show the DeArrow title" else "Show the original title", AppIcons.edit, tag = "video.toggleOriginal") { showOriginalTitle = !showOriginalTitle } else null,
        if (pageActions.download?.tag == "video.download") VelaAction("Download options", AppIcons.tune, "Quality, or the sound only", tag = "video.download.options") { downloadDialog = true } else null,
        if (canContribute) VelaAction("Contribute", AppIcons.add, "Mark a sponsor segment, suggest a thumbnail", tag = "contribute.toggle") { contributing = true } else null,
    )
    val dots: @Composable () -> Unit = {
        VideoMenu(services, video, page = rare, button = { label, open ->
            if (column || wide) VelaTooltip("More options") { ActionPill(VelaAction(label, AppIcons.more, tag = "video.more", onClick = open), VelaTheme.styles.button.shape, wide = false) } else VelaMoreButton(label, open, Modifier.testTag("video.more"))
        })
    }
    val contribute: @Composable () -> Unit = {
        ContributeSection(modules, video.id, player?.positionMs ?: 0, player?.durationMs ?: 0, submitting, onStatus = { submitting = it }, onClose = { contributing = false })
    }
    // The card: what opens, each with a taste of what is inside.
    val links = parts.mapNotNull { p ->
        when (p) {
            // The comment comes as NewPipe's light HTML (`<br>`, `&quot;`); the panel parses it, the taste shows it as plain text.
            VideoPart.COMMENTS -> {
                val top = comments.firstOrNull()?.text
                val taste = remember(top) { top?.let { com.greenaltambe.vela.extractor.plainDescription(it).trim().replace(Regex("\\s+"), " ") } }
                VelaLink("Comments", AppIcons.comment, if (comments.isEmpty()) null else commentTotal?.let { formatCount(it) } ?: "${comments.size}${if (commentsNext != null) "+" else ""}", taste?.let { "\u201C$it\u201D" }, tag = "video.commentsButton") { show(p) }
            }
            VideoPart.CHAT -> VelaLink(if (liveNow) "Live chat" else "Chat replay", AppIcons.comment, supporting = chat.lines.lastOrNull()?.let { "${it.author.removePrefix("@")}: ${it.text}" } ?: if (liveNow) "See what others are writing" else "Follows the video", tag = "video.chat.toggle") { show(p) }
            VideoPart.CHAPTERS -> VelaLink("Chapters", AppIcons.menu, current?.let { "${chapters.indexOf(it) + 1} of ${chapters.size}" } ?: "${chapters.size}", current?.let { "Now: ${it.title}" }, tag = "video.chaptersButton") { show(p) }
            else -> null
        }
    }
    // The page under the title: the same on a phone held upright and beside the picture on one held sideways.
    val page: LazyListScope.() -> Unit = {
        item(key = "channel") { VideoChannel(channels, openChannel, control = subscribe) }
        item(key = "actions") { VideoTiles(pageActions) }
        if (contributing && canContribute) item(key = "contribute") { contribute() }
        if (links.isNotEmpty()) item(key = "links") { VelaLinkCard(links) }
        upNext(true)
    }

    // Autoplay: off unless switched on (here or in Settings). When this video ends, the queue's next video plays, else the first related one.
    var autoplayed by remember(video.id) { mutableStateOf(false) }
    LaunchedEffect(player?.status, autoplay) {
        if (!autoplay || navigator.repeatOne || autoplayed || offline != null || player?.status != com.greenaltambe.vela.player.PlaybackStatus.ENDED) return@LaunchedEffect
        autoplayed = true
        // A queue goes on by itself in the shell, autoplay or not. It may just have done so, and this page is then no longer the video that is on.
        if (navigator.queue.isNotEmpty() || navigator.nowPlaying?.id.let { it != null && it != video.id }) return@LaunchedEffect
        val nextRelated = relatedShown.firstOrNull { it.id != video.id && !it.isShort }
        if (nextRelated == null) return@LaunchedEffect
        navigator.advanceByItself(services.wellbeing.inARowLimit()) { navigator.replaceWithVideo(nextRelated); true }
    }

    if (downloadDialog) DownloadDialog(services, listOf(video), onDismiss = { downloadDialog = false })
    if (saveMenu) SaveSheet(
        services, video, onMessage = { note, error -> actionNote = note; actionError = error },
        onChanged = { saveRevision++ }, onDismiss = { saveMenu = false },
    )
    if (shareOpen) ShareSheet(
        video = video.copy(title = shownTitle), positionMs = host?.controllerState?.value?.positionMs ?: position,
        onDone = { message -> actionError = null; if (message != null) actionNote = message; shareOpen = false }, onDismiss = { shareOpen = false },
    )

    // ---- where everything stands when the page is open, in pixels. It is laid out once at that size; the sheet around it clips and moves it. ----
    val pageStyle = VelaTheme.styles.videoPage
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    val space = VelaTheme.spacing
    val topInset = if (com.greenaltambe.vela.ui.LocalStatusBarTaken.current) 0 else WindowInsets.safeDrawing.getTop(density)
    // Only a phone held sideways has the page run under a camera cutout; elsewhere the shell keeps clear of it.
    val sideInsets = LocalPhoneSideways.current
    val leftInset = if (sideInsets) WindowInsets.safeDrawing.getLeft(density, direction) else 0
    val rightInset = if (sideInsets) WindowInsets.safeDrawing.getRight(density, direction) else 0
    val w = winW.roundToInt(); val h = winH.roundToInt()
    val around = with(density) { space.smd.roundToPx() }
    val picture: IntRect; val under: IntRect; val beside: IntRect
    with(density) {
        fun pictureAt(left: Int, top: Int, width: Float) = IntRect(androidx.compose.ui.unit.IntOffset(left, top), androidx.compose.ui.unit.IntSize(width.roundToInt(), (width * 9f / 16f).roundToInt()))
        when (layout) {
            VideoPageLayout.UPRIGHT -> {
                val width = minOf(winW, winH * pageStyle.uprightShare * 16f / 9f)
                picture = pictureAt(((winW - width) / 2).roundToInt(), topInset, width)
                under = IntRect(0, picture.bottom, w, maxOf(h, picture.bottom)); beside = IntRect.Zero
            }
            VideoPageLayout.SIDEWAYS -> {
                val top = maxOf(topInset, pageStyle.sidewaysTop.roundToPx())
                val left = leftInset + space.md.roundToPx()
                val width = minOf((winW - leftInset - rightInset) * pageStyle.sidewaysShare, (winH - top - pageStyle.sidewaysUnder.toPx()) * 16f / 9f).coerceAtLeast(100f)
                picture = pictureAt(left, top, width)
                under = IntRect(left, picture.bottom, picture.right, h); beside = IntRect(picture.right, topInset, w - rightInset, h)
            }
            VideoPageLayout.WIDE -> if (wide) {
                val top = topInset + space.smd.roundToPx()
                val margin = pageStyle.margin.toPx()
                val panelW = if (shownPart == null) 0f else VelaTheme.styles.panel.wideWidth.toPx() + space.smd.toPx()
                val width = (winW - margin * 2 - panelW).coerceAtLeast(winW * 0.3f)
                val height = minOf(width * 9f / 16f, winH - top - pageStyle.underPicture.toPx()).coerceAtLeast(100f)
                val band = IntRect(androidx.compose.ui.unit.IntOffset(margin.roundToInt(), top), androidx.compose.ui.unit.IntSize(width.roundToInt(), height.roundToInt()))
                // On its way to or from the small player the picture is only the video, without the black beside it, which stays exactly where it was.
                val video = minOf(width, height * 16f / 9f)
                picture = if (notFullyOpen) pictureAt((margin + (width - video) / 2).roundToInt(), top, video) else band
                under = IntRect(band.left - around, band.bottom, band.right + around, h)
                beside = IntRect(band.right + space.smd.roundToPx(), top, (winW - margin).roundToInt(), h - space.smd.roundToPx())
            } else {
                val top = topInset + space.smd.roundToPx()
                val side = pageStyle.sideColumn.toPx(); val between = pageStyle.columnGap.toPx()
                val width = minOf(winW - pageStyle.margin.toPx() * 2 - between - side, (winH - top - pageStyle.underPicture.toPx()) * 16f / 9f).coerceAtLeast(winW * 0.3f)
                picture = pictureAt(((winW - width - between - side) / 2).roundToInt(), top, width)
                // Both columns reach a little past their content, for the highlights of what is pressed.
                under = IntRect(picture.left - around, picture.bottom, picture.right + around, h)
                beside = (picture.right + between.roundToInt()).let { IntRect(it - around, top, it + side.roundToInt() + around, h) }
            }
        }
    }
    androidx.compose.runtime.SideEffect { navigator.playerSheetState?.openPicture = picture }
    val corner = if (picture.left > 0) pageStyle.corner else 0.dp
    val bg = MaterialTheme.colorScheme.background
    // Above an edge-to-edge picture the status bar is black, as if the picture went on.
    val blackTop = layout == VideoPageLayout.UPRIGHT && topInset > 0 && corner == 0.dp
    if (blackTop && fullyExpanded) com.greenaltambe.vela.ui.platform.DarkBehindStatusBar()
    val black = com.greenaltambe.vela.ui.theme.ExtraColors.mediaBackground
    // Where the picture is at rest in the minimised player: a thumbnail on its card, or the whole floating window.
    val miniRect = { miniPicture?.invoke() ?: androidx.compose.ui.geometry.Rect(0f, 0f, picture.width.toFloat(), picture.height.toFloat()) }

    Box(
        modifier.fillMaxSize().drawBehind {
            val p = progressNow()
            if (p > 0.05f) drawRect(bg, alpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f))
            if (blackTop) drawRect(black, size = androidx.compose.ui.geometry.Size(this.size.width, picture.top * p), alpha = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f))
        },
    ) {
        // Once the page has been shown it stays composed (hidden, and clipped away by the sheet while it is a card): composing it again every time
        // the page is expanded was a ~100 ms stall in the middle of the animation.
        if (showDetailsPane && !detailsKept.value) detailsKept.value = true
        if (showDetailsPane || detailsKept.value) {
            val gutter = Spacing.gutter
            val end = with(density) { WindowInsets.safeDrawing.getBottom(this).toDp() } + space.sm
            when (layout) {
                VideoPageLayout.UPRIGHT -> PageArea(under, progressNow) {
                    LazyColumn(Modifier.fillMaxSize().testTag("video.list"), detailsStates.getValue(layout), PaddingValues(start = gutter, end = gutter, top = pageStyle.top, bottom = end), userScrollEnabled = detailsScrollable, verticalArrangement = rowGap) {
                        item(key = "title") { VideoTitle(shownTitle, meta, loadingInfo, { show(VideoPart.ABOUT) }, menu = dots) }
                        page()
                    }
                    PanelOver(shownPart, fromBelow = true) { panel(it, PanelForm.UNDER, Modifier.fillMaxSize()) }
                }
                VideoPageLayout.SIDEWAYS -> {
                    PageArea(under, progressNow) { VideoTitle(shownTitle, meta, loadingInfo, { show(VideoPart.ABOUT) }, Modifier.padding(top = space.sm), oneLine = true, menu = dots) }
                    PageArea(beside, progressNow) {
                        LazyColumn(Modifier.fillMaxSize().testTag("video.list"), detailsStates.getValue(layout), PaddingValues(start = space.md, end = space.md, top = space.smd, bottom = end), userScrollEnabled = detailsScrollable, verticalArrangement = rowGap) { page() }
                        PanelOver(shownPart, fromBelow = false) { panel(it, PanelForm.BESIDE, Modifier.fillMaxSize()) }
                    }
                }
                VideoPageLayout.WIDE -> {
                    PageArea(under, progressNow) {
                        LazyColumn(Modifier.fillMaxSize().testTag("video.list"), detailsStates.getValue(layout), PaddingValues(start = space.smd, end = space.smd, top = pageStyle.top, bottom = end), userScrollEnabled = detailsScrollable, verticalArrangement = rowGap) {
                            item(key = "title") { WideTitle(shownTitle, { show(VideoPart.ABOUT) }) }
                            item(key = "actions") { VideoActionLine(pageActions, channels, openChannel, menu = dots, control = subscribe) }
                            if (contributing && canContribute) item(key = "contribute") { contribute() }
                            item(key = "about") { VideoDescriptionCard(about.description, meta, loadingInfo, { show(VideoPart.ABOUT) }) }
                        }
                    }
                    PageArea(beside, progressNow) {
                        if (column && shownPart != null) panel(shownPart, PanelForm.COLUMN, Modifier.fillMaxSize())
                        if (wide) PanelOver(shownPart, fromBelow = false) { panel(it, PanelForm.CARD, Modifier.fillMaxSize()) }
                    }
                }
            }
        }

        Box(
            Modifier
                .layout { measurable, _ ->
                    val p = progressNow()
                    val mini = miniRect()
                    val width = (mini.width + (picture.width - mini.width) * p).roundToInt()
                    val height = (mini.height + (picture.height - mini.height) * p).roundToInt()
                    // The picture is always measured at its full size (so the player, its controls and the video surface are laid out once) and
                    // drawn scaled down to the current size: the morph costs a transform per frame, not a re-measure of everything inside.
                    val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(picture.width, picture.height))
                    layout(width, height) {
                        placeable.placeWithLayer((picture.left * p + mini.left * (1f - p)).roundToInt(), (picture.top * p + mini.top * (1f - p)).roundToInt()) {
                            val q = progressNow()
                            val scale = (mini.width + (picture.width - mini.width) * q) / picture.width
                            scaleX = scale; scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                            shape = RoundedCornerShape((miniCorner.toPx() * (1f - q) + corner.toPx() * q) / scale)
                            clip = true
                        }
                    }
                }
                .then(if (tapToExpand && onExpand != null) Modifier.clickable { onExpand() } else Modifier),
        ) { playerBox() }
    }
}

private const val TRANSCRIPT = "Transcript"

/** A part of the page at [rect], whatever size the sheet has just now, so nothing in it is measured again while the page opens. It fades and rises with the page. */
@Composable
private fun PageArea(rect: IntRect, progress: () -> Float, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) = Box(
    Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(rect.width.coerceAtLeast(0), rect.height.coerceAtLeast(0)))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(rect.left, rect.top) }
    }.graphicsLayer {
        val p = progress()
        alpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
        translationY = (1f - p) * 48.dp.toPx()
    },
    content = content,
)

/** How far open the page must be for captions: they go with the first movement towards the mini player, and stay away there. */
private const val CAPTIONS_FROM = 0.99f

/** About as long as a phone takes to turn upright. */
private const val CAPTIONS_WAIT_MS = 400L

/** The panel over a part of the page: it slides in from below or from the end, and what it showed stays in it while it leaves. */
@Composable
private fun PanelOver(part: VideoPart?, fromBelow: Boolean, panel: @Composable (VideoPart) -> Unit) {
    val motion = com.greenaltambe.vela.ui.theme.LocalMotion.current
    val last = remember { mutableStateOf(part) }
    if (part != null) last.value = part
    val move = VelaMotion.tween<androidx.compose.ui.unit.IntOffset>(motion)
    val fade = VelaMotion.tween<Float>(motion, VelaMotion.Level.QUICK)
    val (enter, exit) = when {
        motion.reduced -> androidx.compose.animation.fadeIn(fade) to androidx.compose.animation.fadeOut(fade)
        fromBelow -> androidx.compose.animation.slideInVertically(move) { it } to androidx.compose.animation.slideOutVertically(move) { it }
        else -> androidx.compose.animation.slideInHorizontally(move) { it } to androidx.compose.animation.slideOutHorizontally(move) { it }
    }
    androidx.compose.animation.AnimatedVisibility(part != null, Modifier.fillMaxSize().clipToBounds(), enter = enter, exit = exit) { last.value?.let { panel(it) } }
}

/** The stored page of a download as the [VideoInfo] the page works with. */
private fun storedVideoInfo(o: OfflineVideo): VideoInfo = VideoInfo(
    id = o.download.videoId,
    title = o.info?.title ?: o.download.title,
    description = o.description,
    channelId = o.download.channelId,
    channelName = o.info?.channelName.orEmpty(),
    durationSeconds = o.info?.durationSeconds ?: 0,
    viewCount = o.info?.viewCount,
    likeCount = o.info?.likeCount,
    chapters = o.chapters,
)
