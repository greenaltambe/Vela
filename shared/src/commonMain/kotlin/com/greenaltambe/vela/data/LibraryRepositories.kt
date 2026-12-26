package com.greenaltambe.vela.data

import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedEntry
import com.greenaltambe.vela.library.ImportedChannel
import kotlin.time.Instant

/** Anything the UI needs to open a channel from a list. */
data class SubscribedChannel(val channelId: String, val name: String, val avatarUrl: String?, val subscribedAt: Instant, /** When its newest video came out, as far as the feed has seen. */ val newestAt: Instant? = null)

/** Subscriptions kept on this device under [accountId]; the account id is what later lets a real account sync them. */
class SubscriptionRepository(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.subscriptionQueries

    fun all(): List<SubscribedChannel> = q.selectForAccount(accountId).executeAsList()
        .map { SubscribedChannel(it.channelId, it.channelName, it.avatarUrl, Instant.fromEpochMilliseconds(it.subscribedAt), it.newestAt?.let(Instant::fromEpochMilliseconds)) }

    fun isSubscribed(channelId: String): Boolean = q.isSubscribed(accountId, channelId).executeAsOne() > 0

    fun subscribe(channelId: String, name: String, avatarUrl: String?, at: Instant) {
        q.upsert(accountId, channelId, name, avatarUrl, at.toEpochMilliseconds())
    }

    fun notifyLevel(channelId: String): NotifyLevel =
        q.notifyLevel(accountId, channelId).executeAsOneOrNull()?.let { raw -> NotifyLevel.entries.firstOrNull { it.name == raw } } ?: NotifyLevel.PERSONALIZED

    /** Every channel's level in one query. */
    fun notifyLevels(): Map<String, NotifyLevel> = q.notifyLevels(accountId).executeAsList().associate { r -> r.channelId to (NotifyLevel.entries.firstOrNull { it.name == r.notifyLevel } ?: NotifyLevel.PERSONALIZED) }

    /** One level for every channel at once. */
    fun setAllNotifyLevels(level: NotifyLevel) { q.setAllNotifyLevels(level.name, accountId) }

    /** Notes when the newest video of each of these channels came out. */
    fun setNewest(newest: Map<String, Instant>) = q.transaction { for ((id, at) in newest) q.setNewest(at.toEpochMilliseconds(), accountId, id) }

    fun rename(channelId: String, name: String) { q.rename(name, accountId, channelId) }

    fun setNotifyLevel(channelId: String, level: NotifyLevel) { q.setNotifyLevel(level.name, accountId, channelId) }

    fun unsubscribe(channelId: String) {
        q.delete(accountId, channelId)
    }

    /** Adds [channels] not already subscribed; returns how many were new. Existing rows keep their name and date. */
    fun import(channels: List<ImportedChannel>, at: Instant): Int = db.transactionWithResult {
        var added = 0
        for (c in channels) {
            if (!isSubscribed(c.channelId)) {
                subscribe(c.channelId, c.name, null, at)
                added++
            }
        }
        added
    }
}

