@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.extractor.chain.AttemptOutcome
import com.greenaltambe.vela.extractor.chain.TierAttempt
import com.greenaltambe.vela.extractor.chain.TierId
import com.greenaltambe.vela.shorts.hiddenShorts
import com.greenaltambe.vela.shorts.ShortsRead
import com.greenaltambe.vela.shorts.ShortsOrigin
import com.greenaltambe.vela.shorts.ShortsFeed
import com.greenaltambe.vela.core.settings.shortsEnabled
import androidx.compose.material3.toShape
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.Accent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.modules.ryd.compact
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.auth.VideoRating
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.PagedList
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.extractor.videoPagedList
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.EmptyState
import com.greenaltambe.vela.ui.components.formatCount
import com.greenaltambe.vela.ui.components.formatViews
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalShare
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** What the Shorts page last showed (the list and which one was on), kept for as long as the shell lives so coming back does not reload it. */
class ShortsFeedStore {
    /** The account and the region [shorts] were fetched for: another of either starts afresh. */
    var madeFor: String? = null
    var shorts: PagedList<VideoSummary> = videoPagedList()
    var page: Int = 0
    /** What playing a Short found out about it (a listing may name no channel, or no title), by video id. */
    val lookedUp = androidx.compose.runtime.mutableStateMapOf<String, com.greenaltambe.vela.player.MediaInfo>()
    var feed: ShortsFeed? = null

    fun clear() { madeFor = null; shorts = videoPagedList(); page = 0; lookedUp.clear(); feed = null }
}

/** A channel Shorts can be taken from: its id, name and picture. */
internal class ShortsChannel(val id: String, val name: String, val avatar: String?)

/**
 * Where an endless Shorts feed comes from: the Shorts tabs of channels you subscribe to and channels seen on Home, a few at a time, three
 * shorts from each per round, mixed up. (Searching for Shorts only returns ordinary videos, so the channels' own Shorts tabs are the source.)
 * A channel's page of Shorts is fetched once and handed out over later rounds, then its next page.
 */
internal class ShortsSource(
    private val services: AppServices, private val first: ShortsChannel? = null,
    /** Play the first channel's Shorts in their own order until they run out, before mixing in other channels (a Short opened from its channel). */
    private val stayOnFirst: Boolean = false,
    /** Shorts already in the list (the one opened and the ones that follow it), never handed out again. */
    alreadyQueued: Set<String> = emptySet(),
    private val seed: () -> List<ShortsChannel>,
) {
    private val seen = alreadyQueued.toMutableSet()
    private var firstDone = false
    private val buffers = HashMap<String, ArrayDeque<VideoSummary>>()
    private val continuations = HashMap<String, String?>()
    private var order: List<ShortsChannel> = emptyList()
    private var cursor = 0

    suspend fun next(count: Int = 8): List<VideoSummary> {
        if (stayOnFirst && first != null && !firstDone) {
            val out = mutableListOf<VideoSummary>()
            var guard = 0
            while (out.size < count && !firstDone && guard++ < 12) {
                fill(first)
                val b = buffers[first.id]
                while (b != null && b.isNotEmpty()) b.removeFirst().takeIf { seen.add(it.id) }?.let(out::add)
                if (continuations.containsKey(first.id) && continuations[first.id] == null && (buffers[first.id]?.isEmpty() != false)) firstDone = true
            }
            val rules = services.blocklist.rules()
            val kept = out.filterNot { rules.blocks(it) }
            if (kept.isNotEmpty()) return kept          // in the channel's own order: not shuffled
        }
        if (order.isEmpty()) order = (listOfNotNull(first) + (seed() + trendingChannels()).distinctBy { it.id }.filter { it.id.isNotBlank() && it.id != first?.id }.shuffled()).filter { it.id.isNotBlank() && !services.blocklist.isBlocked(it.id) }
        if (order.isEmpty()) return emptyList()
        val out = mutableListOf<VideoSummary>()
        var rounds = 0
        while (out.size < count && rounds < order.size + 3) {
            val batch = (0 until minOf(3, order.size)).map { order[(cursor + it) % order.size] }
            cursor += batch.size; rounds += batch.size
            kotlinx.coroutines.coroutineScope { batch.map { c -> async { fill(c) } }.forEach { it.await() } }
            batch.forEach { c -> repeat(3) { buffers[c.id]?.removeFirstOrNull()?.let(out::add) } }
        }
        val rules = services.blocklist.rules()
        return out.filter { seen.add(it.id) }.filterNot { rules.blocks(it) }.shuffled()
    }

    private suspend fun trendingChannels(): List<ShortsChannel> =
        (services.extractor.trending(null) as? ExtractorResult.Success)?.value?.items.orEmpty().map { ShortsChannel(it.channelId, it.channelName, it.channelAvatarUrl) }

    private suspend fun fill(c: ShortsChannel) {
        val buffer = buffers.getOrPut(c.id) { ArrayDeque() }
        if (buffer.size >= 3 || (continuations.containsKey(c.id) && continuations[c.id] == null)) return
        when (val r = services.extractor.channelShorts(c.id, continuations[c.id])) {
            is ExtractorResult.Success -> {
                continuations[c.id] = r.value.continuation
                // The channel's own tab does not say whose they are: fill that in.
                buffer += r.value.items.map { it.copy(isShort = true, channelId = c.id, channelName = it.channelName.ifBlank { c.name }, channelAvatarUrl = it.channelAvatarUrl ?: c.avatar) }
            }
            is ExtractorResult.Failure -> continuations[c.id] = null
        }
    }
}

