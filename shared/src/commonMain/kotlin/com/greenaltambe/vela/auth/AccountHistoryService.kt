package com.greenaltambe.vela.auth

import com.greenaltambe.vela.core.settings.AccountHistorySync
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.SettingsStore
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.AccountWatchedEntry
import com.greenaltambe.vela.data.AccountWatchedRepository
import com.greenaltambe.vela.data.HiddenEntry
import com.greenaltambe.vela.data.HistoryLibrary
import com.greenaltambe.vela.data.SqlDelightSettingsStore
import com.greenaltambe.vela.data.db.VelaDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** What started a sync: the user (History screen), the app starting, or the periodic worker / timer. */
enum class HistorySyncTrigger { MANUAL, START, PERIODIC }

sealed interface HistorySyncStatus {
    data object Idle : HistorySyncStatus
    data object Running : HistorySyncStatus
    /** The read failed; whatever was stored before is untouched. Shown in the History screen only. */
    data object Failed : HistorySyncStatus
    /** [added] videos were new; [read] entries were looked at. */
    data class Done(val added: Int, val read: Int) : HistorySyncStatus
}

/**
 * Reads the signed-in account's watch history (FEhistory, a READ: `history.localOnly` is about not sending and does not stop it) into the
 * `AccountWatched` table. Incremental: pages are followed past the newest day of the last run that got to its end, or until [maxEntries] entries were
 * read. A known video alone says nothing: one watched again stands at the top, above others that were never read.
 * Everything goes through [AccountReads], i.e. the account's governor as BROWSE with patience. A failed read changes nothing that is stored.
 * With the setting OFF, or nobody signed in, no request is made.
 *
 * YouTube names the day of each entry, never the time. A video that is gone from the days a run read in full was removed on YouTube and is dropped here;
 * [remove] is the other direction.
 */