/** The history screen's view of [WatchHistoryRepository]'s table: listing and deleting. */
class HistoryLibrary(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.watchHistoryQueries
    private val dq get() = db.continueDismissedQueries

    /** Gives the rows of [videoId] that were saved without a title their title (and channel where blank). */
    fun healMissing(videoId: String, title: String, channelId: String) { if (title.isNotBlank()) q.healMissing(title, channelId, accountId, videoId) }

    fun count(): Long = q.countForAccount(accountId).executeAsOne()

    /** Gives [other], which has no history, a copy of this one, with what was taken off Continue watching. This one stays. */
    fun copyTo(other: String) = db.transaction {
        if (q.countForAccount(other).executeAsOne() > 0) return@transaction
        q.copyToAccount(to = other, from = accountId)
        for (r in dq.selectForAccount(accountId).executeAsList()) dq.upsert(other, r.videoId, r.dismissedAt)
    }

    /** The latest watch of every video, newest first. */
    fun latestPerVideo(): List<WatchRecord> = q.latestPerVideo(accountId).executeAsList().map {
        WatchRecord(it.id, it.accountId, it.videoId, it.channelId, it.title, Instant.fromEpochMilliseconds(it.watchedAt), it.positionMs, it.durationMs, it.watchedMs, it.isShort != 0L, furthestMs = it.furthestMs, fromSync = it.fromSync != 0L)
    }

    /** A watch that another device tells of. One it told of before and that has gone on since is brought up to date instead of counted again. */
    fun received(videoId: String, channelId: String, title: String, at: Instant, positionMs: Long, durationMs: Long, watchedMs: Long) = db.transaction {
        val have = q.selectLastForVideo(accountId, videoId).executeAsOneOrNull()
        val ms = at.toEpochMilliseconds()
        if (have != null && have.watchedAt > ms) return@transaction
        val more = watchedMs - (have?.watchedMs ?: 0L)
        // The same viewing when more was watched than time has passed since, or when the place moved on by just what was watched since.
        val goesOn = have != null && (have.watchedAt == ms || (have.fromSync != 0L && more >= 0 &&
            (watchedMs > ms - have.watchedAt || kotlin.math.abs(positionMs - have.positionMs - more) < 5_000)))
        if (have != null && goesOn) { q.updateSession(ms, positionMs, durationMs, watchedMs, have.id); return@transaction }
        q.insert(accountId, videoId, channelId, title, ms, positionMs, durationMs, watchedMs, 0, 0)
        q.markFromSync(q.lastInsertRowId().executeAsOne())
    }

    fun recent(limit: Long = 500): List<WatchRecord> = q.selectAll(accountId, limit).executeAsList().map {
        WatchRecord(it.id, it.accountId, it.videoId, it.channelId, it.title, Instant.fromEpochMilliseconds(it.watchedAt), it.positionMs, it.durationMs, it.watchedMs, it.isShort != 0L, furthestMs = it.furthestMs, fromSync = it.fromSync != 0L)
    }

    /** Every watch since [at], newest first. */
    fun since(at: Instant): List<WatchRecord> = q.selectSince(accountId, at.toEpochMilliseconds()).executeAsList().map {
        WatchRecord(it.id, it.accountId, it.videoId, it.channelId, it.title, Instant.fromEpochMilliseconds(it.watchedAt), it.positionMs, it.durationMs, it.watchedMs, it.isShort != 0L, furthestMs = it.furthestMs, fromSync = it.fromSync != 0L)
    }

    /**
     * Removes one watch. When it is the latest watch of its video the whole video goes: with older watches left behind, the video would reappear in the list
     * (and Sync would hand the newer watch back from another device).
     */
    fun delete(id: Long) {
        val row = recent(100_000).firstOrNull { it.id == id } ?: return
        val latest = q.selectLastForVideo(accountId, row.videoId).executeAsOneOrNull()
        if (latest == null || latest.id == id) { q.deleteForVideo(accountId, row.videoId); dq.deleteForVideo(accountId, row.videoId) } else q.deleteById(id)
    }

    /** Every watch of a video, i.e. removing it from the list however many times it was watched. */
    fun deleteVideo(videoId: String) { q.deleteForVideo(accountId, videoId); dq.deleteForVideo(accountId, videoId) }

    fun clear() { q.clearForAccount(accountId); dq.clearForAccount(accountId) }

    /** [deleteVideo] with a way back: returns what puts the removed watches (and a removal from Continue watching) back as they were. */
    fun removeVideo(videoId: String): () -> Unit {
        val rows = q.selectForVideo(accountId, videoId).executeAsList()
        val dismissedAt = dq.selectForAccount(accountId).executeAsList().firstOrNull { it.videoId == videoId }?.dismissedAt
        db.transaction { deleteVideo(videoId) }
        return {
            db.transaction {
                for (r in rows) q.restore(r.id, r.accountId, r.videoId, r.channelId, r.title, r.watchedAt, r.positionMs, r.durationMs, r.watchedMs, r.syncedToYoutube, r.isShort, r.furthestMs, r.fromSync)
                if (dismissedAt != null) dq.upsert(accountId, videoId, dismissedAt)
            }
        }
    }

    /**
     * Takes [videoId] off Continue watching without touching the history. It stays off until it is watched again (a watch newer than the latest one now),
     * then it shows up again like any started video, until it is removed again. Returns false when the video has no watch.
     */
    fun dismissContinue(videoId: String): Boolean {
        val latest = q.selectLastForVideo(accountId, videoId).executeAsOneOrNull() ?: return false
        dq.upsert(accountId, videoId, latest.watchedAt)
        return true
    }

    /** Undo of [dismissContinue]. */
    fun restoreContinue(videoId: String) { dq.deleteForVideo(accountId, videoId) }

    /**
     * Adds a watch of [videoId] that ends at the end, as if it had been played through: it then counts as watched (Hide watched, the watched bar) and leaves
     * Continue watching. [durationMs] 0 (unknown) takes the length an earlier watch recorded; with none at all the video still counts as watched
     * ([watchedPercents] treats an unknown length as 100). Returns the undo, which removes only this watch.
     */
    fun markWatched(videoId: String, channelId: String, title: String, durationMs: Long, at: Instant, isShort: Boolean = false): () -> Unit {
        val length = durationMs.takeIf { it > 0 } ?: q.selectLastForVideo(accountId, videoId).executeAsOneOrNull()?.durationMs ?: 0L
        val id = q.transactionWithResult {
            q.insert(accountId, videoId, channelId, title, at.toEpochMilliseconds(), length, length, length, 0, if (isShort) 1 else 0)
            q.lastInsertRowId().executeAsOne()
        }
        return { q.deleteById(id) }
    }

    fun watchedVideoIds(): Set<String> = q.watchedVideoIds(accountId).executeAsList().toSet()

    /**
     * How far (0..100) each video in the history was watched: the furthest position of all its watches, over the duration. Not the time watched: the same
     * minute ten times over is still one minute.
     * A video whose duration was never recorded counts as 100 (played at all, as before the threshold existed).
     */
    fun watchedPercents(): Map<String, Int> = q.watchedProgress(accountId).executeAsList().associate { r ->
        val dur = r.maxDurationMs ?: 0L
        val reached = r.maxPositionMs ?: 0L
        r.videoId to if (dur > 0) (reached * 100 / dur).toInt().coerceIn(0, 100) else 100
    }

    /** How far through each recently watched video the viewer got, 0..1 (the latest watch of each). */
    fun progress(): Map<String, Float> = buildMap {
        // Per video, not per row: a video watched in many sessions has many rows, and a row limit would push older videos out of the map.
        for (it in q.latestPerVideo(accountId).executeAsList()) if (it.durationMs > 0) put(it.videoId, (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f))
    }

    /**
     * Videos that were started and not finished ([ResumeRule.onShelf], by the latest watch of each), newest first, from the whole history.
     * Videos the viewer removed ([dismissContinue]) are left out until watched again, and so are those [hidden] says to keep off.
     */
    fun continueWatching(limit: Int = 10, hidden: (WatchRecord) -> Boolean = { false }): List<WatchRecord> {
        val dismissed = dq.selectForAccount(accountId).executeAsList().associate { it.videoId to it.dismissedAt }
        return q.latestPerVideo(accountId).executeAsList().asSequence()
            .map { WatchRecord(it.id, it.accountId, it.videoId, it.channelId, it.title, Instant.fromEpochMilliseconds(it.watchedAt), it.positionMs, it.durationMs, it.watchedMs, it.isShort != 0L, furthestMs = it.furthestMs, fromSync = it.fromSync != 0L) }
            // Removed by the viewer and not watched since: the latest watch is not newer than the one that was current at removal.
            .filterNot { r -> dismissed[r.videoId]?.let { r.watchedAt.toEpochMilliseconds() <= it } == true }
            .filter { ResumeRule.onShelf(it.positionMs, it.durationMs) && !hidden(it) }
            .take(limit).toList()
    }
}