/** This listing entry with what it lacks taken from [info]; what it already says stays. */
internal fun VideoSummary.filledFrom(info: com.greenaltambe.vela.player.MediaInfo): VideoSummary = copy(
    title = title.ifBlank { info.title }, channelId = channelId.ifBlank { info.channelId }, channelName = channelName.ifBlank { info.channelName },
    channelAvatarUrl = channelAvatarUrl ?: info.channelAvatarUrl,
)

val LocalShortsFeed = staticCompositionLocalOf<ShortsFeedStore?> { null }

/**
 * An endless feed of Shorts, one full-screen video per page: swipe up for the next, down for the previous. Only the page in view plays
 * (the player has one picture, which is drawn on that page); the others show their thumbnail. Tap pauses or plays; a finished short starts
 * again. The Shorts tab shows YouTube's own feed: the account's, else the one anyone gets, else the channels' Shorts tabs (see [ShortsFeed]); it is
 * loaded further as you near the end. Opened with a [start] Short from one of YouTube's rows on Home ([fromYouTubeRow]) it begins on that one,
 * plays the rest of the row and goes on as YouTube would. Opened from anywhere else it carries on with Shorts from its channel and others
 * ([ShortsSource]). Like and dislike work as on the video
 * page (the counts are Return YouTube Dislike's), and Comments opens the comments in a panel under a shrunk picture: they never cover the video.
 */
@Composable
fun ShortsScreen(
    services: AppServices, navigator: Navigator, modifier: Modifier = Modifier, start: VideoSummary? = null, following: List<VideoSummary> = emptyList(), stayOnChannel: Boolean = false,
    fromYouTubeRow: Boolean = false,
) {
    val revision by services.settings.revision.collectAsState()
    val region = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.contentRegion) }
    val madeFor = "${services.accounts.active.value.id}|$region|${services.isPrivate}"
    // Another account or region is another feed: the page starts afresh, and an answer still on its way for the old one is dropped.
    androidx.compose.runtime.key(madeFor, start?.id) { ShortsPages(services, navigator, modifier, start, following, stayOnChannel, fromYouTubeRow, madeFor) }
}

