@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.EmptyState
import com.greenaltambe.vela.ui.theme.IconSlot
import com.greenaltambe.vela.extractor.chain.AttemptOutcome
import com.greenaltambe.vela.extractor.chain.TierAttempt
import com.greenaltambe.vela.extractor.chain.TierId
import com.greenaltambe.vela.shorts.hiddenShorts
import com.greenaltambe.vela.shorts.ShortsRead
import com.greenaltambe.vela.shorts.ShortsOrigin
import com.greenaltambe.vela.shorts.ShortsFeed
import com.greenaltambe.vela.core.settings.shortsEnabled
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.greenaltambe.vela.ui.platform.PlatformBackHandler
import com.greenaltambe.vela.modules.ryd.compact
import com.greenaltambe.vela.auth.ActionResult
import com.greenaltambe.vela.auth.VideoRating
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.PagedList
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.extractor.videoPagedList
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.ui.components.formatCount
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalShare
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.round
import com.greenaltambe.vela.ui.designsystem.PanelForm
import com.greenaltambe.vela.ui.designsystem.PanelPage
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.designsystem.VelaRoundButton
import com.greenaltambe.vela.ui.layout.LocalPhoneSideways
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.nav.LocalBarCover
import com.greenaltambe.vela.ui.nav.LocalBarInset
import com.greenaltambe.vela.ui.nav.ShortsFrom
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.DarkTheme
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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
    private val services: AppServices, private var first: ShortsChannel? = null,
    /** Play the first channel's Shorts in their own order until they run out, before mixing in other channels (a Short opened from its channel). */
    private val stayOnFirst: Boolean = false,
    /** Shorts already in the list (the one opened and the ones that follow it), never handed out again. */
    alreadyQueued: Set<String> = emptySet(),
    /** Finds the first channel where the listing did not name one (a Short from a link). */
    private var findFirst: (suspend () -> ShortsChannel?)? = null,
    private val seed: () -> List<ShortsChannel>,
) {
    private val seen = alreadyQueued.toMutableSet()
    private var firstDone = false
    private val buffers = HashMap<String, ArrayDeque<VideoSummary>>()
    private val continuations = HashMap<String, String?>()
    private var order: List<ShortsChannel> = emptyList()
    private var cursor = 0

    suspend fun next(count: Int = 8): List<VideoSummary> {
        if (first == null) { val find = findFirst; findFirst = null; first = find?.invoke() }
        val first = first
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
    fromYouTubeRow: Boolean = false, /** The list it was opened from, named where the bottom bar would be. */ from: ShortsFrom? = null,
) {
    val revision by services.settings.revision.collectAsState()
    val region = remember(revision) { services.settings.resolve(com.greenaltambe.vela.core.settings.Settings.contentRegion) }
    val madeFor = "${services.accounts.active.value.id}|$region|${services.isPrivate}"
    // Another account or region is another feed: the page starts afresh, and an answer still on its way for the old one is dropped.
    androidx.compose.runtime.key(madeFor, start?.id) { ShortsPages(services, navigator, modifier, start, following, stayOnChannel, fromYouTubeRow, from, madeFor) }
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
    fromYouTubeRow: Boolean, from: ShortsFrom?, madeFor: String,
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
    // What playback looked up fills the gaps of the listing, for the page, its menus and its description alike.
    val ownLookedUp = remember { androidx.compose.runtime.mutableStateMapOf<String, com.greenaltambe.vela.player.MediaInfo>() }
    val lookedUp = store?.lookedUp ?: ownLookedUp
    fun newFeed(): ShortsFeed {
        val queued = (listOfNotNull(start) + following).map { it.id }.toSet()
        val source = ShortsSource(
            services, start?.takeIf { it.channelId.isNotBlank() }?.let { ShortsChannel(it.channelId, it.channelName, it.channelAvatarUrl) },
            stayOnFirst = stayOnChannel, alreadyQueued = queued,
            findFirst = start?.takeIf { stayOnChannel && it.channelId.isBlank() }?.let { s ->
                suspend {
                    // Playback looks it up already; only where that brings nothing is it asked for here.
                    val known = if (host == null) null else kotlinx.coroutines.withTimeoutOrNull(LOOK_UP_WAIT_MS) { snapshotFlow { lookedUp[s.id]?.takeIf { it.channelId.isNotBlank() } }.filterNotNull().first() }
                    if (known != null) ShortsChannel(known.channelId, known.channelName, known.channelAvatarUrl)
                    else (services.extractor.videoInfo(s.id) as? ExtractorResult.Success)?.value?.takeIf { it.channelId.isNotBlank() }?.let { ShortsChannel(it.channelId, it.channelName, it.channelAvatarUrl) }
                }
            },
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
    // Digital wellbeing: "Hide comments" (or Focus mode hiding them) takes the button away (and closes an open panel).
    val shortsSettingsRevision by services.settings.revision.collectAsState()
    val wellbeingNow by services.wellbeing.now.collectAsState()
    val hideComments = remember(shortsSettingsRevision, wellbeingNow) { services.wellbeing.hideComments() }
    // What the panel shows ([ABOUT] or [COMMENTS]), null while it is closed. One animated fraction makes room for it, and it stays until it has gone.
    var panel by remember { mutableStateOf<String?>(null) }
    var lastPanel by remember { mutableStateOf(ABOUT) }
    panel?.let { lastPanel = it }
    LaunchedEffect(hideComments) { if (hideComments && panel == COMMENTS) panel = null }
    val motion = LocalMotion.current
    val open by androidx.compose.animation.core.animateFloatAsState(if (panel != null) 1f else 0f, VelaMotion.tween(motion), label = "shorts panel")
    // It follows the Short on screen. Each part is fetched when it is first looked at.
    val panelFor = if (panel != null || open > 0f) items.getOrNull(pager.settledPage)?.id else null
    val info by androidx.compose.runtime.produceState<com.greenaltambe.vela.extractor.VideoInfo?>(null, panelFor) { value = null; value = panelFor?.let { (services.extractor.videoInfo(it) as? ExtractorResult.Success)?.value } }
    val commentsFor = panelFor?.takeIf { lastPanel == COMMENTS }
    var comments by remember { mutableStateOf<CommentsController?>(null) }
    LaunchedEffect(commentsFor) { if (commentsFor != null && comments?.videoId != commentsFor) comments = CommentsController(services, scope, commentsFor).also { it.load(false) } }
    /** How many comments there are, known once they were opened. */
    val commentCounts = remember { androidx.compose.runtime.mutableStateMapOf<String, Long>() }
    LaunchedEffect(comments?.videoId, comments?.total) { comments?.let { c -> c.total?.let { commentCounts[c.videoId] = it } } }

    // Remember where we were and what we loaded, for the next visit.
    DisposableEffect(Unit) {
        val me = Any()
        navigator.shortsOnScreen = me
        onDispose {
            if (store != null) { store.madeFor = madeFor; store.shorts = list; store.page = pager.settledPage }
            // Nothing else shows this video: do not leave it playing out of sight. From one Shorts page to another the new one has started its own by now.
            if (navigator.shortsOnScreen === me) { navigator.shortsOnScreen = null; host?.session?.stop() }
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
            if (v == null || (v.title.isNotBlank() && v.channelId.isNotBlank() && v.channelName.isNotBlank()) || !askedAhead.add(v.id)) return@collect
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
    // A tab and the window are named after the Short on screen, not the one the page was opened with.
    val onScreen = items.getOrNull(pager.settledPage)
    androidx.compose.runtime.SideEffect { if (start != null && onScreen != null) navigator.shortShown = Navigator.ShortShown(start.id, onScreen) }
    LaunchedEffect(note) { if (note != null) { kotlinx.coroutines.delay(2500); note = null } }
    // A short that ends starts over.
    LaunchedEffect(player.status) { if (player.status == PlaybackStatus.ENDED) { host?.session?.seekTo(0); host?.session?.play() } }
    val clipboard = LocalClipboardManager.current
    val share = LocalShare.current
    val canRate = services.actions != null && services.accounts.active.value.isSignedIn
    val liked = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    val disliked = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

    // The options menu (three dots, or hold the picture), and captions: once switched on they stay on for the next Short.
    var menuOpen by remember { mutableStateOf(false) }
    var dots by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var menuAnchor by remember { mutableStateOf<androidx.compose.ui.unit.IntRect?>(null) }
    fun toggle() { if (host != null) { if (player.status == PlaybackStatus.PLAYING) { host.session.pause(); paused = true } else { host.session.play(); paused = false } } }
    fun turn(by: Int) { (pager.settledPage + by).takeIf { it in itemsNow.indices }?.let { scope.launch { pager.animateScrollToPage(it) } } }
    // YouTube's Shorts keys: Space or K play and pause, M mutes, Up and Down (or Page Up and Page Down) go to the previous and next Short, Left and
    // Right seek 5 s, J and L 10 s. They work beside an open panel too (Space would press the button clicked last, and close it). While a menu is open they are left alone.
    val shortsKeys by androidx.compose.runtime.rememberUpdatedState { e: androidx.compose.ui.input.key.KeyEvent ->
        val k = androidx.compose.ui.input.key.Key
        val plain = !e.isCtrlPressed && !e.isAltPressed && !e.isMetaPressed && !e.isShiftPressed
        if (!plain || menuOpen) false
        else if (e.key == k.DirectionUp || e.key == k.DirectionDown || e.key == k.PageUp || e.key == k.PageDown || e.key == k.Spacebar || e.key == k.K || e.key == k.M || e.key == k.DirectionLeft || e.key == k.DirectionRight || e.key == k.J || e.key == k.L) {
            // Only the press acts; its release is taken too, so nothing else reacts to half of it.
            if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) when (e.key) {
                k.Spacebar, k.K -> toggle()
                k.M -> host?.session?.toggleMute()
                k.DirectionUp, k.PageUp -> turn(-1)
                k.DirectionDown, k.PageDown -> turn(1)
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
    val captionStyle = remember(shortsSettingsRevision) { com.greenaltambe.vela.core.settings.CaptionStyle.read(services.settings) }
    val captionTracks by (host?.session?.captions ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.greenaltambe.vela.extractor.CaptionTrack>()) }).collectAsState()
    val activeCaption by (host?.session?.activeCaption ?: remember { kotlinx.coroutines.flow.MutableStateFlow<com.greenaltambe.vela.extractor.CaptionTrack?>(null) }).collectAsState()
    LaunchedEffect(captionsOn, captionTracks, activeCaption) { if (captionsOn && activeCaption == null && captionTracks.isNotEmpty()) host?.session?.selectCaption(host.session.defaultCaption()) }
    val fetchText = com.greenaltambe.vela.ui.platform.LocalTextFetcher.current
    val cues by androidx.compose.runtime.produceState(emptyList<com.greenaltambe.vela.library.Cue>(), activeCaption, fetchText) {
        val track = activeCaption
        value = if (track == null || fetchText == null) emptyList() else com.greenaltambe.vela.library.Vtt.load(track.url, fetchText)
    }
    val shownCues = if (cues.isEmpty()) emptyList() else remember(cues, player.positionMs / 100) { com.greenaltambe.vela.library.Vtt.active(cues, player.positionMs) }
    val shortHaptics = com.greenaltambe.vela.ui.player.rememberPlayerHaptics()
    fun rate(v: VideoSummary, target: VideoRating) {
        if (!canRate) { note = if (services.isPrivate) "Rating is not available in incognito" else "Sign in to rate videos"; return }
        val (wasLiked, wasDisliked) = (liked[v.id] == true) to (disliked[v.id] == true)
        liked[v.id] = target == VideoRating.LIKE; disliked[v.id] = target == VideoRating.DISLIKE
        scope.launch { val r = services.actions!!.rate(v.id, target); (r as? ActionResult.Queued)?.let { note = it.message }; (r as? ActionResult.Failed)?.let { liked[v.id] = wasLiked; disliked[v.id] = wasDisliked; note = "Could not rate: ${it.message}" } ?: services.playlistService.noteRating(v, target) }
    }
    val changeSubscription = rememberSubscriptionChange(services)
    var subscriptions by remember { mutableStateOf(0) }
    // Where the line is held, null while it is not. The picture moves along; the sound waits.
    var held by remember { mutableStateOf<Float?>(null) }
    var playedOn by remember { mutableStateOf(false) }
    fun hold(at: Float?) {
        if (host == null) return
        if (at != null && held == null) { playedOn = player.status == PlaybackStatus.PLAYING || !paused; host.session.pause() }
        if (at == null && held != null && playedOn) { host.session.play(); paused = false }
        held = at
    }
    fun seekTo(at: Float) { host?.session?.seekTo((at * player.durationMs).toLong()) }
    LaunchedEffect(host) { snapshotFlow { held }.conflate().collect { at -> if (at != null) { seekTo(at); kotlinx.coroutines.delay(SEEK_EVERY_MS) } } }

    val layout = if (LocalPhoneSideways.current) ShortsLayout.SIDEWAYS else if (LocalWindowSize.current == WindowSizeClass.COMPACT) ShortsLayout.UPRIGHT else ShortsLayout.WIDE
    val pointer = LocalVelaPlatform.current.pointer
    val cover = LocalBarCover.current
    val barInset = LocalBarInset.current
    val way = if (start == null) null else from ?: ShortsFrom("Shorts", ShortsFrom.CHANNEL)
    val next = way?.let { w ->
        val to = pager.settledPage + 1
        val channel = items.firstOrNull()?.channelId
        if (to <= following.size || (stayOnChannel && items.getOrNull(to).let { it == null || it.channelId == channel })) w.next else "more Shorts"
    }
    DisposableEffect(cover) { onDispose { cover.covered = false; cover.room = 0.dp } }
    androidx.compose.runtime.SideEffect { cover.covered = panel != null && layout == ShortsLayout.UPRIGHT }
    PlatformBackHandler(enabled = panel != null) { panel = null }
    if (layout != ShortsLayout.WIDE) com.greenaltambe.vela.ui.platform.DarkBehindStatusBar()

    val page: @Composable () -> Unit = {
        val s = VelaTheme.styles.shorts
        val ground = if (layout == ShortsLayout.WIDE) VelaTheme.surfaces.page else ExtraColors.mediaBackground
        items.getOrNull(pager.settledPage)?.let { v ->
            if (host != null) ShortsMenus(
                services, navigator, host.session, v, menuOpen, menuAnchor, player.speed, onDismiss = { menuOpen = false },
                captionStyle = captionStyle, onCaptionStyle = { it.write(services.settings) }, onCaptionsOn = { captionsOn = it }, onNote = { note = it },
            )
        }
        // A press on the page takes the cursor out of the search field, so that the keys are the Short's again.
        val focus = androidx.compose.ui.platform.LocalFocusManager.current
        val takesCursor = if (!pointer) Modifier else Modifier.pointerInput(focus) {
            awaitPointerEventScope { while (true) if (awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).type == androidx.compose.ui.input.pointer.PointerEventType.Press) focus.clearFocus() }
        }
        BoxWithConstraints(modifier.fillMaxSize().background(ground).then(takesCursor)) {
            val direction = LocalLayoutDirection.current
            val safe = WindowInsets.safeDrawing.asPaddingValues()
            val safeTop = if (com.greenaltambe.vela.ui.LocalStatusBarTaken.current) 0.dp else safe.calculateTopPadding()
            val top = if (layout == ShortsLayout.UPRIGHT) safeTop else 0.dp
            val foot = safe.calculateBottomPadding()
            val rows = VelaTheme.styles.bottomBar
            // As far from the edge of the screen as the floating bar it stands in for.
            val wayFoot = if (foot > 0.dp) foot + rows.gap else rows.margin
            val bar = if (way != null && layout == ShortsLayout.UPRIGHT) wayFoot + s.back + s.margin else barInset
            androidx.compose.runtime.SideEffect { cover.room = if (way != null && layout == ShortsLayout.UPRIGHT) bar else 0.dp }
            val room = maxHeight - top
            val tall = minOf(maxWidth * 16 / 9, room)
            // What the bar covers of the picture on a screen too short for both: the words and the buttons stay above it.
            val covered = if (layout == ShortsLayout.UPRIGHT) (bar - (room - tall)).coerceAtLeast(0.dp).let { if (it > 0.dp) it + BAR_GAP else it } else 0.dp
            val beside = when (layout) { ShortsLayout.UPRIGHT -> 0.dp; ShortsLayout.SIDEWAYS -> VelaTheme.styles.panel.width + s.margin; ShortsLayout.WIDE -> minOf(s.column, maxWidth / 2) }
            val width = maxWidth - beside * open
            val ownSides = (s.round + SIDE_GAP) * 2
            val arrowSides = if (pointer) (s.round + SIDE_GAP + ARROW_EDGE) * 2 else 0.dp
            val byHeight = (maxHeight - barInset - s.margin * 2) * 9 / 16
            // Where the arrows would make the picture beside an open panel smaller, they stand at its left instead, in the room that mirrors the buttons' own.
            val arrowsLeft = maxWidth - beside - ownSides - arrowSides < byHeight
            val sideRoom = ownSides + arrowSides * (if (arrowsLeft) 1f - open else 1f)
            val picture: DpSize = when (layout) {
                ShortsLayout.UPRIGHT -> DpSize(maxWidth, lerp(tall, s.small, open))
                ShortsLayout.SIDEWAYS -> DpSize(minOf(maxHeight * 9 / 16, width), maxHeight)
                ShortsLayout.WIDE -> { val w = minOf(byHeight, width - sideRoom).coerceAtLeast(120.dp); DpSize(w, w * 16 / 9) }
            }
            val cardTop = ((maxHeight - barInset - picture.height) / 2).coerceAtLeast(0.dp)
            Box(Modifier.padding(top = top).width(width).height(if (layout == ShortsLayout.UPRIGHT) lerp(room, s.small, open) else maxHeight)) {
                VerticalPager(pager, Modifier.fillMaxSize().testTag("shorts.pager").oneShortPerScroll(pager, scope), beyondViewportPageCount = 0, userScrollEnabled = held == null) { page ->
                    val v = items[page]
                    if (v.id in hidden) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Hidden by your blocklist or filters", color = if (layout == ShortsLayout.WIDE) MaterialTheme.colorScheme.onSurface else ExtraColors.onMedia, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("shorts.hidden"))
                        }
                        return@VerticalPager
                    }
                    val current = pager.settledPage == page && pager.currentPage == page
                    val live = current && (sessionState as? SessionState.Ready)?.videoId == v.id
                    val failure = (sessionState as? SessionState.Failed)?.takeIf { current && it.videoId == v.id }
                    val votes = remember(rydRevision, v.id) { services.modules.ryd.cached(v.id) }
                    // Everything but the line goes while it is held; on a phone the words and the buttons make way for the panel too.
                    val quiet by androidx.compose.animation.core.animateFloatAsState(if (current && held != null) 0f else 1f, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "shorts words")
                    val wordsShown = quiet * (if (layout == ShortsLayout.WIDE) 1f else 1f - open)
                    val railShown = quiet * (if (layout == ShortsLayout.UPRIGHT) 1f - open else 1f)
                    val words: @Composable (Modifier) -> Unit = { m ->
                        val followed = remember(v.channelId, subscriptions) { v.channelId.isBlank() || services.subscriptions.isSubscribed(v.channelId) }
                        if (wordsShown > 0.01f) ShortsWords(
                            v, onChannel = { navigator.push(Route.Channel(v.channelId, v.channelName, if (v.channelId.isBlank()) v.id else "")) },
                            onSubscribe = if (followed) null else ({ changeSubscription(v.channelId, v.channelName, v.channelAvatarUrl, true) { subscriptions++ } }),
                            onAbout = { panel = ABOUT }, modifier = m.alpha(wordsShown),
                        )
                    }
                    val rail: @Composable (Modifier) -> Unit = { m ->
                        if (railShown > 0.01f) Column(m.alpha(railShown), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (layout == ShortsLayout.WIDE) RAIL_GAP else s.railGap)) {
                            val up = liked[v.id] == true
                            val down = disliked[v.id] == true
                            ShortsAction(layout, AppIcons.of(IconSlot.LIKE, up), "Like", votes?.let { compact(it.likes) }, up, "shorts.like") { rate(v, if (up) VideoRating.NONE else VideoRating.LIKE) }
                            ShortsAction(layout, AppIcons.of(IconSlot.DISLIKE, down), "Dislike", votes?.let { compact(it.dislikes) }, down, "shorts.dislike") { rate(v, if (down) VideoRating.NONE else VideoRating.DISLIKE) }
                            if (!hideComments) ShortsAction(layout, AppIcons.of(IconSlot.COMMENT, panel == COMMENTS), "Comments", commentCounts[v.id]?.let { formatCount(it) }, panel == COMMENTS, "shorts.comments") { panel = if (panel == COMMENTS) null else COMMENTS }
                            ShortsAction(layout, AppIcons.share, "Share", null, false, "shorts.share") { val link = "https://youtu.be/${v.id}"; if (share != null) share(v.title, link) else { clipboard.setText(AnnotatedString(link)); note = "Link copied" } }
                            ShortsAction(layout, AppIcons.more, "Options", null, menuOpen, "shorts.menu", Modifier.onGloballyPositioned { if (current) dots = it }) {
                                menuAnchor = dots?.takeIf { it.isAttached }?.let { androidx.compose.ui.unit.IntRect(it.positionInWindow().round(), it.size) }; menuOpen = true
                            }
                        }
                    }
                    val hover = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val over by hover.collectIsHoveredAsState()
                    Box(Modifier.fillMaxSize()) {
                        val place = when (layout) { ShortsLayout.UPRIGHT -> Modifier.align(Alignment.TopCenter); ShortsLayout.SIDEWAYS -> Modifier.align(Alignment.Center); ShortsLayout.WIDE -> Modifier.align(Alignment.TopCenter).padding(top = cardTop) }
                        val corner = when (layout) { ShortsLayout.UPRIGHT -> if (tall < room || open > 0f) s.corner else 0.dp; ShortsLayout.SIDEWAYS -> 0.dp; ShortsLayout.WIDE -> s.cardCorner }
                        Box(place.size(picture).hoverable(hover, pointer).cornersIn(ground, corner, top = layout == ShortsLayout.WIDE).background(ExtraColors.mediaBackground).combinedClickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onLongClickLabel = "Options",
                            onLongClick = { if (current) { shortHaptics.perform(com.greenaltambe.vela.ui.player.HapticKind.HEAVY); menuAnchor = null; menuOpen = true } },
                        ) { if (current && failure == null) toggle() }) {
                            if (current && host != null) host.Surface(Modifier.fillMaxSize())
                            // Over the video and only until it has a picture: behind it, it would show beside a Short of another shape.
                            if (!current || host == null || !live || player.hasNoPicture) AsyncImage("https://i.ytimg.com/vi/${v.id}/hq720.jpg", null, Modifier.fillMaxSize().background(ExtraColors.mediaBackground), contentScale = ContentScale.Fit)
                            // Captions, above the words; the buttons' width is kept clear.
                            if (current && live && held == null && shownCues.isNotEmpty()) com.greenaltambe.vela.ui.player.CaptionOverlay(
                                shownCues, captionStyle, fullscreen = false, bottomInset = if (layout == ShortsLayout.SIDEWAYS || open > 0.5f) s.wordsFoot else s.wordsFoot + covered + CAPTIONS_ABOVE,
                                modifier = Modifier.matchParentSize().padding(end = if (layout == ShortsLayout.UPRIGHT && open < 0.5f) s.railRoom else 0.dp).testTag("shorts.captions"),
                            )
                            if (layout != ShortsLayout.SIDEWAYS || held != null) ShortsShade(s.shade + covered, Modifier.align(Alignment.BottomCenter).alpha(if (held != null) 1f else wordsShown))
                            if (failure != null) {
                                Box(Modifier.matchParentSize().background(ExtraColors.mediaScrim.copy(alpha = 0.7f)))
                                if (open < 0.5f || layout != ShortsLayout.UPRIGHT) ShortsFailed(failure.message, if (pointer) "Press the down arrow for the next one." else "Swipe up for the next one.", { host?.session?.start(v.id, v, awaitInfo = false) }, Modifier.align(Alignment.Center).padding(bottom = covered))
                            } else if (current && held == null && (player.status == PlaybackStatus.BUFFERING || !live)) LoadingSpinner(Modifier.align(Alignment.Center).size(40.dp), color = ExtraColors.onMedia)
                            else if (current && held == null && paused && player.status != PlaybackStatus.PLAYING) ShortsPlayDisc({ toggle() }, Modifier.align(Alignment.Center))
                            if (layout == ShortsLayout.UPRIGHT) {
                                words(Modifier.align(Alignment.BottomStart).padding(start = s.edge, end = s.railRoom, bottom = s.wordsFoot + covered))
                                rail(Modifier.align(Alignment.BottomEnd).padding(end = s.railEdge, bottom = s.railFoot + covered))
                            }
                            if (layout == ShortsLayout.WIDE) {
                                words(Modifier.align(Alignment.BottomStart).padding(start = s.edge, end = s.edge, bottom = s.heldFoot))
                                if (pointer && current && host != null) ShortsHoverControls(host.session, over && held == null, player.status == PlaybackStatus.PLAYING, { toggle() }, Modifier.align(Alignment.TopCenter))
                            }
                            if (current && live && failure == null && player.durationMs > 0 && (open < 0.01f || layout != ShortsLayout.UPRIGHT)) {
                                held?.let { ShortsTime(it, player.durationMs, Modifier.align(Alignment.BottomCenter).padding(bottom = s.heldFoot * 2 + covered)) }
                                ShortsLine((player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f), held, { hold(it) }, { seekTo(it) }, { toggle() }, Modifier.align(Alignment.BottomCenter).padding(bottom = covered))
                            }
                        }
                        if (layout == ShortsLayout.SIDEWAYS) {
                            val free = (width - picture.width) / 2
                            val from = maxOf(s.sideEdge, safe.calculateStartPadding(direction) + s.margin)
                            words(Modifier.align(Alignment.BottomStart).padding(start = from, bottom = s.small / 12 + foot).width(minOf(SIDE_WORDS, (free - from - SIDE_GAP).coerceAtLeast(0.dp))))
                            rail(Modifier.align(Alignment.BottomEnd).padding(end = if (open > 0f) SIDE_GAP else maxOf(SIDE_GAP * 2, safe.calculateEndPadding(direction)), bottom = SIDE_GAP + foot))
                        }
                        if (layout == ShortsLayout.WIDE) Box(
                            Modifier.align(Alignment.TopCenter).padding(top = cardTop).offset(x = (picture.width + s.button.width) / 2 + SIDE_GAP / 2).height(picture.height).width(s.button.width),
                            contentAlignment = Alignment.BottomCenter,
                        ) { rail(Modifier) }
                    }
                }
            }
            // They stay while a panel is open: beside the panel, or (faded over, half way) at the left of the picture.
            val crossed = arrowsLeft && open >= 0.5f
            if (layout == ShortsLayout.WIDE && pointer) Column(
                (if (crossed) Modifier.align(Alignment.CenterStart).offset(x = ((width - picture.width) / 2 - SIDE_GAP - s.round).coerceAtLeast(0.dp))
                else Modifier.align(Alignment.CenterEnd).padding(end = ARROW_EDGE + (if (arrowsLeft) 0.dp else beside * open)))
                    .alpha(if (arrowsLeft) kotlin.math.abs(1f - 2f * open) else 1f),
                verticalArrangement = Arrangement.spacedBy(SIDE_GAP),
            ) {
                VelaRoundButton(AppIcons.chevronUp, "Previous Short", { turn(-1) }, Modifier.testTag("shorts.previous"), enabled = pager.settledPage > 0)
                VelaRoundButton(AppIcons.chevronDown, "Next Short", { turn(1) }, Modifier.testTag("shorts.nextShort"), enabled = pager.settledPage < items.lastIndex)
            }
            if (way != null) {
                val gone = if (layout == ShortsLayout.UPRIGHT) 1f - open else 1f
                if (layout == ShortsLayout.UPRIGHT) { if (gone > 0.01f) ShortsWayBack(way, next, { navigator.back() }, Modifier.align(Alignment.BottomStart).alpha(gone).fillMaxWidth().padding(start = s.margin, end = s.margin, bottom = wayFoot)) }
                else ShortsWayBack(
                    way, next.takeIf { layout == ShortsLayout.WIDE }, { navigator.back() },
                    Modifier.align(Alignment.TopStart).padding(start = maxOf(ARROW_EDGE, safe.calculateStartPadding(direction)), top = s.margin + (if (layout == ShortsLayout.SIDEWAYS) safeTop else 0.dp))
                        .width(((width - picture.width) / 2 - ARROW_EDGE - SIDE_GAP - (if (layout == ShortsLayout.SIDEWAYS) safe.calculateStartPadding(direction) else 0.dp)).coerceAtLeast(s.round)),
                    size = s.round, floating = false, color = if (layout == ShortsLayout.WIDE) MaterialTheme.colorScheme.onSurface else ExtraColors.onMedia,
                )
            }
            if (open > 0.01f) {
                val v = items.getOrNull(pager.settledPage)
                val m = VelaTheme.styles.panel.margin
                val box = when (layout) {
                    ShortsLayout.UPRIGHT -> Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((room - s.small - foot).coerceAtLeast(s.small)).padding(m).graphicsLayer { translationY = (1f - open) * size.height }
                    ShortsLayout.SIDEWAYS -> Modifier.align(Alignment.CenterEnd).width(beside).fillMaxHeight().padding(top = m + safeTop, bottom = m + foot, end = s.margin).graphicsLayer { translationX = (1f - open) * size.width }
                    ShortsLayout.WIDE -> Modifier.align(Alignment.CenterEnd).width(beside).fillMaxHeight().graphicsLayer { translationX = (1f - open) * size.width }
                }
                val line = VelaTheme.surfaces.cardOutline
                if (v != null) ShortsPanel(
                    services, navigator, host?.session, v, info?.takeIf { it.id == v.id }, comments?.takeIf { it.videoId == v.id }, hideComments, lastPanel, { panel = it }, { panel = null }, captionTracks, player.positionMs,
                    when (layout) { ShortsLayout.UPRIGHT -> PanelForm.FLOATING; ShortsLayout.SIDEWAYS -> PanelForm.CARD; ShortsLayout.WIDE -> PanelForm.COLUMN },
                    if (layout == ShortsLayout.WIDE) box.drawBehind { drawLine(line, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(0f, size.height), 1.dp.toPx()) }.padding(top = s.margin / 2) else box,
                )
            }
            note?.let {
                Text(
                    it, Modifier.align(Alignment.TopCenter).padding(top = safeTop + Spacing.md).clip(VelaTheme.styles.button.shape).background(ExtraColors.mediaScrim.copy(alpha = 0.7f)).padding(horizontal = Spacing.md, vertical = Spacing.sm).testTag("shorts.note"),
                    color = ExtraColors.onMedia, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    if (layout == ShortsLayout.WIDE) page() else DarkTheme(page)
}

private const val ABOUT = "about"
private const val COMMENTS = "comments"
/** How long the channel of a Short from a link is waited for before it is asked for a second time. */
private const val LOOK_UP_WAIT_MS = 8_000L
/** How often the picture follows the held line. */
private const val SEEK_EVERY_MS = 120L
/** The words and the gap over them, which captions stay above. */
private val CAPTIONS_ABOVE = 112.dp
private val RAIL_GAP = 10.dp
/** Between the picture and what stands beside it. */
private val SIDE_GAP = 12.dp
/** Between the line at the foot and a bar that lies over the picture. */
private val BAR_GAP = 8.dp
private val ARROW_EDGE = 24.dp
private val SIDE_WORDS = 210.dp

/** With a mouse over the picture: pause, and the sound with its slider. */
@Composable
private fun ShortsHoverControls(session: com.greenaltambe.vela.player.PlaybackSession, shown: Boolean, playing: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val muted by session.muted.collectAsState()
    val volume by session.volume.collectAsState()
    val p = VelaTheme.styles.player
    androidx.compose.animation.AnimatedVisibility(shown, modifier, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
        Box {
            ShortsShade(SHADE_TOP, top = true)
            Row(Modifier.padding(VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                com.greenaltambe.vela.ui.player.PlayerIconButton(onToggle, Modifier.testTag("shorts.pause"), size = VelaTheme.styles.shorts.round) { com.greenaltambe.vela.ui.player.SwapIcon(if (playing) AppIcons.pause else AppIcons.play, if (playing) "Pause" else "Play", ExtraColors.onMedia, Modifier.size(VelaTheme.styles.shorts.smallIcon)) }
                com.greenaltambe.vela.ui.player.PlayerIconButton({ session.toggleMute() }, Modifier.testTag("shorts.mute"), size = VelaTheme.styles.shorts.round) { com.greenaltambe.vela.ui.player.SwapIcon(if (muted) AppIcons.mute else AppIcons.volume, if (muted) "Unmute" else "Mute", ExtraColors.onMedia, Modifier.size(VelaTheme.styles.shorts.smallIcon)) }
                com.greenaltambe.vela.ui.components.Scrubber(
                    value = if (muted) 0f else volume, onPreview = {}, onCommit = { session.setVolume(it) }, modifier = Modifier.width(p.volume + 20.dp), description = "Volume", trackColor = ExtraColors.onMedia.copy(alpha = 0.35f),
                    fill = listOf(ExtraColors.onMedia, ExtraColors.onMedia), preview = false, style = com.greenaltambe.vela.core.settings.ProgressStyle.LINE, lockGestures = false, target = p.button,
                )
            }
        }
    }
}

private val SHADE_TOP = 96.dp

/** What a Short is about and its comments, in one panel, as on the video page. */
@Composable
private fun ShortsPanel(
    services: AppServices, navigator: Navigator, session: com.greenaltambe.vela.player.PlaybackSession?, video: VideoSummary, info: com.greenaltambe.vela.extractor.VideoInfo?, comments: CommentsController?, hideComments: Boolean,
    shown: String, onShow: (String) -> Unit, onClose: () -> Unit, captions: List<com.greenaltambe.vela.extractor.CaptionTrack>, positionMs: Long, form: PanelForm, modifier: Modifier,
) {
    var transcript by remember(video.id) { mutableStateOf(false) }
    val thread = if (shown == COMMENTS) comments?.let { repliesPage(it.replies) } else null
    val sub = if (shown == ABOUT && transcript) PanelPage("Transcript") { transcript = false } else thread
    PlatformBackHandler(sub != null) { sub?.onBack?.invoke() }
    val about = VideoAbout(
        video.id, video.title.ifBlank { info?.title.orEmpty() }, info?.description.orEmpty(),
        listOf(com.greenaltambe.vela.extractor.VideoChannel(
            info?.channelId?.takeIf { it.isNotBlank() } ?: video.channelId, info?.channelName?.takeIf { it.isNotBlank() } ?: video.channelName,
            video.channelAvatarUrl ?: info?.channelAvatarUrl, formatCount(info?.subscriberCount)?.let { "$it subscribers" },
        )),
        info?.viewCount ?: video.viewCount, info?.likeCount, info?.uploadDate ?: video.uploadedAt, info?.tags.orEmpty(),
    )
    val actions = AboutActions(
        onSeek = { ms -> session?.seekTo(ms) }, onLink = navigator::openYoutubeLink, onChannel = { navigator.push(Route.Channel(it.id, it.name, if (it.id.isBlank()) video.id else "")) },
        onTag = { navigator.push(Route.Search(it)) }, onTranscript = if (captions.isEmpty()) null else ({ transcript = true }),
    )
    VelaPanel(
        listOfNotNull(PanelPart(ABOUT, "About"), if (hideComments) null else PanelPart(COMMENTS, "Comments")), if (hideComments) ABOUT else shown, onShow, modifier, form, onClose, sub, tag = "shorts.panel",
    ) { part, page, padding ->
        when {
            part == ABOUT && page != null -> TranscriptPart(captions, positionMs, actions.onSeek, padding)
            part == ABOUT -> AboutPart(about, actions, padding)
            comments != null -> CommentsPart(
                comments.comments, comments.state, hasMore = comments.next != null, loadingMore = comments.loading, canSort = services.extractor.capabilities.supportsCommentSort, sort = comments.sort, onSort = comments::select,
                replies = comments.replies, onLoadMore = { comments.load(true) }, padding = padding, inThread = page != null, onSeek = { seconds -> session?.seekTo(seconds * 1000) },
                creatorName = about.channels[0].name, creatorAvatarUrl = about.channels[0].avatarUrl, sortNote = comments.note, loadMoreFailed = comments.moreFailed,
            )
        }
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