/** One video of the account's own watch history. [percent] is null when YouTube listed it without a progress figure. */
data class AccountWatchedEntry(
    val videoId: String, val title: String, val channelId: String?, val percent: Int?,
    /** YouTube says the day only: the time within it just keeps YouTube's order. */
    val seenAt: Instant,
    val isShort: Boolean = false,
    /** What removes it on YouTube ([com.greenaltambe.vela.auth.HistoryNote.removeToken]). */
    val removeToken: String? = null,
)

/** Why an entry of the account's history is not in the list: [removed] as a video (on YouTube too), or else with everything when the list was cleared here. */
class HiddenEntry(val at: Instant, val removed: Boolean)

/**
 * The signed-in account's watch history as last read (task 83), per account, stored apart from the local [HistoryLibrary]. Re-fetchable, so it is
 * deleted with its account and left alone by "clear cache" and by backups.
 */
class AccountWatchedRepository(private val db: VelaDatabase, private val accountId: String) {
    private val q get() = db.accountWatchedQueries

    fun recent(limit: Long = 500): List<AccountWatchedEntry> = q.selectRecent(accountId, limit).executeAsList()
        .map { AccountWatchedEntry(it.videoId, it.title, it.channelId, it.percent?.toInt(), Instant.fromEpochMilliseconds(it.seenAt), it.isShort != 0L, it.removeToken) }

    fun removeToken(videoId: String): String? = q.selectOne(accountId, videoId).executeAsOneOrNull()?.removeToken
    fun hidden(videoId: String): HiddenEntry? = q.selectOne(accountId, videoId).executeAsOneOrNull()?.let { r -> r.hiddenAt?.let { HiddenEntry(Instant.fromEpochMilliseconds(it), r.removed != 0L) } }
    /** Takes one video out of the list (it is being removed on YouTube). */
    fun hide(videoId: String, at: Instant) { q.hide(at.toEpochMilliseconds(), accountId, videoId) }
    /** Takes everything out of the list without touching YouTube. */
    fun hideAll(at: Instant) { q.hideAll(at.toEpochMilliseconds(), accountId) }
    /** The list was cleared on another device at [at]: what was watched after that stays. */
    fun hideUntil(at: Instant) { q.hideUntil(at = at.toEpochMilliseconds(), accountId = accountId) }
    /** The video was removed on another device, which tells YouTube itself. A watch on a later day brings it back. */
    fun removedElsewhere(videoId: String, at: Instant) { q.hideOne(at.toEpochMilliseconds(), accountId, videoId) }
    /** The videos removed on YouTube too, with when. */
    fun removed(): Map<String, Instant> = q.selectRemoved(accountId).executeAsList().associate { it.videoId to Instant.fromEpochMilliseconds(it.hiddenAt ?: 0L) }
    /** Another device removed the video on YouTube at [at]. One watched after that stays. */
    fun noteRemoved(videoId: String, at: Instant) {
        val ms = at.toEpochMilliseconds()
        q.noteRemoved(accountId = accountId, videoId = videoId, at = ms); q.hideRemoved(at = ms, accountId = accountId, videoId = videoId)
    }
    /** The note of a removal has done its work: YouTube no longer lists the video, or it was watched again and comes back with the next reading. */
    fun dropRemoved(videoId: String) { q.deleteRemoved(accountId, videoId) }
    fun show(videoId: String) { q.show(accountId, videoId) }
    /** The stored videos seen at [at] or later, hidden ones too. */
    fun idsSince(at: Instant): Set<String> = q.idsSince(accountId, at.toEpochMilliseconds()).executeAsList().toSet()
    /** The time of the oldest stored video, hidden ones too. */
    fun oldest(): Instant? = q.oldest(accountId).executeAsOne().at?.let(Instant::fromEpochMilliseconds)
    fun delete(videoId: String) { q.delete(accountId, videoId) }

