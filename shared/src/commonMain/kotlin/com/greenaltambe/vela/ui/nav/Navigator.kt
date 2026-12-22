package com.greenaltambe.vela.ui.nav

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.greenaltambe.vela.extractor.VideoSummary

/** Every place the app can show. Top-level destinations are the four in the bottom bar / side rail. */
sealed interface Route {
    data object Home : Route
    data object Shorts : Route
    data object Subscriptions : Route
    data object Library : Route
    data object Explore : Route
    data object Settings : Route
    /** [edit]: the typing view (field, suggestions, recent searches) with [query] already in the field, opened from the top bar's search pill on a results page. */
    data class Search(val query: String = "", val edit: Boolean = false) : Route
    /** [asVideoPage]: show a Short on the ordinary video page too (the Shorts player's "Open"), instead of in the Shorts player. */
    data class Video(val video: VideoSummary, val startSeconds: Long? = null, val asVideoPage: Boolean = false) : Route
    /**
     * A Short opened from a card elsewhere: the Shorts player, starting on it.
     *
     * [following]: the Shorts that come after [video] in the list it was opened from (a channel's Shorts tab, a row), played in that order next.
     * [stayOnChannel]: after those, carry on with the rest of the same channel's Shorts before mixing in other channels.
     * [from]: the list it was opened from, named in the place of the bottom bar.
     */
    data class ShortsPlayer(val video: VideoSummary, val following: List<VideoSummary> = emptyList(), val stayOnChannel: Boolean = false, val fromYouTubeRow: Boolean = false, val from: ShortsFrom? = null) : Route
    /** [viaVideoId]: when the id is not known (a listing that carries none), the channel is found from this video once the page is open, behind a loader. */
    /** A YouTube playlist from a channel's Playlists tab (not one of the app's own, which are [Playlist]). */
    data class ChannelPlaylist(val id: String, val title: String) : Route
    data class Channel(val id: String, val name: String, val viaVideoId: String = "") : Route
    /** A channel known only by the name in its address: looked up, then replaced by its [Channel] page. */
    data class ChannelLink(val path: String, val url: String) : Route
    data class Playlist(val id: Long) : Route
    data object History : Route
    data object Notifications : Route
    /** The whole list of one Home shelf ([shelfId] is a `HomeShelf` name), opened from its "See all". */
    data class HomeShelf(val shelfId: String) : Route
    data object ManageSubscriptions : Route
    data object Diagnostics : Route
    data object Accounts : Route
    data object AccountActivity : Route
    data object Health : Route
    data object Backup : Route
    data object Sync : Route
    data object DownloadRules : Route
    data object Blocklist : Route
    /** Watch statistics (Digital wellbeing): time per day and week, late nights, top channels, from this device's history. */
    data object WatchStats : Route
    data object Downloads : Route
    data object Customize : Route
    data class SettingsPage(val pageId: String, val highlight: String? = null) : Route
    data class CustomizePage(val page: String) : Route
}

/** Where a Short was opened from: the list's [name], and what the Shorts after it are, as in "Next: the rest of the row". */
data class ShortsFrom(val name: String, val next: String) {
    companion object {
        const val CHANNEL = "more from this channel"
        const val RESULTS = "the other results"
        const val ROW = "the rest of the row"
        const val LIST = "more from this list"
    }
}

/** The part of the stack that top-level destination [route] belongs to. */
fun Route.topLevel(): Route = when (this) {
    Route.Home, is Route.Video, is Route.ShortsPlayer, is Route.Search, is Route.Channel, is Route.ChannelLink, is Route.ChannelPlaylist, is Route.HomeShelf, Route.Notifications -> Route.Home
    Route.Shorts -> Route.Shorts
    Route.Explore -> Route.Explore
    Route.Subscriptions, Route.ManageSubscriptions -> Route.Subscriptions
    Route.Library, is Route.Playlist, Route.History, Route.Downloads, Route.DownloadRules -> Route.Library
    Route.Settings, Route.Blocklist, Route.WatchStats, Route.Diagnostics, Route.Accounts, Route.AccountActivity, Route.Health, Route.Backup, Route.Sync, Route.Customize, is Route.CustomizePage, is Route.SettingsPage -> Route.Settings
}

