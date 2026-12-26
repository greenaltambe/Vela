package com.greenaltambe.vela.data

import com.greenaltambe.vela.data.db.VelaDatabase
import kotlin.time.Instant

const val LOCAL_ACCOUNT = "local"

class WatchRecord(
    val id: Long,
    val accountId: String,
    val videoId: String,
    val channelId: String,
    val title: String,
    val watchedAt: Instant,
    val positionMs: Long,
    val durationMs: Long,
    val watchedMs: Long,
    /** Known to be a Short. */
    val isShort: Boolean = false,
    /** From the YouTube account's history, not watched on this device: only the day of [watchedAt] is known, and there is no position. */
    val fromAccount: Boolean = false,
    /** How far the watch got at its furthest; [positionMs] is where it stopped. */
    val furthestMs: Long = 0,
    /** Watched on another device, received through Sync. */
    val fromSync: Boolean = false,
)

/** Local watch history, kept whether or not it is ever synced back to YouTube. One row per watch session. */
interface WatchHistoryRepository {
    /** The most recently watched row for [videoId], or null. */
    fun lastForVideo(accountId: String, videoId: String): WatchRecord?

    /** Creates the session's row and returns its id. */
    fun begin(accountId: String, videoId: String, channelId: String, title: String, at: Instant, positionMs: Long, durationMs: Long, watchedMs: Long, isShort: Boolean = false): Long

    /** Brings a session's row up to date. */
    fun update(id: Long, at: Instant, positionMs: Long, durationMs: Long, watchedMs: Long)

    /** Gives the rows of [videoId] that were saved without a title or a channel the [title] and [channelId] they lack. What a row already says stays. */
    fun healMissing(accountId: String, videoId: String, title: String, channelId: String) {}
}

class SqlDelightWatchHistoryRepository(private val db: VelaDatabase) : WatchHistoryRepository {
    private val queries get() = db.watchHistoryQueries

    override fun lastForVideo(accountId: String, videoId: String) =
        queries.selectLastForVideo(accountId, videoId).executeAsOneOrNull()?.let {
            WatchRecord(it.id, it.accountId, it.videoId, it.channelId, it.title, Instant.fromEpochMilliseconds(it.watchedAt), it.positionMs, it.durationMs, it.watchedMs, it.isShort != 0L)
        }

    override fun begin(accountId: String, videoId: String, channelId: String, title: String, at: Instant, positionMs: Long, durationMs: Long, watchedMs: Long, isShort: Boolean): Long =
        queries.transactionWithResult {
            queries.insert(accountId, videoId, channelId, title, at.toEpochMilliseconds(), positionMs, durationMs, watchedMs, 0, if (isShort) 1 else 0)
            queries.lastInsertRowId().executeAsOne()
        }

    override fun update(id: Long, at: Instant, positionMs: Long, durationMs: Long, watchedMs: Long) {
        queries.updateSession(at.toEpochMilliseconds(), positionMs, durationMs, watchedMs, id)
    }

    override fun healMissing(accountId: String, videoId: String, title: String, channelId: String) {
        if (title.isNotBlank()) queries.healMissing(title, channelId, accountId, videoId)
    }
}