    fun contains(videoId: String): Boolean = q.exists(accountId, videoId).executeAsOne() > 0

    /** Every video of the list with its percent (null = unknown), for the watched lookup. */
    fun percents(): Map<String, Int?> = q.selectForWatched(accountId).executeAsList().associate { it.videoId to it.percent?.toInt() }

    fun upsert(e: AccountWatchedEntry, hidden: HiddenEntry? = null) {
        q.upsert(accountId, e.videoId, e.title, e.channelId, e.percent?.toLong(), e.seenAt.toEpochMilliseconds(), if (e.isShort) 1 else 0, e.removeToken, hidden?.at?.toEpochMilliseconds(), if (hidden?.removed == true) 1 else 0)
    }

    fun clear() { q.clearForAccount(accountId) }
}

class SearchHistoryRepository(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.searchHistoryQueries

    fun recent(limit: Long = 20): List<String> = q.selectRecent(accountId, limit).executeAsList()

    /** Each recent query with when it was searched (epoch ms), for Sync. */
    fun recentWithTime(limit: Long = 1000): List<Pair<String, Long>> = q.selectRecentWithTime(accountId, limit).executeAsList().map { it.query to it.searchedAt }

    /** Repeating a query moves it to the top rather than duplicating it. */
    fun add(query: String, at: Instant) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) q.upsert(accountId, trimmed, at.toEpochMilliseconds())
    }

    fun remove(query: String) { q.delete(accountId, query) }
    fun clear() { q.clearForAccount(accountId) }
}

/** How a playlist relates to the viewer's YouTube account. */
enum class PlaylistSync { LOCAL, SYNCED, LINKING, ERROR }

/** The state of one saved video: [PENDING_ADD] is not on YouTube yet, [PENDING_REMOVE] a hidden tombstone for one still there, [OVERFLOW] did not fit (YouTube's playlist is full). */
enum class RowState { SYNCED, PENDING_ADD, PENDING_REMOVE, OVERFLOW }

/** YouTube's limit on the videos in one playlist (Watch later included). */
const val YOUTUBE_PLAYLIST_LIMIT = 5000

data class PlaylistSummary(
    val id: Long, val name: String, val isWatchLater: Boolean, val itemCount: Int,
    /** The YouTube playlist this one is synced with ("WL" Watch later, "LL" Liked videos); null = LOCAL. */
    val remoteId: String? = null,
    val syncState: PlaylistSync = if (remoteId == null) PlaylistSync.LOCAL else PlaylistSync.SYNCED,
    val pendingCount: Int = 0, val overflowCount: Int = 0, val lastSyncedAt: Long? = null, val syncError: String? = null,
    /** The YouTube playlist this is a saved copy of; null for the viewer's own playlists. */
    val sourceId: String? = null,
    val ownerName: String? = null, val ownerChannelId: String? = null, val coverUrl: String? = null,
    /** When the original of a saved playlist stopped being readable; null while it can be read. */
    val unavailableSince: Long? = null,
    /** A saved playlist that is also in the account's YouTube library. */
    val onAccount: Boolean = false,
    /** How its videos are shown on this device. */
    val sort: PlaylistVideoSort = PlaylistVideoSort.PLAYLIST,
    val createdAt: Long = 0,
    /** When the newest of its videos was added; null when it is empty. */
    val lastAddedAt: Long? = null,
) {
    /** Linked with YouTube (the old "mirror"). */
    val isMirror: Boolean get() = remoteId != null
    val isSynced: Boolean get() = remoteId != null
    /** Somebody else's playlist, kept here: it follows the original. */
    val isSaved: Boolean get() = sourceId != null
    /** The viewer's own, on this device only. */
    val isLocal: Boolean get() = remoteId == null && sourceId == null
    /** Liked videos belongs to the like button, a saved playlist to its owner: they can be opened and played, their videos not changed. */
    val isReadOnly: Boolean get() = remoteId == "LL" || isSaved
}