/** What the last navigation did, so the shell can animate it: tabs crossfade and slide a little, pushes slide in, pops slide out. */
enum class NavAction { TAB, PUSH, POP, REPLACE }

/** A back stack plus the "what is playing" state the docked mini player needs. */
@Stable
class Navigator(start: Route = Route.Home) {
    private val stack = mutableStateListOf(start)

    /** An open asked for before the sheet existed (before the first composition: a link at start-up): it opens as soon as the sheet is attached. */
    private var pendingOpen: Pair<VideoSummary, Long?>? = null
    /** The page was asked for and left again before the sheet existed: the video goes to the mini player, idle. */
    private var pendingMini: VideoSummary? = null
    /** Whether the video page was open when this page stack's app was last taken off screen (a desktop tab switched away from): it comes back the same. */
    var sheetWasExpanded: Boolean = false
    // What a tab's pages loaded. They live here, with the page stack, not in the shell: a desktop tab that is switched away from drops its
    // shell, and coming back must not fetch the related videos, results or channel again.
    val videoPageCache = com.greenaltambe.vela.ui.screens.VideoPageCache()
    val shortsFeed = com.greenaltambe.vela.ui.screens.ShortsFeedStore()
    val exploreStore = com.greenaltambe.vela.ui.screens.ExploreStore()
    val subscriptionsStore = com.greenaltambe.vela.ui.screens.SubscriptionsStore()
    val channelStore = com.greenaltambe.vela.ui.screens.ChannelStore()
    val playlistStore = com.greenaltambe.vela.ui.screens.PlaylistStore()
    val searchStore = com.greenaltambe.vela.ui.screens.SearchStore()

    /** The shell's keyboard shortcuts. The desktop window hands it the keys nothing in the page took (focus can be nowhere: the player's controls fade away with the control that had it). */
    var keyHandler: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null

    /** A page's own keys (the Shorts player's), tried before the shell's while that page shows. The page sets it and clears it when it leaves. */
    var pageKeys: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null

    /** Bumped by Ctrl+R on a page that has no refresh of its own: the page is built again and refetches (see [refreshPage]). */
    var pageRefresh by mutableIntStateOf(0)
        private set
    fun refreshPage() { videoPageCache.clear(); searchStore.clear(); channelStore.clear(); playlistStore.clear(); pageRefresh++ }

    /** Throws away everything the pages loaded, so each is built and fetched again (incognito turned on or off). */
    fun forgetPages() { shortsFeed.clear(); exploreStore.clear(); subscriptionsStore.clear(); playlistStore.fill = null; refreshPage() }

    /** Set while the app-wide incognito was on for this page stack: what it visited then must not be reachable afterwards. */
    var touchedIncognito = false

    /**
     * Incognito is going off: the video, the queue and every page visited meanwhile go, and Home shows. Without this, Back onto an old search page would
     * run the search again in the open and record it. A stack incognito never touched is left alone.
     */
    fun leaveIncognito() {
        if (!touchedIncognito) return
        pendingOpen = null; pendingMini = null
        playerSheetState?.discard()
        clearNowPlaying()
        sheetWasExpanded = false; repeatOne = false; expandDrive = -1f; growFromMini = false; shrinkToMini = false
        lastAction = NavAction.TAB
        stack.clear(); stack.add(home)
        forgetPages()
        touchedIncognito = false
    }
    var playerSheetState: com.greenaltambe.vela.ui.player.PlayerSheetState? = null
        set(value) {
            field = value
            val pending = pendingOpen
            if (value != null && pending != null) { pendingOpen = null; value.open(pending.first, pending.second) }
            else if (value != null) pendingMini?.let { pendingMini = null; value.restore(it) }
        }
    private fun openInSheet(video: VideoSummary, start: Long?) {
        val sheet = playerSheetState
        if (sheet != null) sheet.open(video, start) else pendingOpen = video to start
    }

