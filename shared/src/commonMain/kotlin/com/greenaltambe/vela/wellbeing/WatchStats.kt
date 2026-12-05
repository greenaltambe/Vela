package com.greenaltambe.vela.wellbeing

import com.greenaltambe.vela.data.WatchRecord
import kotlin.time.Instant

/** One local day of watching. [label] is the short weekday ("Mon"); [day] counts days since 1970-01-01 in the viewer's time zone. */
class DayTotal(val day: Long, val label: String, val watchedMs: Long)

/** A channel's watching over the week: the time and how many different videos. */
class ChannelTotal(val channelId: String, val watchedMs: Long, val videos: Int)

/**
 * The statistics page (W15 in docs/WELLBEING.md), all from this device's watch history. A week is the last 7 local days, today included;
 * [previousWeekMs] is the 7 days before it. [lateNightMs] and [lateNights] are the watching between [LATE_START_HOUR]:00 and [LATE_END_HOUR]:00 in
 * that week, and on how many nights. The history keeps one row per viewing, dated by its last update, so a viewing counts wholly on the day and hour
 * it ended (an approximation the page says).
 */
class WatchStats(
    val days: List<DayTotal>,
    val todayMs: Long,
    val weekMs: Long,
    val previousWeekMs: Long,
    val lateNightMs: Long,
    val lateNights: Int,
    val topChannels: List<ChannelTotal>,
) {
    val isEmpty: Boolean get() = weekMs == 0L && previousWeekMs == 0L

    companion object {
        const val LATE_START_HOUR = 23
        const val LATE_END_HOUR = 5
        const val DAY_MS = 86_400_000L
        /** How far back [watchStats] needs the history: two weeks. */
        fun since(now: Instant, utcOffsetMinutes: Int): Instant =
            Instant.fromEpochMilliseconds((localDay(now.toEpochMilliseconds(), utcOffsetMinutes) - 13) * DAY_MS - utcOffsetMinutes * 60_000L)

        internal fun localDay(epochMs: Long, utcOffsetMinutes: Int): Long = (epochMs + utcOffsetMinutes * 60_000L).floorDiv(DAY_MS)
        internal fun localHour(epochMs: Long, utcOffsetMinutes: Int): Int = ((epochMs + utcOffsetMinutes * 60_000L).mod(DAY_MS) / 3_600_000L).toInt()

        /** 1970-01-01 was a Thursday. */
        private val WEEKDAYS = listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed")
        internal fun weekday(day: Long): String = WEEKDAYS[day.mod(7L).toInt()]
    }
}

/**
 * [records] are watches (any order; older ones are ignored). Time is each watch's `watchedMs`, the time really played. A late-night watch after
 * midnight belongs to the night before (00:30 on Tuesday is Monday's night).
 */
/** [incognitoMs]: time watched in incognito per local day (no video or channel is known, so it adds to the day totals only). */
fun watchStats(records: List<WatchRecord>, now: Instant, utcOffsetMinutes: Int, topChannels: Int = 5, incognitoMs: Map<Long, Long> = emptyMap()): WatchStats {
    val today = WatchStats.localDay(now.toEpochMilliseconds(), utcOffsetMinutes)
    val weekStart = today - 6
    val perDay = HashMap<Long, Long>()
    var previous = 0L
    var late = 0L
    val lateNights = HashSet<Long>()
    val channelMs = HashMap<String, Long>()
    val channelVideos = HashMap<String, MutableSet<String>>()
    for (r in records) {
        val ms = r.watchedMs.coerceAtLeast(0)
        if (ms == 0L) continue
        val at = r.watchedAt.toEpochMilliseconds()
        val day = WatchStats.localDay(at, utcOffsetMinutes)
        when {
            day in weekStart..today -> {
                perDay[day] = (perDay[day] ?: 0L) + ms
                if (r.channelId.isNotBlank()) {
                    channelMs[r.channelId] = (channelMs[r.channelId] ?: 0L) + ms
                    channelVideos.getOrPut(r.channelId) { HashSet() } += r.videoId
                }
                val hour = WatchStats.localHour(at, utcOffsetMinutes)
                val night = when {
                    hour >= WatchStats.LATE_START_HOUR -> day
                    hour < WatchStats.LATE_END_HOUR -> day - 1
                    else -> null
                }
                if (night != null) { late += ms; lateNights += night }
            }
            day in (weekStart - 7) until weekStart -> previous += ms
        }
    }
    for ((day, ms) in incognitoMs) when (day) {
        in weekStart..today -> perDay[day] = (perDay[day] ?: 0L) + ms
        in (weekStart - 7) until weekStart -> previous += ms
    }
    val days = (weekStart..today).map { d -> DayTotal(d, WatchStats.weekday(d), perDay[d] ?: 0L) }
    val top = channelMs.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).take(topChannels)
        .map { ChannelTotal(it.key, it.value, channelVideos[it.key]?.size ?: 0) }
    return WatchStats(days, perDay[today] ?: 0L, days.sumOf { it.watchedMs }, previous, late, lateNights.size, top)
}

/** "2 h 5 min", "45 min", "under a minute", "none". */
fun formatWatchTime(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        ms <= 0 -> "none"
        minutes == 0L -> "under a minute"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