/** What is kept about the original of a saved playlist. */
data class SavedSource(val id: String, val title: String, val ownerName: String? = null, val ownerChannelId: String? = null, val coverUrl: String? = null)

/** A video's picture is the same without the signature YouTube puts after it, and that changes at every read. */
private fun steadyCover(url: String?): String? = url?.let { if ("ytimg.com/vi/" in it) it.substringBefore('?') else it }

data class PlaylistVideo(
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val rowState: RowState = RowState.SYNCED,
    /** When it was put in this playlist (epoch ms); 0 when not known. */
    val addedAt: Long = 0,
    /** Views as YouTube last gave them (when added, or at the last sync); null when not known. */
    val viewCount: Long? = null,
    /** Known to be a Short. */
    val isShort: Boolean = false,
) {
    fun toSummary() = VideoSummary(videoId, title, channelId, channelName, thumbnailUrl, durationSeconds, viewCount, isShort)

    companion object {
        fun from(v: VideoSummary) = PlaylistVideo(v.id, v.title, v.channelId, v.channelName, v.thumbnailUrl, v.durationSeconds, viewCount = v.viewCount, isShort = v.isShort)
    }
}

/** Playlists, including the built-in Watch later. Positions are always 0..n-1 after every change made here (a sync may leave gaps; only the order matters). */
class PlaylistRepository(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.playlistQueries

    private fun state(s: String) = runCatching { PlaylistSync.valueOf(s) }.getOrDefault(PlaylistSync.LOCAL)
    private fun rowState(s: String) = runCatching { RowState.valueOf(s) }.getOrDefault(RowState.SYNCED)

    fun all(): List<PlaylistSummary> {
        watchLaterId()
        return q.selectForAccount(accountId).executeAsList().map {
            PlaylistSummary(it.id, it.name, it.systemKey == WATCH_LATER, it.itemCount.toInt(), it.remoteId, state(it.syncState), it.pendingCount.toInt(), it.overflowCount.toInt(), it.lastSyncedAt, it.syncError,
                it.sourceId, it.ownerName, it.ownerChannelId, it.coverUrl, it.unavailableSince, it.onAccount != 0L,
                PlaylistVideoSort.parse(it.sortOrder), it.createdAt, it.lastAddedAt)
        }
    }

    fun get(id: Long): PlaylistSummary? = all().firstOrNull { it.id == id }
    fun byRemote(remoteId: String): PlaylistSummary? = all().firstOrNull { it.remoteId == remoteId }

    /**
     * The playlist synced with an account playlist ([remoteId] "WL", "LL" or a playlist id), created on first use and renamed when the account renames it.
     * Watch later is the one local Watch later, linked to "WL".
     */
    fun linked(remoteId: String, title: String, at: Instant): Long {
        if (remoteId == "WL") {
            val id = watchLaterId(at)
            val cur = q.selectById(id).executeAsOne()
            if (cur.remoteId == null) q.setRemote("WL", PlaylistSync.SYNCED.name, null, null, id)
            return id
        }
        val existing = q.selectByRemote(accountId, remoteId).executeAsList().firstOrNull()
        if (existing == null) {
            val id = create(if (remoteId == "LL") "Liked videos" else title, at)
            q.setRemote(remoteId, PlaylistSync.SYNCED.name, null, null, id)
            return id
        }
        if (existing.name != title.trim() && title.isNotBlank() && remoteId != "LL" && existing.systemKey == null) q.renameFromRemote(title.trim(), at.toEpochMilliseconds(), existing.id)
        return existing.id
    }

    /** The id of Watch Later, created on first use. */
    fun watchLaterId(at: Instant = Instant.fromEpochMilliseconds(0)): Long =
        q.selectBySystemKey(accountId, WATCH_LATER).executeAsOneOrNull()?.id ?: create("Watch later", at, WATCH_LATER)

    fun create(name: String, at: Instant, systemKey: String? = null): Long = q.transactionWithResult {
        q.insert(accountId, name.trim().ifEmpty { "Untitled" }, systemKey, at.toEpochMilliseconds(), at.toEpochMilliseconds())
        q.lastInsertRowId().executeAsOne()
    }

    // ---- saved playlists ----

    fun bySource(sourceId: String): PlaylistSummary? = all().firstOrNull { it.sourceId == sourceId }

    /** The saved copy of [source], made empty when there is none yet. */
    fun createSaved(source: SavedSource, at: Instant): Long = q.transactionWithResult {
        q.selectBySource(accountId, source.id).executeAsOneOrNull()?.id ?: run {
            val now = at.toEpochMilliseconds()
            q.insertSaved(accountId, source.title.trim().ifEmpty { "Playlist" }, now, now, source.id, source.ownerName, source.ownerChannelId, steadyCover(source.coverUrl))
            q.lastInsertRowId().executeAsOne()
        }
    }

    fun updateSaved(id: Long, source: SavedSource, at: Instant) {
        q.updateSaved(source.title.trim().ifEmpty { "Playlist" }, source.ownerName, source.ownerChannelId, steadyCover(source.coverUrl), at.toEpochMilliseconds(), id)
    }

    fun setOnAccount(id: Long, on: Boolean) { q.setOnAccount(if (on) 1L else 0L, id) }

    /** Turns [id] into the saved copy of [source]; its videos stay. */
    fun makeSaved(id: Long, source: SavedSource, at: Instant) {
        q.makeSaved(source.title.trim().ifEmpty { "Playlist" }, source.id, source.ownerName, source.ownerChannelId, steadyCover(source.coverUrl), at.toEpochMilliseconds(), id)
    }

    /** The original was read whole just now. */
    fun markRefreshed(id: Long, at: Instant) { q.setRefreshed(at.toEpochMilliseconds(), id) }
    fun markAvailable(id: Long) { q.setAvailable(id) }
    fun markUnavailable(id: Long, at: Instant) { q.setUnavailable(at.toEpochMilliseconds(), id) }

    /** Makes the videos of a saved copy exactly [videos], in their order. */
    fun replaceItems(id: Long, videos: List<VideoSummary>, at: Instant) = q.transaction {
        val wanted = videos.distinctBy { it.id }
        refreshViews(id, wanted)
        if (q.selectItems(id).executeAsList().map { it.videoId } == wanted.map { it.id }) return@transaction
        q.clearItems(id)
        wanted.forEachIndexed { i, v -> q.insertItem(id, v.id, i.toLong(), v.title, v.channelId, v.channelName, v.thumbnailUrl, v.durationSeconds, at.toEpochMilliseconds(), RowState.SYNCED.name, v.viewCount, if (v.isShort) 1 else 0) }
        q.touch(at.toEpochMilliseconds(), id)
    }

    /** Built-in playlists keep their name. */
    fun rename(id: Long, name: String, at: Instant) {
        if (name.isNotBlank()) q.rename(name.trim(), at.toEpochMilliseconds(), id)
    }

    /** Built-in playlists cannot be deleted. */
    fun delete(id: Long) { q.delete(id) }

    /** Links [id] to the YouTube playlist [remoteId] (LINKING until its items are pushed) or, with null, makes it LOCAL again; the items stay either way. */
    fun setRemote(id: Long, remoteId: String?, state: PlaylistSync, at: Instant? = null, error: String? = null) {
        q.setRemote(remoteId, state.name, at?.toEpochMilliseconds(), error, id)
    }
    fun setState(id: Long, state: PlaylistSync, error: String? = null) { q.setSyncState(state.name, error, id) }
    /** How [id]'s videos are shown. Neither its changed time nor anything sent to YouTube or other devices changes. */
    fun setSort(id: Long, sort: PlaylistVideoSort) { q.setSortOrder(sort.name.takeIf { sort != PlaylistVideoSort.PLAYLIST }, id) }
    fun markSynced(id: Long, at: Instant) { q.setSynced(PlaylistSync.SYNCED.name, at.toEpochMilliseconds(), id) }

    /** The visible videos (a tombstone for a removed video is hidden). */
    fun items(id: Long): List<PlaylistVideo> = q.selectItems(id).executeAsList().map {
        PlaylistVideo(it.videoId, it.title, it.channelId, it.channelName, it.thumbnailUrl, it.durationSeconds, rowState(it.rowState), it.addedAt, it.viewCount, it.isShort != 0L)
    }
    /** The video whose picture is the cover, without reading the rest of the playlist; null for an empty one. */
    fun firstVideoId(id: Long): String? = q.selectFirstVideoId(id).executeAsOneOrNull()
    /** Every row including tombstones (for the sync). */
    fun rows(id: Long): List<PlaylistVideo> = q.selectAllRows(id).executeAsList().map {
        PlaylistVideo(it.videoId, it.title, it.channelId, it.channelName, it.thumbnailUrl, it.durationSeconds, rowState(it.rowState), it.addedAt, it.viewCount, it.isShort != 0L)
    }
    fun rowState(id: Long, videoId: String): RowState? = q.selectRow(id, videoId).executeAsOneOrNull()?.let { rowState(it.rowState) }

    fun contains(id: Long, videoId: String): Boolean = q.selectItemVideoIds(id).executeAsList().contains(videoId)

    /** Stores the view counts [videos] carry for rows already in the playlist (a count YouTube did not give leaves the stored one). */
    fun refreshViews(id: Long, videos: List<VideoSummary>) = q.transaction {
        videos.forEach { v -> v.viewCount?.let { q.setItemViewCount(it, id, v.id) } }
    }

    /** Appends [videos] that are not already in the playlist (a hidden tombstone is revived); returns how many were added. New rows get [state]. */
    fun add(id: Long, videos: List<VideoSummary>, at: Instant, state: RowState = RowState.SYNCED): Int = q.transactionWithResult {
        val existing = q.selectAllVideoIds(id).executeAsList().toHashSet()
        val visible = q.selectItemVideoIds(id).executeAsList().toHashSet()
        var next = q.maxPosition(id).executeAsOne() + 1
        var added = 0
        for (v in videos) {
            if (!visible.add(v.id)) continue
            if (v.id in existing) { q.setRowState(RowState.SYNCED.name, id, v.id); added++; continue }   // revived: it never left YouTube
            existing.add(v.id)
            q.insertItem(id, v.id, next++, v.title, v.channelId, v.channelName, v.thumbnailUrl, v.durationSeconds, at.toEpochMilliseconds(), state.name, v.viewCount, if (v.isShort) 1 else 0)
            added++
        }
        q.touch(at.toEpochMilliseconds(), id)
        added
    }

    fun setRowState(id: Long, videoId: String, state: RowState) { q.setRowState(state.name, id, videoId) }
    fun changeRowStates(id: Long, from: RowState, to: RowState) { q.changeRowStates(to.name, id, from.name) }
    fun dropTombstones(id: Long) { q.dropTombstones(id) }

    /** Deletes the row for good (a LOCAL playlist, or a pending add that never reached YouTube). */
    fun remove(id: Long, videoId: String) = q.transaction {
        q.deleteItem(id, videoId)
        renumber(id, q.selectAllRows(id).executeAsList().map { it.videoId })
    }

    /** Moves the item at [from] to index [to] (both 0-based); out-of-range moves are ignored. Only LOCAL playlists are reordered (YouTube's order is the truth for the others). */
    fun move(id: Long, from: Int, to: Int) = q.transaction {
        val ids = q.selectItems(id).executeAsList().map { it.videoId }.toMutableList()
        if (from !in ids.indices || to !in ids.indices || from == to) return@transaction
        ids.add(to, ids.removeAt(from))
        renumber(id, ids)
    }

    private fun renumber(id: Long, ordered: List<String>) {
        ordered.forEachIndexed { index, videoId -> q.setItemPosition(index.toLong(), id, videoId) }
    }

    /** Rewrites the order of the SYNCED rows to [remoteOrder] (YouTube's), keeping every other row after them in its current order. */
    fun applyRemoteOrder(id: Long, remoteOrder: List<String>) = q.transaction {
        val rows = q.selectAllRows(id).executeAsList().map { it.videoId }
        val have = rows.toHashSet()
        val first = remoteOrder.filter { it in have }.distinct()
        val rest = rows.filter { it !in first.toHashSet() }
        if (first + rest != rows) renumber(id, first + rest)
    }

    companion object {
        const val WATCH_LATER = "watch_later"
    }
}