    /** Set when the video page opens from the mini player: the page then grows out of the mini player's picture (read once by the page). */
    var growFromMini = false
    /** Set when the video page is minimized back into the mini player, so the layer exit transition does not animate. */
    var shrinkToMini by mutableStateOf(false)
    /** Where the mini player's picture last was (window coordinates): the page's picture grows from and shrinks back to it. */
    var miniPicture by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    /** While a finger drags the mini player up: how far the page has grown out of it (0..1); -1 when nobody is dragging. The page follows it. */
    var expandDrive by mutableFloatStateOf(-1f)
        private set

    /** The mini player is being dragged up to [progress] (0..1): the first call opens the page in its pulled-down state, the next ones grow it. */
    fun driveExpand(progress: Float) {
        playerSheetState?.let {
            it.expand()
            return
        }
        if (expandDrive < 0f) {
            val playing = nowPlaying ?: return
            if (current is Route.Video) return
            growFromMini = true; expandDrive = progress; push(Route.Video(playing))
        } else expandDrive = progress
    }

    /** The drag ended: [open] keeps the page, otherwise it goes back to the mini player. */
    fun finishExpand(open: Boolean) {
        if (expandDrive < 0f) return
        expandDrive = -1f
        if (!open) back()
    }
    var lastAction: NavAction by mutableStateOf(NavAction.TAB)
        private set

    val current: Route get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    /**
     * The screen the app shows UNDER the video page: [current] itself, or, while the video page is on top, the route beneath it. The shell keeps this
     * screen composed the whole time, so closing the video reveals it as it was instead of rebuilding it.
     */
    /** Whether the screen under the video page has somewhere to go Back to (its own top bar shows Back or the app mark). */
    val baseCanGoBack: Boolean get() = if (current is Route.Video) stack.dropLast(1).size > 1 else canGoBack

    val baseRoute: Route get() = if (current is Route.Video) stack.dropLast(1).lastOrNull { it !is Route.Video } ?: home else current

    private var nowPlayingState: VideoSummary? by mutableStateOf(null)

    /** The video the player is on (the mini player shows it when [current] is not its page). Another video that did not start by itself starts the count of [inARow] again. */
    var nowPlaying: VideoSummary?
        get() = nowPlayingState
        internal set(v) {
            if (v?.id != nowPlayingState?.id) { if (!advancingByItself) inARow = 1; heldBack = null }
            nowPlayingState = v
        }

    /** What "Stop after videos in a row" held back: how many had played, and what would have played next. */
    class HeldBack(val inARow: Int, internal val play: () -> Unit)

    /** Videos that played back to back by themselves (the queue, autoplay), counting the one the viewer chose as 1 (W7 in docs/GUIDE.md). */
    var inARow: Int = 1
        private set
    private var advancingByItself = false

    /** Set when the limit held the next video back; the shell asks whether to go on. */
    var heldBack: HeldBack? by mutableStateOf(null)
        private set

    /**
     * A video ended and [step] would start the next one by itself. With [limit] videos in a row already played (0 = no limit) nothing starts:
     * [heldBack] keeps [step] for the question instead. Returns whether [step] ran and started a video.
     */
    fun advanceByItself(limit: Int, step: () -> Boolean): Boolean {
        if (limit > 0 && inARow >= limit) { heldBack = HeldBack(inARow, { step() }); return false }
        advancingByItself = true
        return try { step().also { if (it) inARow++ } } finally { advancingByItself = false }
    }

    /** The viewer chose to go on: the held-back video plays, and as their own choice it starts a new count. */
    fun playHeldBack() { val h = heldBack ?: return; heldBack = null; h.play() }

    /** The viewer chose to stop here. */
    fun dropHeldBack() { heldBack = null }

    fun setNowPlayingDirect(v: VideoSummary) {
        remember(v)
        nowPlaying = v
    }

    /** Videos queued after [nowPlaying], from "play all". */
    var queue: List<VideoSummary> by mutableStateOf(emptyList())
        private set

    /** Videos played before [nowPlaying], most recent last, for the player's Previous button. */
    var played: List<VideoSummary> by mutableStateOf(emptyList())
        private set

    /** Play this video again when it ends (the player's "Repeat" switch). It belongs to the video it was set on: another video starts without it. */
    var repeatOne: Boolean by mutableStateOf(false)
    /** The video page of a desktop window without its right column, so that the picture is as large as the window allows. Stays on from one video to the next. */
    var wideVideo: Boolean by mutableStateOf(false)