/** The feed's sources for one visit: YouTube's own for the Shorts tab and for a Short from a YouTube row, only the channels' Shorts otherwise. */
private fun AppServices.shortsFeed(youTube: Boolean, seed: String?, queued: Set<String>, mix: suspend () -> List<VideoSummary>): ShortsFeed {
    val account = reads?.takeIf { accounts.active.value.isSignedIn }
    val sources = if (!youTube) emptyList() else listOfNotNull(
        account?.let { reads -> ShortsOrigin.ACCOUNT to ShortsRead { s, c -> reads.shorts(s, c) } },
        ShortsOrigin.ANONYMOUS to ShortsRead { s, c -> (extractor.shortsFeed(s, c) as? ExtractorResult.Success)?.value },
    )
    return ShortsFeed(sources, mix, seed, queued) { from, to, why ->
        val tier = if (from == ShortsOrigin.ACCOUNT) TierId.AUTHENTICATED else TierId.ALT_CLIENT
        log.record(TierAttempt("shorts feed", tier, AttemptOutcome.NOTE, null, "${from.label} $why; using ${to.label}", kotlin.time.Duration.ZERO, clock.now()))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortsPages(
    services: AppServices, navigator: Navigator, modifier: Modifier, start: VideoSummary?, following: List<VideoSummary>, stayOnChannel: Boolean,
    fromYouTubeRow: Boolean, madeFor: String,
) {
    val store = LocalShortsFeed.current.takeIf { start == null }
    val reuse = store != null && store.madeFor == madeFor && store.shorts.items.isNotEmpty()
    val settingsRevision by services.settings.revision.collectAsState()
    val shortsOn = remember(settingsRevision) { services.settings.shortsEnabled() }
    var list by remember { mutableStateOf(if (reuse) store!!.shorts else if (start != null) videoPagedList().append(com.greenaltambe.vela.extractor.Page(listOf(start) + following, "more")) else videoPagedList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val tabPlayer = com.greenaltambe.vela.ui.nav.LocalTabPlayer.current
    // A desktop tab makes its player the first time it needs one (Shorts play through it).
    androidx.compose.runtime.LaunchedEffect(tabPlayer) { tabPlayer?.ensure() }
    val host = tabPlayer?.host ?: services.player
    val home = LocalHomeFeed.current
    val youTube = (start == null || fromYouTubeRow) && !stayOnChannel
    fun newFeed(): ShortsFeed {
        val queued = (listOfNotNull(start) + following).map { it.id }.toSet()
        val source = ShortsSource(
            services, start?.takeIf { it.channelId.isNotBlank() }?.let { ShortsChannel(it.channelId, it.channelName, it.channelAvatarUrl) },
            stayOnFirst = stayOnChannel, alreadyQueued = queued,
        ) {
            services.subscriptions.all().map { ShortsChannel(it.channelId, it.name, it.avatarUrl) } +
                home?.videos?.items.orEmpty().map { ShortsChannel(it.channelId, it.channelName, it.channelAvatarUrl) }
        }
        return services.shortsFeed(youTube, start?.shortsSequence.takeIf { fromYouTubeRow }, queued) { source.next() }
    }
    var feed by remember { mutableStateOf(store?.feed?.takeIf { reuse } ?: newFeed().also { store?.feed = it }) }

    fun load(more: Boolean) {
        if (loading || !shortsOn) return
        loading = true
        scope.launch {
            // Whatever goes wrong in a source, the page must be able to ask again.
            val batch = try { feed.next() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() }
            if (batch.isEmpty() && list.items.isEmpty()) failed = "None could be fetched. Check the connection and try again."
            else {
                list = if (more) list.append(com.greenaltambe.vela.extractor.Page(batch, if (batch.isEmpty()) null else "more")) else list.replace(com.greenaltambe.vela.extractor.Page(batch, "more"))
                failed = null
            }
            loading = false
        }
    }
    LaunchedEffect(shortsOn) { if (!reuse || list.items.isEmpty()) load(more = start != null) }

    // What playback looked up fills the gaps of the listing, for the page, its menus and its description alike.
    val ownLookedUp = remember { androidx.compose.runtime.mutableStateMapOf<String, com.greenaltambe.vela.player.MediaInfo>() }
    val lookedUp = store?.lookedUp ?: ownLookedUp
    val mediaNow by (host?.session?.media ?: remember { kotlinx.coroutines.flow.MutableStateFlow<com.greenaltambe.vela.player.MediaInfo?>(null) }).collectAsState()
    LaunchedEffect(mediaNow) { mediaNow?.let { if (it.title.isNotBlank() || it.channelId.isNotBlank()) lookedUp[it.videoId] = it } }
    val found = lookedUp.toMap()
    val items = remember(list, found) { if (found.isEmpty()) list.items else list.items.map { v -> found[v.id]?.let { v.filledFrom(it) } ?: v } }
    // Those the viewer's rules leave out, as far as they are known by now: they are passed over, never taken from under the pager.
    val blockedRevision by services.blocklist.revision.collectAsState()
    val hidden = remember(items, blockedRevision, settingsRevision) { services.hiddenShorts(items, exempt = start?.id) }
    if (items.isEmpty() || !shortsOn) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            when {
                !shortsOn -> EmptyState("Shorts are hidden in your settings.")
                failed != null -> EmptyState("Shorts could not load: $failed", actionLabel = "Try again", onAction = { failed = null; feed = newFeed().also { store?.feed = it }; load(false) })
                else -> LoadingSpinner(Modifier.size(40.dp), color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val pager = rememberPagerState(initialPage = (if (reuse) store!!.page else 0).coerceIn(0, items.lastIndex)) { items.size }
    val player by (host?.controllerState ?: remember { kotlinx.coroutines.flow.MutableStateFlow(com.greenaltambe.vela.player.PlayerState()) }).collectAsState()
    var paused by remember { mutableStateOf(false) }
    val muted by (host?.session?.muted ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) }).collectAsState()
    val sessionState by (host?.session?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow<SessionState>(SessionState.Idle) }).collectAsState()
    val rydRevision by services.modules.ryd.revision.collectAsState()
    var note by remember { mutableStateOf<String?>(null) }
    var commentsOpen by remember { mutableStateOf(false) }
    // Digital wellbeing: "Hide comments" (or Focus mode hiding them) takes the button away (and closes an open panel).
    val shortsSettingsRevision by services.settings.revision.collectAsState()
    val wellbeingNow by services.wellbeing.now.collectAsState()
    val hideComments = remember(shortsSettingsRevision, wellbeingNow) { services.wellbeing.hideComments() }
    LaunchedEffect(hideComments) { if (hideComments) commentsOpen = false }
    // The comments panel slides in as the picture shrinks (and back out): one animated fraction drives both, and the panel stays until it has gone.
    // The description (the same panel the video page uses) takes the same slot as the comments; opening one closes the other.
    var descriptionOpen by remember { mutableStateOf(false) }
    var descriptionFor by remember { mutableStateOf<String?>(null) }
    val open by androidx.compose.animation.core.animateFloatAsState(if (commentsOpen || descriptionOpen) 1f else 0f, androidx.compose.animation.core.tween(280), label = "shortsComments")
    var commentsFor by remember { mutableStateOf<String?>(null) }
    if (commentsOpen) commentsFor = items.getOrNull(pager.settledPage)?.id
    LaunchedEffect(commentsOpen, open) { if (!commentsOpen && open == 0f) commentsFor = null }
    if (descriptionOpen) descriptionFor = items.getOrNull(pager.settledPage)?.id
    LaunchedEffect(descriptionOpen, open) { if (!descriptionOpen && open == 0f) descriptionFor = null }
    val descriptionInfo by androidx.compose.runtime.produceState<com.greenaltambe.vela.extractor.VideoInfo?>(null, descriptionFor) { value = descriptionFor?.let { (services.extractor.videoInfo(it) as? ExtractorResult.Success)?.value } }
    val comments = remember(commentsFor) { commentsFor?.let { CommentsController(services, scope, it) } }
    LaunchedEffect(comments) { comments?.load(false) }

    // Remember where we were and what we loaded, for the next visit.
    DisposableEffect(Unit) {
        onDispose {
            if (store != null) { store.madeFor = madeFor; store.shorts = list; store.page = pager.settledPage }
            host?.session?.stop()                 // nothing else shows this video: do not leave it playing out of sight
        }
    }
    // The page in view plays; more is fetched as the end nears; its Return YouTube Dislike counts are asked for.
    // The list the effect reads is the CURRENT one: it was captured at the first composition before, so a Short opened from a channel (a list of one
    // that then grows) never found the next page's video, never started it, and the previous Short went on playing.
    val itemsNow by androidx.compose.runtime.rememberUpdatedState(items)
    val hiddenNow by androidx.compose.runtime.rememberUpdatedState(hidden)
    LaunchedEffect(pager, host) {
        var last = pager.settledPage
        var direction = 1
        snapshotFlow {
            val page = pager.settledPage
            val id = itemsNow.getOrNull(page)?.id
            val skip = id != null && id in hiddenNow
            // For a hidden one the length counts too: at the end of the list it moves on when more arrive.
            listOf(page, id, skip, if (skip) itemsNow.size else 0)
        }.distinctUntilChanged().collect { (_, _, skip, _) ->
            val page = pager.settledPage
            if (page != last) { direction = if (page < last) -1 else 1; last = page }
            val v = itemsNow.getOrNull(page)
            if (v == null) { host?.session?.stop(); return@collect }   // nothing to play on this page yet: never leave the previous one sounding
            if (skip == true) {
                host?.session?.stop()
                // On in the direction of travel; back from the very first one there is only forward.
                val to = (page + direction).takeIf { it in itemsNow.indices } ?: (page + 1).takeIf { direction < 0 && it in itemsNow.indices }
                // In its own job: a finger that catches the pager cancels the scroll, and must not end this watching.
                if (to != null) scope.launch { pager.animateScrollToPage(to) }
                return@collect
            }
            paused = false
            // A Short does not wait for its title and channel: they are filled in as they arrive.
            if (host != null) { host.onBeforePlayback(); host.session.start(v.id, v, awaitInfo = false) }
            services.modules.ryd.votes(v.id)
        }
    }
    // More is fetched as the end nears, also when the list is still short after the last fetch.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage to itemsNow.size }.distinctUntilChanged().collect { (page, size) -> if (size > 0 && page >= size - 3) load(more = true) }
    }
    // The title and channel of the next one are fetched while this one plays: it then starts complete, and the rules know it before it is reached.
    val askedAhead = remember { HashSet<String>() }
    LaunchedEffect(pager) {
        snapshotFlow { itemsNow.getOrNull(pager.settledPage + 1) }.collect { v ->
            if (v == null || (v.title.isNotBlank() && v.channelId.isNotBlank()) || !askedAhead.add(v.id)) return@collect
            scope.launch {
                (services.extractor.videoInfo(v.id) as? ExtractorResult.Success)?.value?.let { info ->
                    lookedUp[v.id] = com.greenaltambe.vela.player.MediaInfo(v.id, info.title, info.channelName, info.thumbnailUrl, info.channelId, info.channelAvatarUrl)
                }
            }
        }
    }
    // The streams of the next two Shorts and the previous one are looked up while this one plays, so a swipe starts them without the ~1.3 s lookup
    // (measured, report 240). Hidden ones are skipped by the pager, so they are not fetched.
    LaunchedEffect(pager, host) {
        if (host == null) return@LaunchedEffect
        snapshotFlow { listOf(1, 2, -1).mapNotNull { itemsNow.getOrNull(pager.settledPage + it)?.id?.takeIf { id -> id !in hiddenNow } } }
            .distinctUntilChanged().collect { ids -> if (ids.isNotEmpty()) host.session.prefetch(ids) }
    }
    // Silence the Short being swiped away at once, not only when the next one has settled and started (the next one can take a while to resolve).
    LaunchedEffect(pager, host) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { page ->
            if (page != pager.settledPage && host != null) host.session.pause()
        }
    }
    // A swipe that comes back to the same Short (let go half way) carries on playing it.
    LaunchedEffect(pager, host) {
        snapshotFlow { pager.isScrollInProgress }.distinctUntilChanged().collect { scrolling ->
            if (!scrolling && host != null && !paused && (sessionState as? SessionState.Ready)?.videoId == itemsNow.getOrNull(pager.settledPage)?.id) host.session.play()
        }
    }
    LaunchedEffect(note) { if (note != null) { kotlinx.coroutines.delay(2500); note = null } }
    // A short that ends starts over.
    LaunchedEffect(player.status) { if (player.status == PlaybackStatus.ENDED) { host?.session?.seekTo(0); host?.session?.play() } }
    val clipboard = LocalClipboardManager.current
    val share = LocalShare.current
    val canRate = services.actions != null && services.accounts.active.value.isSignedIn
    val liked = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val disliked = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

    // The options menu (three dots, or hold the picture), and captions: once switched on they stay on for the next Short.
    var menu by remember { mutableStateOf<ShortsMenu?>(null) }
    // YouTube's Shorts keys: Space or K play and pause, M mutes, Up and Down (or Page Up and Page Down) go to the previous and next Short, Left and
    // Right seek 5 s, J and L 10 s. While a menu or a panel is open the keys are left alone (a panel may scroll with them).
    val shortsKeys by androidx.compose.runtime.rememberUpdatedState { e: androidx.compose.ui.input.key.KeyEvent ->
        val k = androidx.compose.ui.input.key.Key
        val plain = !e.isCtrlPressed && !e.isAltPressed && !e.isMetaPressed && !e.isShiftPressed
        if (!plain || menu != null || commentsOpen || descriptionOpen) false
        else if (e.key == k.Spacebar || e.key == k.K || e.key == k.M || e.key == k.DirectionUp || e.key == k.DirectionDown || e.key == k.PageUp || e.key == k.PageDown ||
            e.key == k.DirectionLeft || e.key == k.DirectionRight || e.key == k.J || e.key == k.L) {
            // Only the press acts; its release is taken too, so nothing else reacts to half of it.
            if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) when (e.key) {
                k.Spacebar, k.K -> if (host != null) { if (player.status == PlaybackStatus.PLAYING) { host.session.pause(); paused = true } else { host.session.play(); paused = false } }
                k.M -> host?.session?.toggleMute()
                k.DirectionUp, k.PageUp -> (pager.settledPage - 1).takeIf { it >= 0 }?.let { scope.launch { pager.animateScrollToPage(it) } }
                k.DirectionDown, k.PageDown -> (pager.settledPage + 1).takeIf { it < itemsNow.size }?.let { scope.launch { pager.animateScrollToPage(it) } }
                else -> {
                    val step = when (e.key) { k.DirectionLeft -> -5_000L; k.DirectionRight -> 5_000L; k.J -> -10_000L; else -> 10_000L }
                    host?.session?.seekTo((player.positionMs + step).coerceIn(0L, player.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
                }
            }
            true
        } else false
    }
    androidx.compose.runtime.DisposableEffect(navigator) {
        val handler: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { shortsKeys(it) }
        navigator.pageKeys = handler
        onDispose { if (navigator.pageKeys === handler) navigator.pageKeys = null }
    }
    var captionsOn by remember { mutableStateOf(false) }
    var captionStyle by remember { mutableStateOf(com.greenaltambe.vela.core.settings.CaptionStyle.read(services.settings)) }
    val captionTracks by (host?.session?.captions ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.greenaltambe.vela.extractor.CaptionTrack>()) }).collectAsState()
    val activeCaption by (host?.session?.activeCaption ?: remember { kotlinx.coroutines.flow.MutableStateFlow<com.greenaltambe.vela.extractor.CaptionTrack?>(null) }).collectAsState()
    LaunchedEffect(captionsOn, captionTracks, activeCaption) { if (captionsOn && activeCaption == null && captionTracks.isNotEmpty()) host?.session?.selectCaption(host.session.defaultCaption()) }
    val fetchText = com.greenaltambe.vela.ui.platform.LocalTextFetcher.current
    val cues by androidx.compose.runtime.produceState(emptyList<com.greenaltambe.vela.library.Cue>(), activeCaption, fetchText) {
        val track = activeCaption
        value = if (track == null || fetchText == null) emptyList() else fetchText(track.url)?.let { com.greenaltambe.vela.library.Vtt.parse(it) }.orEmpty()
    }
    val shownCues = if (cues.isEmpty()) emptyList() else remember(cues, player.positionMs / 100) { com.greenaltambe.vela.library.Vtt.active(cues, player.positionMs) }
    val shortHaptics = com.greenaltambe.vela.ui.player.rememberPlayerHaptics()
    PlatformBackHandler(enabled = commentsOpen || descriptionOpen) { commentsOpen = false; descriptionOpen = false }
    menu?.let { m ->
        val menuVideo = items.getOrNull(pager.settledPage)
        if (menuVideo != null && host != null) ShortsMenus(
            services, navigator, host.session, menuVideo, m, speed = player.speed, onMenu = { menu = it },
            captionStyle = captionStyle, onCaptionStyle = { captionStyle = it; it.write(services.settings) }, onCaptionsOn = { captionsOn = it }, onNote = { note = it },
            onDescription = { commentsOpen = false; descriptionOpen = true },
        )
    }
    com.greenaltambe.vela.ui.platform.DarkBehindStatusBar()
    Column(modifier.fillMaxSize().background(ExtraColors.mediaBackground)) {
        Box(Modifier.fillMaxWidth().weight(1f - 0.58f * open)) {
            VerticalPager(pager, Modifier.fillMaxSize().testTag("shorts.pager").oneShortPerScroll(pager, scope), beyondViewportPageCount = 0) { page ->
                val v = items[page]
                if (v.id in hidden) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Hidden by your blocklist or filters", color = ExtraColors.onMedia, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("shorts.hidden"))
                    }
                    return@VerticalPager
                }
                val current = pager.settledPage == page && pager.currentPage == page
                val live = current && (sessionState as? SessionState.Ready)?.videoId == v.id
                val votes = remember(rydRevision, v.id) { services.modules.ryd.cached(v.id) }
                fun rate(target: VideoRating) {
                    if (!canRate) { note = if (services.isPrivate) "Rating is not available in incognito" else "Sign in to rate videos"; return }
                    val (wasLiked, wasDisliked) = (liked[v.id] == true) to (disliked[v.id] == true)
                    liked[v.id] = target == VideoRating.LIKE; disliked[v.id] = target == VideoRating.DISLIKE
                    scope.launch { val r = services.actions!!.rate(v.id, target); (r as? ActionResult.Queued)?.let { note = it.message }; (r as? ActionResult.Failed)?.let { liked[v.id] = wasLiked; disliked[v.id] = wasDisliked; note = "Could not rate: ${it.message}" } ?: services.playlistService.noteRating(v, target) }
                }
                Box(Modifier.fillMaxSize().combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                    onLongClick = { if (current) { shortHaptics.perform(com.greenaltambe.vela.ui.player.HapticKind.HEAVY); menu = ShortsMenu.OPTIONS } },
                ) {
                    if (current && host != null) { if (player.status == PlaybackStatus.PLAYING) { host.session.pause(); paused = true } else { host.session.play(); paused = false } }
                }) {
                    if (current && host != null) host.Surface(Modifier.fillMaxSize())
                    // Over the video and only until it has a picture: behind it, it would show beside a Short of another shape.
                    if (!current || host == null || !live || player.hasNoPicture) AsyncImage("https://i.ytimg.com/vi/${v.id}/hq720.jpg", null, Modifier.fillMaxSize().background(ExtraColors.mediaBackground), contentScale = ContentScale.Fit)
                    if (current && (player.status == PlaybackStatus.BUFFERING || !live)) LoadingSpinner(Modifier.align(Alignment.Center).size(40.dp), color = ExtraColors.onMedia)
                    if (current && paused && player.status != PlaybackStatus.PLAYING) Box(
                        Modifier.align(Alignment.Center).size(80.dp).clip(androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape()).background(ExtraColors.mediaScrim.copy(alpha = 0.45f)), contentAlignment = Alignment.Center,
                    ) { Icon(AppIcons.play, "Play", Modifier.size(40.dp), tint = ExtraColors.onMedia) }

                    // Captions, above the caption and the buttons; the rail's width is kept clear.
                    if (current && live && shownCues.isNotEmpty()) com.greenaltambe.vela.ui.player.CaptionOverlay(shownCues, captionStyle, fullscreen = false, bottomInset = 176.dp, modifier = Modifier.matchParentSize().padding(end = 64.dp).testTag("shorts.captions"))
                    // A soft dark gradient up from the bottom edge, so the caption, the counts and the buttons stay readable on a bright picture.
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(240.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, ExtraColors.mediaScrim.copy(alpha = 0.75f)))))
                    // The title and channel, bottom left, clear of the tab bar that floats over the page.
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth(0.72f).padding(start = Spacing.md, bottom = Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Row(
                            Modifier.clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.55f)).clickable { navigator.push(Route.Channel(v.channelId, v.channelName, if (v.channelId.isBlank()) v.id else "")) }.padding(start = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs, end = Spacing.md).testTag("shorts.channel"),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            Avatar(v.channelName, size = 32.dp, url = v.channelAvatarUrl)
                            Text(v.channelName.colorEmoji(), color = ExtraColors.onMedia, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(v.title.colorEmoji(), color = ExtraColors.onMedia, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        formatViews(v.viewCount)?.let { Text(it, color = ExtraColors.onMedia.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall) }
                    }
                    // Down the right edge: like and dislike with their counts, comments, mute, share, open as a normal video.
                    val onMedia = ExtraColors.onMedia
                    Column(Modifier.align(Alignment.BottomEnd).padding(end = Spacing.xs, bottom = Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        ShortsAction(AppIcons.of(IconSlot.LIKE, liked[v.id] == true), "Like", votes?.let { compact(it.likes) }, liked[v.id] == true, onMedia, Modifier.testTag("shorts.like")) { rate(if (liked[v.id] == true) VideoRating.NONE else VideoRating.LIKE) }
                        ShortsAction(AppIcons.of(IconSlot.DISLIKE, disliked[v.id] == true), "Dislike", votes?.let { compact(it.dislikes) }, disliked[v.id] == true, onMedia, Modifier.testTag("shorts.dislike")) { rate(if (disliked[v.id] == true) VideoRating.NONE else VideoRating.DISLIKE) }
                        if (!hideComments) ShortsAction(AppIcons.of(IconSlot.COMMENT, commentsOpen), "Comments", null, commentsOpen, onMedia, Modifier.testTag("shorts.comments")) { descriptionOpen = false; commentsOpen = !commentsOpen }
                        ShortsAction(if (muted) AppIcons.mute else AppIcons.volume, if (muted) "Unmute" else "Mute", null, false, onMedia, Modifier.testTag("shorts.mute")) { host?.session?.toggleMute() }
                        ShortsAction(AppIcons.share, "Share", null, false, onMedia, Modifier.testTag("shorts.share")) { val link = "https://youtu.be/${v.id}"; if (share != null) share(v.title, link) else clipboard.setText(AnnotatedString(link)) }
                        ShortsAction(AppIcons.fullscreen, "Open as a video", null, false, onMedia, Modifier.testTag("shorts.open")) { host?.session?.stop(); navigator.push(Route.Video(v, null, asVideoPage = true)) }
                    }
                    // Progress along the bottom edge: Material's wavy bar.
                    if (current && player.durationMs > 0) androidx.compose.material3.LinearWavyProgressIndicator(
                        progress = { (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) },
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = Spacing.md).testTag("shorts.progress"),
                        trackColor = ExtraColors.onMedia.copy(alpha = 0.3f),
                    )
                }
            }
            // Back, when opened from elsewhere in the app.
            if (start != null) androidx.compose.material3.FilledIconButton(
                onClick = { navigator.back() }, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = ExtraColors.mediaScrim.copy(alpha = 0.55f), contentColor = ExtraColors.onMedia),
                modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start)).padding(Spacing.sm).testTag("shorts.back"),
            ) { Icon(AppIcons.back, "Back") }
            // Options for the Short on screen: description, captions, speed, save... (holding the picture opens the same menu).
            if (open < 0.01f) androidx.compose.material3.FilledIconButton(
                onClick = { menu = ShortsMenu.OPTIONS }, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = ExtraColors.mediaScrim.copy(alpha = 0.55f), contentColor = ExtraColors.onMedia),
                modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End)).padding(Spacing.sm).testTag("shorts.menu"),
            ) { Icon(AppIcons.more, "Options") }
            note?.let { Text(it, Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(top = Spacing.md).clip(CircleShape).background(ExtraColors.mediaScrim.copy(alpha = 0.6f)).padding(horizontal = Spacing.md, vertical = Spacing.xs).testTag("shorts.note"), color = ExtraColors.onMedia, style = MaterialTheme.typography.bodySmall) }
        }
        // The comments take the lower part of the screen; the picture above them shrinks to make room.
        if (open > 0.01f && (comments != null || descriptionFor != null)) Box(Modifier.fillMaxWidth().weight(0.58f * open)) {
            val dv = items.firstOrNull { it.id == descriptionFor }
            if (descriptionFor != null && dv != null) DescriptionPanel(
                VideoAbout(
                    dv.id, dv.title.ifBlank { descriptionInfo?.title.orEmpty() }, descriptionInfo?.description.orEmpty(),
                    listOf(com.greenaltambe.vela.extractor.VideoChannel(
                        descriptionInfo?.channelId?.takeIf { it.isNotBlank() } ?: dv.channelId, descriptionInfo?.channelName?.takeIf { it.isNotBlank() } ?: dv.channelName,
                        dv.channelAvatarUrl ?: descriptionInfo?.channelAvatarUrl, formatCount(descriptionInfo?.subscriberCount)?.let { "$it subscribers" },
                    )),
                    descriptionInfo?.viewCount ?: dv.viewCount, descriptionInfo?.likeCount, descriptionInfo?.uploadDate ?: dv.uploadedAt, descriptionInfo?.tags.orEmpty(),
                ),
                AboutActions(
                    onSeek = { ms -> host?.session?.seekTo(ms) }, onLink = navigator::openYoutubeLink,
                    onChannel = { navigator.push(Route.Channel(it.id, it.name)) }, onTag = { navigator.push(Route.Search(it)) },
                ),
                captions = captionTracks, positionMs = player.positionMs, onDismiss = { descriptionOpen = false }, modifier = Modifier.fillMaxSize(),
            ) else if (comments != null) CommentsPanel(comments, canSort = services.extractor.capabilities.supportsCommentSort, onDismiss = { commentsOpen = false }, modifier = Modifier.fillMaxSize(), onSeek = { seconds -> host?.session?.seekTo(seconds * 1000) })
        }
    }
}