/** What waits to be written to a synced playlist's YouTube copy. */
enum class OpKind { ADD, REMOVE, RENAME, DELETE, SAVE, UNSAVE }
data class PlaylistOpRow(val id: Long, val playlistId: Long, val kind: OpKind, val videoId: String?, val payload: String?, val attempts: Int, val lastError: String?)

/**
 * The outbox of account writes for synced playlists. It is data, not cache: a restart (or "Clear cache") never loses a pending change.
 * An ADD followed by a REMOVE of the same video cancels both, and a repeated RENAME keeps the last.
 */
class PlaylistOpRepository(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.playlistOpQueries

    private fun row(o: com.greenaltambe.vela.data.db.PlaylistOp) = PlaylistOpRow(o.id, o.playlistId, runCatching { OpKind.valueOf(o.kind) }.getOrDefault(OpKind.ADD), o.videoId, o.payload, o.attempts.toInt(), o.lastError)

    fun all(): List<PlaylistOpRow> = q.selectForAccount(accountId).executeAsList().map(::row)
    fun forPlaylist(playlistId: Long): List<PlaylistOpRow> = q.selectForPlaylist(accountId, playlistId).executeAsList().map(::row)
    fun count(): Int = q.countForAccount(accountId).executeAsOne().toInt()

    fun enqueueAdd(playlistId: Long, videoId: String, at: Instant) = q.transaction {
        if (q.findVideoOp(accountId, playlistId, OpKind.ADD.name, videoId).executeAsOneOrNull() != null) return@transaction
        val remove = q.findVideoOp(accountId, playlistId, OpKind.REMOVE.name, videoId).executeAsOneOrNull()
        if (remove != null) { q.delete(remove.id); return@transaction }   // removed here, added again before it was sent: nothing to say to YouTube
        q.insert(accountId, playlistId, OpKind.ADD.name, videoId, null, at.toEpochMilliseconds())
    }

    fun enqueueRemove(playlistId: Long, videoId: String, at: Instant) = q.transaction {
        val add = q.findVideoOp(accountId, playlistId, OpKind.ADD.name, videoId).executeAsOneOrNull()
        if (add != null) { q.delete(add.id); return@transaction }          // added here, removed before it was sent: both cancel
        if (q.findVideoOp(accountId, playlistId, OpKind.REMOVE.name, videoId).executeAsOneOrNull() != null) return@transaction
        q.insert(accountId, playlistId, OpKind.REMOVE.name, videoId, null, at.toEpochMilliseconds())
    }

    fun enqueueRename(playlistId: Long, name: String, at: Instant) = q.transaction {
        val cur = q.findOp(accountId, playlistId, OpKind.RENAME.name).executeAsOneOrNull()
        if (cur != null) q.setPayload(name, cur.id) else q.insert(accountId, playlistId, OpKind.RENAME.name, null, name, at.toEpochMilliseconds())
    }

    /** Deleting the playlist on YouTube: every other op of it is moot. [remoteId] rides in the payload because the local row is gone by then. */
    fun enqueueDelete(playlistId: Long, remoteId: String, at: Instant) = q.transaction {
        q.deleteForPlaylist(accountId, playlistId)
        q.insert(accountId, playlistId, OpKind.DELETE.name, null, remoteId, at.toEpochMilliseconds())
    }

    /** Putting a saved playlist into the account's library. A waiting removal of the same one is moot. */
    fun enqueueSave(playlistId: Long, sourceId: String, at: Instant) = q.transaction {
        all().filter { (it.kind == OpKind.UNSAVE || it.kind == OpKind.SAVE) && it.payload == sourceId }.forEach { q.delete(it.id) }
        q.insert(accountId, playlistId, OpKind.SAVE.name, null, sourceId, at.toEpochMilliseconds())
    }

    /** Taking it out of the account's library; the local row may be gone by the time it is sent, so the playlist rides in the payload. */
    fun enqueueUnsave(playlistId: Long, sourceId: String, at: Instant) = q.transaction {
        q.deleteForPlaylist(accountId, playlistId)
        q.insert(accountId, playlistId, OpKind.UNSAVE.name, null, sourceId, at.toEpochMilliseconds())
    }

    /** Drops a waiting ADD of [videoId] (the video left the playlist before it was ever sent). */
    fun cancelAdd(playlistId: Long, videoId: String) { q.findVideoOp(accountId, playlistId, OpKind.ADD.name, videoId).executeAsOneOrNull()?.let { q.delete(it.id) } }
    fun hasAdd(playlistId: Long, videoId: String): Boolean = q.findVideoOp(accountId, playlistId, OpKind.ADD.name, videoId).executeAsOneOrNull() != null
    /** Drops a waiting REMOVE of [videoId] (the video came back before it was sent, or the removal failed). */
    fun cancelRemove(playlistId: Long, videoId: String) { q.findVideoOp(accountId, playlistId, OpKind.REMOVE.name, videoId).executeAsOneOrNull()?.let { q.delete(it.id) } }
    fun clearRename(playlistId: Long) { q.findOp(accountId, playlistId, OpKind.RENAME.name).executeAsOneOrNull()?.let { q.delete(it.id) } }
    /** Lets a playlist that gave up (3 failures) try again. */
    fun retry(playlistId: Long) { q.resetAttempts(accountId, playlistId) }

    fun done(id: Long) { q.delete(id) }
    fun failed(id: Long, error: String) { q.failed(error.take(300), id) }
    fun clearPlaylist(playlistId: Long) { q.deleteForPlaylist(accountId, playlistId) }
}