    private fun remember(next: VideoSummary) {
        val now = nowPlaying
        if (now != null && now.id != next.id) { played = (played + now).takeLast(30); repeatOne = false }
    }

    /** Swaps the current screen for [route] (a search view re-searching), so Back does not step through every query. */
    fun replace(route: Route) {
        if (route == Route.Home && homeHidden) return replace(home)
        if (route is Route.Video) {
            remember(route.video)
            nowPlaying = route.video
            openInSheet(route.video, route.startSeconds)
            return
        }
        lastAction = NavAction.REPLACE
        stack[stack.lastIndex] = route
    }

    /** Set by the shell from the Shorts setting: while true, a Short that would open on the video page opens in the Shorts player instead. */
    var shortsInPlayer: Boolean = false

    fun push(route: Route) {
        if (route == Route.Home && homeHidden) return push(home)
        if (route is Route.Video && route.video.isShort && shortsInPlayer && !route.asVideoPage) return push(Route.ShortsPlayer(route.video, stayOnChannel = true))
        if (route is Route.Video) {
            remember(route.video)
            nowPlaying = route.video
            openInSheet(route.video, route.startSeconds)
            return
        }
        // The page asked for is already the one underneath: opening it means closing the video page that covers it (not a second copy of the page).
        playerSheetState?.let { sheet ->
            if (sheet.isExpanded || sheet.progress > 0.5f) {
                sheet.collapse()
            }
        }
        val c = current
        if (route == c || (route is Route.Channel && c is Route.Channel && route.id.isNotBlank() && route.id == c.id)) return
        lastAction = NavAction.PUSH
        stack.add(route)
    }

    /** Opens [video] from a [list]. A Short goes on with the list's other Shorts, in its order; anything else opens its page. */
    fun openFrom(list: List<VideoSummary>, video: VideoSummary, from: ShortsFrom) {
        if (!video.isShort || !shortsInPlayer) return push(Route.Video(video))
        push(Route.ShortsPlayer(video, following = list.dropWhile { it.id != video.id }.drop(1).filter { it.isShort }, from = from))
    }

    /** Counts taps on the tab that is already open: the list on screen scrolls back to its top. */
    var tabReselected by mutableIntStateOf(0)
        private set

