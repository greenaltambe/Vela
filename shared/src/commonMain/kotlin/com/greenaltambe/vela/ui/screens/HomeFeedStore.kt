package com.greenaltambe.vela.ui.screens

import androidx.compose.runtime.staticCompositionLocalOf
import com.greenaltambe.vela.extractor.PagedList
import com.greenaltambe.vela.extractor.VideoSummary
import kotlin.time.Instant

/**
 * What Home last showed, kept for as long as the app shell lives (the page itself is rebuilt every time you come back to it). Coming back
 * to Home within [MAX_AGE_MS] shows this at once, at the same scroll position, with no loading; pulling to refresh, switching account
 * or an old or failed feed fetches again.
 */
class HomeFeedStore {
    var accountId: String? = null
    /** The unfiltered list: its videos and YouTube's groups among them. */
    var list = com.greenaltambe.vela.home.HomeList()
    val videos: PagedList<VideoSummary> get() = list.videos
    var showing: String = "Trending"
    var note: String? = null
    var loadedAt: Instant? = null
    /** Home has something final to show for the first time: a feed, an error, or the page without an account. The start-up screen waits for it. */
    var settled = false
    /** Replaced (not reset) when the list it belongs to is thrown away: the old list saves its position as it goes, which must not land on the new one. */
    var scroll = ScrollMemory()
        private set

    /** The chips of the last unfiltered load, the chosen one (its label; null = All) and the chips that answered with nothing: per account, cleared when it changes. */
    var chips: List<com.greenaltambe.vela.auth.HomeChip> = emptyList()
    var selectedChip: String? = null
    val emptyChips = HashSet<String>()
    private var chipsAccount: String? = null
    /** One chip's own list and when it came; All keeps [list] / [loadedAt]. */
    class ChipEntry(var list: com.greenaltambe.vela.home.HomeList = com.greenaltambe.vela.home.HomeList(), var loadedAt: Instant? = null)
    private val chipEntries = HashMap<String, ChipEntry>()
    fun chipEntry(label: String) = chipEntries.getOrPut(label) { ChipEntry() }
    /** A custom feed that was renamed or deleted: what was kept under its name goes. */
    fun forgetChip(label: String) { chipEntries.remove(label); emptyChips.remove(label) }
    fun chipUsable(label: String, now: Instant) = chipEntry(label).let { it.list.videos.items.isNotEmpty() && it.loadedAt?.let { at -> (now - at).inWholeMilliseconds < MAX_AGE_MS } == true }
    /** Called by Home on every visit: another account, or another profile of it, starts at the top with no list, no chips and no chosen one. */
    fun forAccount(account: String) {
        if (chipsAccount == account) return
        if (chipsAccount != null) { accountId = null; list = com.greenaltambe.vela.home.HomeList(); loadedAt = null; note = null; scroll = ScrollMemory() }
        chipsAccount = account; chips = emptyList(); selectedChip = null; emptyChips.clear(); chipEntries.clear(); selectedLocal = null
    }
    /** The viewer's own feed that is open (its id; null = YouTube's chips), and what each held when it last loaded, with the rules it was loaded for. */
    var selectedLocal: String? = null
    private val localLists = HashMap<String, Triple<com.greenaltambe.vela.feed.LocalFeed, Instant, com.greenaltambe.vela.feed.LocalFeedResult>>()
    /** What [feed] held a moment ago; null when it is old or its rules have changed since. */
    fun localList(key: String, feed: com.greenaltambe.vela.feed.LocalFeed, now: Instant) =
        localLists[key]?.takeIf { it.first == feed && (now - it.second).inWholeMilliseconds < MAX_AGE_MS }?.third
    fun keepLocalList(key: String, feed: com.greenaltambe.vela.feed.LocalFeed, at: Instant, result: com.greenaltambe.vela.feed.LocalFeedResult) { localLists[key] = Triple(feed, at, result) }

    private var region: String? = null
    /** Called by Home on every visit: what was loaded for another region (feed, chips, shelves, scroll position) is not shown again. */
    fun forRegion(next: String) {
        if (region == next) return
        val changed = region != null
        region = next
        if (!changed) return
        accountId = null; list = com.greenaltambe.vela.home.HomeList(); loadedAt = null; note = null
        chips = emptyList(); selectedChip = null; emptyChips.clear(); chipEntries.clear(); shelves.clear(); localLists.clear()
        scroll = ScrollMemory()
    }
    /** Each shelf's last answer, per account, so reopening Home shows the shelves at once (see [shelf]). */
    private val shelves = HashMap<String, Pair<Instant, com.greenaltambe.vela.home.ShelfData?>>()
    /** A shelf's last answer and when it came, however old: an old one is shown at once and refreshed (see [isFresh]); it is only replaced by a good new answer. */
    fun shelf(account: String, id: String): Pair<Instant, com.greenaltambe.vela.home.ShelfData?>? = shelves["$account|$id"]
    fun isFresh(at: Instant, now: Instant) = (now - at).inWholeMilliseconds < SHELF_MAX_AGE_MS
    fun keepShelf(account: String, id: String, at: Instant, data: com.greenaltambe.vela.home.ShelfData?) { shelves["$account|$id"] = at to data }

    /** Everything loaded, as if Home had never been opened. */
    fun clear() {
        accountId = null; list = com.greenaltambe.vela.home.HomeList(); loadedAt = null; note = null
        chips = emptyList(); selectedChip = null; chipsAccount = null; emptyChips.clear(); chipEntries.clear(); shelves.clear(); selectedLocal = null; localLists.clear()
        scroll = ScrollMemory()
    }

    fun usable(account: String, now: Instant) = accountId == account && videos.items.isNotEmpty() && loadedAt?.let { (now - it).inWholeMilliseconds < MAX_AGE_MS } == true

    companion object { const val MAX_AGE_MS = 30 * 60 * 1000L; const val SHELF_MAX_AGE_MS = 20 * 60 * 1000L }
}

val LocalHomeFeed = staticCompositionLocalOf<HomeFeedStore?> { null }