/** One button down the Shorts player's right edge: an expressive toggle icon button on a scrim (it morphs when pressed and fills when chosen), with a [caption] only where there is a number to show. */
@Composable
private fun ShortsAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, caption: String?, on: Boolean, tint: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.FilledIconToggleButton(
            checked = on, onCheckedChange = { onClick() }, modifier = modifier.size(52.dp),
            shapes = androidx.compose.material3.IconButtonDefaults.toggleableShapes(),
            colors = androidx.compose.material3.IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = ExtraColors.mediaScrim.copy(alpha = 0.55f), contentColor = tint,
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer, checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        ) { Icon(icon, description) }
        if (caption != null) Text(caption, color = tint, style = MaterialTheme.typography.labelMedium.copy(shadow = androidx.compose.ui.graphics.Shadow(ExtraColors.mediaBackground.copy(alpha = 0.8f), blurRadius = 6f)), maxLines = 1, softWrap = false)
    }
}

/**
 * A mouse wheel or touchpad moves one Short per gesture, as on YouTube. The pager followed every bit of scrolling, so a light touchpad swipe and
 * its momentum went past several Shorts (owner's report). A notch or a swipe moves one page; more scrolling is ignored until it has stopped for
 * [SCROLL_QUIET_MS]. Touch drags are not scroll events and keep the pager's own handling.
 */
