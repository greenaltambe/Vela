package com.greenaltambe.vela.data

import app.cash.sqldelight.Query
import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.WatchedLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * How far every video was watched, by this device's history and the signed-in account's together: what the bars on the pictures, "Hide watched", Home's
 * "Unwatched", the suggestions and the playlists all go by.
 */
class Watched(private val percents: Map<String, Int>, private val bars: Map<String, Bar>) : WatchedLookup {
    /** What the bar shows; [onAccount] when it is the account's figure. */
    data class Bar(val fraction: Float, val onAccount: Boolean)

    /** The best that is known of a video, 0..100; null when it is in neither history. */
    fun percent(videoId: String): Int? = percents[videoId]
    override fun isWatched(videoId: String, thresholdPercent: Int): Boolean = percents[videoId]?.let { it >= thresholdPercent } == true

    /** How far the bar on [v]'s picture goes, 0..1, or null for none. Where the figure is the account's, the one that came with the video may be newer. */
    fun bar(v: VideoSummary): Float? {
        val reported = v.watchedPercent?.let { it / 100f }
        val known = bars[v.id] ?: return reported
        return if (known.onAccount && reported != null) maxOf(known.fraction, reported) else known.fraction
    }

    @kotlin.concurrent.Volatile private var lastIds: Pair<Int, Set<String>>? = null
    /** Every video watched by [thresholdPercent]. */
    fun ids(thresholdPercent: Int): Set<String> {
        lastIds?.let { if (it.first == thresholdPercent) return it.second }
        return percents.entries.filter { it.value >= thresholdPercent }.mapTo(HashSet()) { it.key }.also { lastIds = thresholdPercent to it }
    }

    override fun equals(other: Any?) = other is Watched && percents == other.percents && bars == other.bars
    override fun hashCode() = 31 * percents.hashCode() + bars.hashCode()

    companion object { val Nothing = Watched(emptyMap(), emptyMap()) }
}

/** The one rule for "watched": a video in [ids], or one whose listing says the account got to [threshold] percent. Equal rules answer the same. */
data class WatchedRule(val ids: Set<String>, val threshold: Int) : (VideoSummary) -> Boolean {
    override fun invoke(v: VideoSummary): Boolean = has(v.id) || (v.watchedPercent ?: -1) >= threshold
    fun has(videoId: String): Boolean = videoId in ids
}

/**
 * The one [Watched] of an account, for the whole app (every window and tab): read when it is first asked for and again only after either history has
 * changed. It listens to the two tables themselves, so it does not matter who wrote: the player, "Mark as watched", a sync, a backup.
 */
class WatchedMap(private val db: VelaDatabase, private val accountId: String, private val signedIn: () -> Boolean) {
    private val changes = MutableStateFlow(0L)
    private val lock = Any()
    @kotlin.concurrent.Volatile private var held: Watched? = null
    private var heldFor: Pair<Long, Boolean>? = null
    /** How often the histories were read, for tests. */
    var reads = 0; private set

    init {
        val listener = Query.Listener { changes.update { it + 1 } }
        db.watchHistoryQueries.watchedProgress(accountId).addListener(listener)
        db.accountWatchedQueries.selectForWatched(accountId).addListener(listener)
    }

    /** What is known right now. Reads the database when something changed: call it off the main thread. */
    fun now(): Watched = synchronized(lock) {
        val key = changes.value to signedIn()
        held?.takeIf { heldFor == key } ?: read(key.second).also { held = it; heldFor = key }
    }

    /** What was read last, without reading: for a first frame. */
    fun last(): Watched = held ?: Watched.Nothing

    /**
     * [now], and again after every change. The first change shows at once; while a video plays its position is written every few seconds, so a long
     * history is given time in proportion to what reading it costs. [account] is anything that emits when the account signs in or out.
     */
    fun live(account: Flow<*>): Flow<Watched> = combine(changes, account) { _, _ -> }.conflate().transform {
        val start = TimeSource.Monotonic.markNow()
        emit(now())
        delay((start.elapsedNow() * 10).coerceIn(50.milliseconds, 2_000.milliseconds))
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun read(withAccount: Boolean): Watched {
        reads++
        val percents = HashMap<String, Int>(); val bars = HashMap<String, Watched.Bar>()
        HistoryLibrary(db, accountId).watchedPercents().let(percents::putAll)
        val seenHere = HashMap<String, Long>()
        for (r in db.watchHistoryQueries.latestPosition(accountId).executeAsList()) {
            seenHere[r.videoId] = r.watchedAt
            if (r.durationMs > 0) bars[r.videoId] = Watched.Bar((r.positionMs.toFloat() / r.durationMs).coerceIn(0f, 1f), onAccount = false)
        }
        if (withAccount) for (r in db.accountWatchedQueries.selectForWatched(accountId).executeAsList()) {
            // Listed by YouTube without a figure counts as watched.
            val percent = (r.percent?.toInt() ?: 100).coerceIn(0, 100)
            percents[r.videoId] = maxOf(percent, percents[r.videoId] ?: 0)
            // A video started again here shows where it is now, not how far it got on YouTube before that. YouTube tells the day only, so of a later or
            // the same day the larger figure is taken.
            val here = bars[r.videoId]
            if (here == null || (r.seenAt > (seenHere[r.videoId] ?: 0L) && percent / 100f > here.fraction)) bars[r.videoId] = Watched.Bar(percent / 100f, onAccount = true)
        }
        return Watched(percents, bars)
    }
}