    /**
     * Set by the shell from the settings. While Home is hidden nothing leads to it: it is replaced where it already is in this stack (the page the app
     * opened on), and whatever asks for it later gets [home].
     */
    var homeHidden: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (!value || Route.Home !in stack) return
            val next = stack.map { it.allowed() }
            lastAction = NavAction.TAB
            stack.clear()
            for (r in next) if (stack.lastOrNull() != r) stack.add(r)
        }

    /** The page the app opens on and returns to: Home, or Subscriptions while Home is hidden. */
    val home: Route get() = if (homeHidden) Route.Subscriptions else Route.Home

    private fun Route.allowed(): Route = if (this == Route.Home) home else this

    /** Switches tab: the stack becomes just that destination. Choosing the tab you are on is a request to go back to its top. */
    fun selectTab(requested: Route) {
        val route = requested.allowed()
        // The video page covers the page: choosing the page that is already open underneath only minimises the video (no scroll to top then).
        var minimised = false
        playerSheetState?.let { sheet ->
            if (sheet.isExpanded || sheet.progress > 0.5f) {
                sheet.collapse(); minimised = true
            }
        }
        if (stack.size == 1 && current == route) { if (!minimised) tabReselected++; return }
        lastAction = NavAction.TAB
        stack.clear()
        stack.add(route)
    }

    /** The pages to come back to after the system ended the app (see [PagesSnapshot]); null when nothing may be kept, as with pages visited in incognito. */
    fun savePages(): String? = if (touchedIncognito) null else PagesSnapshot.encode(stack)

    /** Puts back what [savePages] gave, on a page stack nobody has used yet. */
    fun restorePages(saved: String) {
        val pages = PagesSnapshot.decode(saved).map { it.allowed() }
        if (pages.isEmpty() || stack.size > 1 || nowPlaying != null) return
        lastAction = NavAction.TAB
        stack.clear()
        for (r in pages) if (stack.lastOrNull() != r) stack.add(r)
    }

    /** Pops one screen; false if already at the root of a tab (the platform may then leave the app). */
    fun back(): Boolean {
        pendingOpen?.let { pendingOpen = null; pendingMini = it.first; return true }
        if (stack.size <= 1) return false
        lastAction = NavAction.POP
        stack.removeAt(stack.lastIndex)
        return true
    }

    /** Replaces the current video page with another (related videos, queue advance) so Back does not walk through them all. */
    fun replaceWithVideo(video: VideoSummary, startSeconds: Long? = null) {
        remember(video)
        nowPlaying = video
        openInSheet(video, startSeconds)
    }

    /** Which queue this is: it changes when another list is played or the queue is thrown away. */
    private var queueNumber = 0

    /** Plays [videos] one after another. Returns the number of the queue it made ([extendQueue]), or null when there is nothing to play. */
    fun playAll(videos: List<VideoSummary>): Int? {
        val first = videos.firstOrNull() ?: return null
        queue = videos.drop(1)
        replaceWithVideo(first)
        return ++queueNumber
    }

    fun isQueue(number: Int): Boolean = number == queueNumber

    /** Puts more of the same list at the end of queue [number]; false when that queue is gone (another list was played, or it was cleared). */
    fun extendQueue(number: Int, videos: List<VideoSummary>): Boolean {
        if (!isQueue(number)) return false
        val here = queue.mapTo(HashSet()) { it.id }
        nowPlaying?.let { here += it.id }
        val more = videos.filter { here.add(it.id) }
        if (more.isNotEmpty()) queue = queue + more
        return true
    }

    /** What [addToQueue] / [playNextUp] did: queued behind the current video, started at once (nothing was playing), or refused (it is the one playing). */
    enum class QueueResult { QUEUED, STARTED, ALREADY_PLAYING }

    /** Adds [video] to the end of the queue (moving it there if it was queued already). With nothing playing it starts playing instead. */
    fun addToQueue(video: VideoSummary): QueueResult = enqueue(video, atFront = false)

    /** Puts [video] first in the queue, so it plays right after the current video. With nothing playing it starts playing instead. */
    fun playNextUp(video: VideoSummary): QueueResult = enqueue(video, atFront = true)

    private fun enqueue(video: VideoSummary, atFront: Boolean): QueueResult {
        val now = nowPlaying
        if (now == null) { replaceWithVideo(video); return QueueResult.STARTED }
        if (now.id == video.id) return QueueResult.ALREADY_PLAYING
        val rest = queue.filter { it.id != video.id }
        queue = if (atFront) listOf(video) + rest else rest + video
        return QueueResult.QUEUED
    }

    fun removeFromQueue(id: String) { queue = queue.filter { it.id != id } }

    fun clearQueue() { queue = emptyList(); queueNumber++ }

    /** Puts the queue in a random order ([random] is a parameter so a test can fix it). */
    fun shuffleQueue(random: kotlin.random.Random = kotlin.random.Random) { if (queue.size > 1) queue = queue.shuffled(random) }

    /** Moves the queued video at [from] so it sits at [to] (both are queue positions); anything out of range does nothing. */
    fun moveInQueue(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices || from == to) return
        val list = queue.toMutableList()
        list.add(to, list.removeAt(from))
        queue = list
    }

    /** Puts the queue back as it was (the Undo of a removal or of Clear). */
    fun restoreQueue(previous: List<VideoSummary>) { queue = previous }

    /** Plays the queued video at [index] now; the ones before it are skipped, the ones after it stay queued. */
    fun playFromQueue(index: Int): VideoSummary? {
        val v = queue.getOrNull(index) ?: return null
        queue = queue.drop(index + 1)
        replaceWithVideo(v)
        return v
    }

    /** Next in the queue, or null. Advances the page to it. */
    fun playNext(): VideoSummary? {
        val next = queue.firstOrNull() ?: return null
        queue = queue.drop(1)
        replaceWithVideo(next)
        return next
    }

    /** The video played before this one, or null. Goes back to it without adding the current one to the history again. */
    fun playPrevious(): VideoSummary? {
        val prev = played.lastOrNull() ?: return null
        played = played.dropLast(1)
        nowPlaying = prev
        playerSheetState?.open(prev) ?: run {
            lastAction = if (current is Route.Video) NavAction.REPLACE else NavAction.PUSH
            if (current is Route.Video) stack[stack.lastIndex] = Route.Video(prev) else stack.add(Route.Video(prev))
        }
        return prev
    }

    /** Puts a video back in the mini player after a restart; it does nothing if something is already there. The player stays idle until the viewer presses play. */
    fun restore(video: VideoSummary) {
        if (nowPlaying == null) {
            nowPlaying = video
            playerSheetState?.restore(video)
        }
    }

    fun clearNowPlaying() {
        nowPlaying = null
        queue = emptyList()
        queueNumber++
        played = emptyList()
    }

    /** Opens what a YouTube address points at (a video, a playlist, a channel); false when [text] holds no such address. */
    fun openYoutubeLink(text: String): Boolean {
        val link = com.greenaltambe.vela.library.YoutubeLinks.find(text) ?: return false
        when (link) {
            // Only the id is known: the page loads the title and the rest itself.
            is com.greenaltambe.vela.library.YoutubeLink.Video -> if (link.isShort && shortsInPlayer) push(Route.ShortsPlayer(com.greenaltambe.vela.extractor.VideoSummary(link.id, "", "", "", isShort = true), stayOnChannel = true, from = ShortsFrom("From a link", ShortsFrom.CHANNEL)))
            else push(Route.Video(com.greenaltambe.vela.extractor.VideoSummary(link.id, "", "", ""), link.startSeconds))
            is com.greenaltambe.vela.library.YoutubeLink.Playlist -> push(Route.ChannelPlaylist(link.id, "Playlist"))
            is com.greenaltambe.vela.library.YoutubeLink.Channel -> push(Route.Channel(link.id, ""))
            is com.greenaltambe.vela.library.YoutubeLink.NamedChannel -> push(Route.ChannelLink(link.path, link.url))
            // YouTube's hashtag page lists videos with the tag; Vela's search for "#tag" finds the same (owner's choice, report 239).
            is com.greenaltambe.vela.library.YoutubeLink.Hashtag -> push(Route.Search("#${link.tag}"))
        }
        return true
    }

    /** For the mini player: reopens the page of what is playing. */
    fun expandNowPlaying() {
        playerSheetState?.let {
            it.expand()
            return
        }
        nowPlaying?.let { if (current !is Route.Video) { growFromMini = true; push(Route.Video(it)) } }
    }
}


