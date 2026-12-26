package com.greenaltambe.vela.library

import com.greenaltambe.vela.data.AccountWatchedEntry
import com.greenaltambe.vela.data.WatchRecord
import kotlin.time.Instant

/**
 * One history out of this device's watches ([local]) and the YouTube account's ([account], in YouTube's order), newest first.
 *
 * A video watched here on the day YouTube names, or later, is listed once, as this device's. YouTube gives no times: within a day an entry of the
 * account goes right behind the video YouTube lists before it, when that one was watched here.
 */
fun mergeHistory(local: List<WatchRecord>, account: List<AccountWatchedEntry>, offsetMinutes: Int): List<WatchRecord> {
    if (account.isEmpty()) return local
    fun dayOf(i: Instant) = (i.toEpochMilliseconds() + offsetMinutes * 60_000L).floorDiv(86_400_000L)
    val latestDay = HashMap<String, Long>()
    val onDay = HashMap<Pair<String, Long>, Long>()   // the latest watch here of a video on a day
    for (r in local) {
        val day = dayOf(r.watchedAt)
        latestDay[r.videoId] = maxOf(latestDay[r.videoId] ?: day, day)
        onDay[r.videoId to day] = maxOf(onDay[r.videoId to day] ?: 0L, r.watchedAt.toEpochMilliseconds())
    }
    val out = ArrayList(local)
    var day: Long? = null
    var before = Long.MAX_VALUE   // nothing further down the day's list is placed after this
    account.sortedByDescending { it.seenAt }.forEachIndexed { index, e ->
        val d = dayOf(e.seenAt)
        if (d != day) { day = d; before = Long.MAX_VALUE }
        val here = onDay[e.videoId to d]
        if (here != null) { before = minOf(before, here); return@forEachIndexed }
        if ((latestDay[e.videoId] ?: Long.MIN_VALUE) >= d) return@forEachIndexed
        val at = minOf(e.seenAt.toEpochMilliseconds(), before - 1).coerceAtLeast(d * 86_400_000L - offsetMinutes * 60_000L)
        before = at
        out += WatchRecord(-1L - index, "", e.videoId, e.channelId.orEmpty(), e.title, Instant.fromEpochMilliseconds(at), 0, 0, 0, e.isShort, fromAccount = true)
    }
    return out.sortedByDescending { it.watchedAt }
}