class AccountHistoryService(
    private val reads: AccountReads?,
    private val db: VelaDatabase,
    private val accounts: AccountManager,
    private val settings: SettingsResolver,
    private val clock: Clock = Clock.System,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxPages: Int = 20,
    /** True while no run may start by itself (incognito: no request uses the account). */
    private val paused: () -> Boolean = { false },
    private val actions: AccountActions? = null,
    private val utcOffsetMinutes: () -> Int = { 0 },
) {
    val status = MutableStateFlow<HistorySyncStatus>(HistorySyncStatus.Idle)
    /** Raised whenever stored rows may have changed, so a screen showing them re-reads. */
    val revision = MutableStateFlow(0)
    private val lock = Mutex()
    private var startHandled = false
    private val store get() = SqlDelightSettingsStore(db)

    fun mode(): AccountHistorySync = settings.resolve(Settings.historyAccountSync)

    /** Whether a run triggered by [trigger] should happen now for [accountId], by the setting and the time of the last successful run. */
    fun isDue(trigger: HistorySyncTrigger, accountId: String): Boolean = when (mode()) {
        AccountHistorySync.OFF -> false
        AccountHistorySync.MANUAL -> trigger == HistorySyncTrigger.MANUAL
        AccountHistorySync.ON_START -> trigger == HistorySyncTrigger.START || trigger == HistorySyncTrigger.MANUAL
        AccountHistorySync.EVERY_6H -> trigger == HistorySyncTrigger.MANUAL || (lastRun(accountId)?.let { clock.now() - it >= SIX_HOURS } ?: true)
    }

    /** Runs a sync when [isDue]; returns the new status, or null when nothing was due. */
    suspend fun syncIfDue(trigger: HistorySyncTrigger): HistorySyncStatus? {
        if (paused()) return null
        finishRemovals()
        val id = accounts.active.value.id
        // "When the app starts" means once per process: a rotated or recreated screen does not read again.
        if (trigger == HistorySyncTrigger.START && startHandled) return null
        if (trigger == HistorySyncTrigger.START) startHandled = true
        return if (isDue(trigger, id)) sync() else null
    }

    /** Reads now (the History screen's button, or a scheduled run that was due). */
    suspend fun sync(): HistorySyncStatus {
        val account = accounts.active.value
        val source = reads
        if (mode() == AccountHistorySync.OFF || source == null || !account.isSignedIn) return status.value.takeIf { it is HistorySyncStatus.Failed } ?: HistorySyncStatus.Idle
        if (!lock.tryLock()) return status.value
        try {
            status.value = HistorySyncStatus.Running
            val repo = AccountWatchedRepository(db, account.id)
            val now = clock.now()
            var token: String? = null
            var read = 0; var added = 0; var index = 0
            val offsetMs = utcOffsetMinutes() * 60_000L
            fun dayOf(t: Instant) = (t.toEpochMilliseconds() + offsetMs).floorDiv(DAY_MS)
            // What is older than the last "Clear all" stays out of the list. (Of that day itself, only what was already in it: the rest may be newer.)
            val cleared = clearedAt(store, account.id)
            var day: Long? = null
            // Where "Load older" goes on: only a run that stopped at the limit knows, one that reached the end says there is no more.
            fun noteOlder(stopped: Boolean) { val next = token?.takeUnless { cleared != null && day.let { d -> d != null && d < dayOf(cleared) } }; if (next == null) store.remove(olderKey(account.id), SettingLayer.Global) else if (stopped) store.put(olderKey(account.id), SettingLayer.Global, next) }
            val seen = HashSet<String>()
            val waiting = actions?.waitingHistoryRemovals().orEmpty()
            // Everything before this day is stored already. Null (nothing stored, or stored by a version that could leave gaps): read all there is.
            val doneTo = store.get(daysKey(account.id), SettingLayer.Global)?.toLongOrNull()?.takeIf { repo.idsSince(Instant.DISTANT_PAST).isNotEmpty() }
            var newest: Long? = null
            // Only a run that got to its end moves the mark: after a failed one the next run reads the same days again.
            fun done(): HistorySyncStatus {
                newest?.let { store.put(daysKey(account.id), SettingLayer.Global, it.toString()) }
                return finish(account.id, now, added, read)
            }
            repeat(maxPages) {
                val page = try { source.historyPage(token) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                if (page == null) { status.value = HistorySyncStatus.Failed; return HistorySyncStatus.Failed }
                var sawKnown = false
                db.transaction {
                    for (v in page.videos) {
                        if (read >= maxEntries) break
                        if (!seen.add(v.id)) continue // an older watch of a video already read
                        if (repo.contains(v.id)) sawKnown = true else added++
                        val note = page.notes[v.id]
                        // A page can go on with a day that the page before it named.
                        note?.day?.let { day = it; newest = maxOf(newest ?: it, it) }
                        // The order within a day is kept by stepping back a millisecond per entry, from the end of the day or from now.
                        val end = day?.let { minOf((it + 1) * DAY_MS - offsetMs - 1, now.toEpochMilliseconds()) } ?: now.toEpochMilliseconds()
                        val at = Instant.fromEpochMilliseconds(end - index)
                        repo.upsert(AccountWatchedEntry(v.id, v.title, v.channelId.ifBlank { null }, v.watchedPercent, at, v.isShort, note?.removeToken), repo.hidden(v.id)?.takeIf { h ->
                            if (h.removed) v.id in waiting || now - h.at < REMOVAL_LAG else dayOf(at) <= dayOf(h.at)
                        } ?: cleared?.takeIf { dayOf(at) < dayOf(it) }?.let { HiddenEntry(it, removed = false) })
                        index++; read++
                    }
                }
                token = page.continuation
                val last = day
                // Without days (a page that names none) a known video is the only sign there is.
                val reached = if (last == null) sawKnown else doneTo != null && last < doneTo
                if (reached || read >= maxEntries || token == null) {
                    // Only days read to their end say what is missing: the last one goes on, unless this was the end of the history.
                    val from = day?.let { if (token == null && read < maxEntries) Instant.DISTANT_PAST else Instant.fromEpochMilliseconds((it + 1) * DAY_MS - offsetMs) }
                    if (from != null && read > 0) (repo.idsSince(from) - seen - waiting).forEach(repo::delete)
                    noteOlder(stopped = read >= maxEntries && !reached)
                    return done()
                }
            }
            noteOlder(stopped = true)
            return done()
        } finally { lock.unlock() }
    }

    /** True when YouTube has more history than was read so far: [loadOlder] reads on. */
    fun hasOlder(): Boolean = mode() != AccountHistorySync.OFF && reads != null && accounts.active.value.let { it.isSignedIn && store.get(olderKey(it.id), SettingLayer.Global) != null }

    /**
     * Reads up to [maxEntries] more videos, from where the earlier runs stopped. What is stored stays as it is: a video met again here was watched later, too.
     * When YouTube no longer knows the place, the history is read from the top until it passes the oldest day stored.
     */
    suspend fun loadOlder(): HistorySyncStatus {
        val account = accounts.active.value
        val source = reads
        val from = store.get(olderKey(account.id), SettingLayer.Global)
        if (paused() || source == null || from == null || !hasOlder()) return HistorySyncStatus.Idle
        if (!lock.tryLock()) return status.value
        try {
            status.value = HistorySyncStatus.Running
            suspend fun page(at: String?) = try { source.historyPage(at) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
            val repo = AccountWatchedRepository(db, account.id)
            val offsetMs = utcOffsetMinutes() * 60_000L
            // A page can go on with the day of the page before it, which was the oldest one stored.
            var day = repo.oldest()?.let { (it.toEpochMilliseconds() + offsetMs).floorDiv(DAY_MS) }
            // Behind everything stored of that day.
            var index = repo.idsSince(Instant.DISTANT_PAST).size
            var read = 0; var added = 0
            var next = page(from)?.takeIf { it.videos.isNotEmpty() }
            var pages = 1
            if (next == null) { next = page(null); day = null }
            while (true) {
                val p = next ?: run { status.value = HistorySyncStatus.Failed; return HistorySyncStatus.Failed }
                db.transaction {
                    for (v in p.videos) {
                        val note = p.notes[v.id]
                        note?.day?.let { day = it }
                        read++
                        if (repo.contains(v.id)) continue
                        val end = day?.let { minOf((it + 1) * DAY_MS - offsetMs - 1, clock.now().toEpochMilliseconds()) } ?: continue
                        repo.upsert(AccountWatchedEntry(v.id, v.title, v.channelId.ifBlank { null }, v.watchedPercent, Instant.fromEpochMilliseconds(end - index), v.isShort, note?.removeToken))
                        index++; added++
                    }
                }
                val more = p.continuation
                if (more == null) store.remove(olderKey(account.id), SettingLayer.Global) else store.put(olderKey(account.id), SettingLayer.Global, more)
                revision.value++
                if (more == null || added >= maxEntries || pages >= maxPages) return HistorySyncStatus.Done(added, read).also { status.value = it }
                next = page(more); pages++
            }
        } finally { lock.unlock() }
    }

    /**
     * Notes that [videoIds] are being removed from the history and wait for their Undo: should the app end before that, [finishRemovals] carries it out.
     * [forgetRemovals] takes it back.
     */
    fun noteRemovals(videoIds: List<String>) { val now = clock.now().toEpochMilliseconds(); saveNotes(accounts.active.value.id) { it + videoIds.associateWith { now } } }
    fun forgetRemovals(videoIds: List<String>, accountId: String = accounts.active.value.id) = saveNotes(accountId) { it - videoIds.toSet() }

    private fun notes(accountId: String): Map<String, Long> = store.get(removalsKey(accountId), SettingLayer.Global).orEmpty().split(' ').filter { ':' in it }
        .associate { it.substringBeforeLast(':') to (it.substringAfterLast(':').toLongOrNull() ?: 0L) }
    private fun saveNotes(accountId: String, change: (Map<String, Long>) -> Map<String, Long>) = db.transaction {
        val next = change(notes(accountId))
        if (next.isEmpty()) store.remove(removalsKey(accountId), SettingLayer.Global)
        else store.put(removalsKey(accountId), SettingLayer.Global, next.entries.joinToString(" ") { "${it.key}:${it.value}" })
    }

    /** Carries out the removals an earlier run of the app left waiting for their Undo, here and on YouTube. A video watched again since stays. */
    private suspend fun finishRemovals() {
        val account = accounts.active.value.id
        val left = notes(account).filterValues { clock.now().toEpochMilliseconds() - it > UNDO_OVER.inWholeMilliseconds }
        if (left.isEmpty()) return
        val here = HistoryLibrary(db, account)
        val gone = left.filter { (id, at) -> (db.watchHistoryQueries.selectLastForVideo(account, id).executeAsOneOrNull()?.watchedAt ?: 0L) <= at }.keys.toList()
        db.transaction { gone.forEach(here::deleteVideo) }
        forgetRemovals(left.keys.toList(), account)
        remove(gone)
        revision.value++
    }

    /** True when the account's history is kept in the app: a video removed here is then removed on YouTube too. */
    fun removesOnYouTube(): Boolean = accounts.active.value.let { it.isSignedIn && actions != null && mode() != AccountHistorySync.OFF && lastRun(it.id) != null }

    /**
     * Removes [videoIds] from the account's YouTube history when that history is kept here ([removesOnYouTube]). They leave the list at once; one that
     * YouTube refuses comes back, and the answer says so. Null when all is well. YouTube has no undo for this, so callers wait for theirs to pass.
     */
    suspend fun remove(videoIds: List<String>): String? {
        val writer = actions?.takeIf { removesOnYouTube() } ?: return null
        val account = accounts.active.value.id
        val repo = AccountWatchedRepository(db, account)
        db.transaction { videoIds.forEach { repo.hide(it, clock.now()) } }
        revision.value++
        var problem: String? = null
        for (id in videoIds) {
            if (accounts.active.value.id != account) break
            // Never seen on YouTube, and Vela does not tell YouTube what is watched: there is nothing to look for.
            if (repo.removeToken(id) == null && !repo.contains(id) && !settings.resolve(Settings.accountReportActivity)) continue
            val r = writer.removeFromHistory(id, repo.removeToken(id))
            if (r is ActionResult.Failed) { repo.show(id); problem = r.message; revision.value++ }
        }
        return problem
    }

    /** "Clear all" clears the list here; what is on YouTube stays there and does not come back into the list by itself. */
    fun clearHere() {
        val id = accounts.active.value.id
        db.transaction { AccountWatchedRepository(db, id).hideAll(clock.now()); store.put(clearedKey(id), SettingLayer.Global, clock.now().toEpochMilliseconds().toString()); store.remove(olderKey(id), SettingLayer.Global) }
        revision.value++
    }

    private fun finish(accountId: String, now: Instant, added: Int, read: Int): HistorySyncStatus {
        store.put(lastKey(accountId), SettingLayer.Global, now.toEpochMilliseconds().toString())
        revision.value++
        return HistorySyncStatus.Done(added, read).also { status.value = it }
    }

    private fun lastKey(accountId: String) = "history.accountSync.lastAt.$accountId"
    /** Holds the newest day of the last run that got to its end (up to 0.9.4: "true"). */
    private fun daysKey(accountId: String) = "history.accountSync.days.$accountId"
    /** The place in YouTube's history where [loadOlder] goes on. */
    private fun removalsKey(accountId: String) = "history.accountSync.removals.$accountId"
    private fun lastRun(accountId: String): Instant? = store.get(lastKey(accountId), SettingLayer.Global)?.toLongOrNull()?.let { Instant.fromEpochMilliseconds(it) }

    companion object {
        /** When the account's list was last cleared, here or on a device this one syncs with. */
        fun clearedAt(store: SettingsStore, accountId: String): Instant? = store.get(clearedKey(accountId), SettingLayer.Global)?.toLongOrNull()?.let(Instant::fromEpochMilliseconds)
        internal fun olderKey(accountId: String) = "history.accountSync.older.$accountId"
        internal fun clearedKey(accountId: String) = "history.accountSync.clearedAt.$accountId"
        /** Entries read per run at most. */
        const val DEFAULT_MAX_ENTRIES = 1_000
        private const val DAY_MS = 86_400_000L
        /** A page read this soon after a removal may still list the video. */
        private val REMOVAL_LAG = 10.minutes
        private val SIX_HOURS = 6.hours
        /** A removal noted this long ago is not waiting for its Undo any more. */
        private val UNDO_OVER = 10.seconds
    }
}