private fun Modifier.oneShortPerScroll(pager: androidx.compose.foundation.pager.PagerState, scope: kotlinx.coroutines.CoroutineScope): Modifier =
    this.pointerInput(pager) {
        var sum = 0f
        var locked = false
        var lastEvent = 0L
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                if (event.type != androidx.compose.ui.input.pointer.PointerEventType.Scroll) continue
                val dy = event.changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
                event.changes.forEach { it.consume() }
                val now = event.changes.firstOrNull()?.uptimeMillis ?: 0L
                if (now - lastEvent > SCROLL_QUIET_MS) { locked = false; sum = 0f }
                lastEvent = now
                if (locked) continue
                sum += dy
                if (kotlin.math.abs(sum) >= SCROLL_STEP) {
                    val to = (pager.settledPage + if (sum > 0) 1 else -1).coerceIn(0, (pager.pageCount - 1).coerceAtLeast(0))
                    locked = true; sum = 0f
                    if (to != pager.settledPage) scope.launch { pager.animateScrollToPage(to) }
                }
            }
        }
    }

/** Scrolling that moves to the next Short: one wheel notch (1.0), or a short touchpad swipe of about the same. */
private const val SCROLL_STEP = 0.9f
/** How long scrolling must stop before another gesture can move again; a touchpad's momentum keeps sending events for longer than this between swipes. */
private const val SCROLL_QUIET_MS = 220L