/** The mini player's video as one settings value (tab-separated), so it survives the process being killed. */
object NowPlayingSnapshot {
    private fun clean(s: String?) = s.orEmpty().replace('\t', ' ').replace('\n', ' ')
    /** [overrides]: the viewer's speed / quality picks, kept as two more fields so they survive the process being killed. */
    fun encode(v: VideoSummary?, overrides: com.greenaltambe.vela.player.PlaybackOverrides? = null): String =
        if (v == null) "" else listOf(v.id, v.title, v.channelId, v.channelName, v.thumbnailUrl, overrides?.speed?.toString(), overrides?.maxHeight?.toString()).joinToString("\t") { clean(it) }
    fun decode(raw: String): VideoSummary? = decodeAll(raw)?.first
    fun decodeAll(raw: String): Pair<VideoSummary, com.greenaltambe.vela.player.PlaybackOverrides>? {
        val p = raw.split('\t'); if (p.size < 5 || p[0].isBlank()) return null
        return VideoSummary(p[0], p[1], p[2], p[3], p[4].ifBlank { null }) to
            com.greenaltambe.vela.player.PlaybackOverrides(p.getOrNull(5)?.toFloatOrNull(), p.getOrNull(6)?.toIntOrNull())
    }
}

/** The app's one [Navigator], for places that only need to hand it a video (a card's menu adding to the queue). Null outside the app shell (previews, tests). */
val LocalNavigator = androidx.compose.runtime.staticCompositionLocalOf<Navigator?> { null }