/** The cached subscription feed: shown at once, refreshed afterwards. */
class FeedRepository(private val db: VelaDatabase, private val accountId: String = LOCAL_ACCOUNT) {
    private val q get() = db.feedItemQueries

    fun entries(limit: Long = 500): List<FeedEntry> = q.selectForAccount(accountId, limit).executeAsList().map {
        val published = it.publishedAt?.let(Instant::fromEpochMilliseconds)
        FeedEntry(
            VideoSummary(it.videoId, it.title, it.channelId, it.channelName, it.thumbnailUrl, it.durationSeconds, it.viewCount, it.isShort != 0L, uploadedAt = published),
            published,
            Instant.fromEpochMilliseconds(it.fetchedAt),
        )
    }

    fun replaceAll(entries: List<FeedEntry>, keep: Long = 500) = q.transaction {
        for (e in entries) {
            val v = e.video
            q.upsert(accountId, v.id, v.channelId, v.channelName, v.title, v.thumbnailUrl, v.durationSeconds, v.viewCount, if (v.isShort) 1 else 0, e.publishedAt?.toEpochMilliseconds(), e.fetchedAt.toEpochMilliseconds())
        }
        q.trim(accountId, accountId, keep)
    }

    fun removeChannel(channelId: String) { q.deleteForChannel(accountId, channelId) }
    fun clear() { q.clearForAccount(accountId) }
}


