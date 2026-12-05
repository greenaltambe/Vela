package com.greenaltambe.vela.wellbeing

import com.greenaltambe.vela.data.WatchRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class WatchStatsTest {
    private val min = 60_000L
    private val hour = 60 * min
    // Wednesday 2026-12-02 12:00 UTC.
    private val now = Instant.parse("2026-12-02T12:00:00Z")
    private var id = 0L
    private fun w(at: String, ms: Long, channel: String = "UC1", video: String = "v${id + 1}") =
        WatchRecord(++id, "local", video, channel, "t", Instant.parse(at), 0, 0, ms)

    @Test fun daysTodayAndTheWeekAddUpTheTimeReallyPlayed() {
        val s = watchStats(listOf(
            w("2026-12-02T09:00:00Z", 30 * min),            // today
            w("2026-12-01T20:00:00Z", hour),                 // yesterday
            w("2026-11-26T10:00:00Z", 10 * min),             // 6 days ago: still this week
            w("2026-11-25T10:00:00Z", 20 * min),             // 7 days ago: the week before
            w("2026-11-18T10:00:00Z", 99 * min),             // 14 days ago: neither
        ), now, utcOffsetMinutes = 0)
        assertEquals(listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed"), s.days.map { it.label })
        assertEquals(30 * min, s.todayMs)
        assertEquals(100 * min, s.weekMs)
        assertEquals(20 * min, s.previousWeekMs)
        assertEquals(10 * min, s.days.first().watchedMs)
    }

    @Test fun lateNightIsElevenToFiveAndAfterMidnightBelongsToTheNightBefore() {
        val s = watchStats(listOf(
            w("2026-11-30T23:30:00Z", 20 * min),   // Monday night
            w("2026-12-01T00:40:00Z", 15 * min),   // still Monday night
            w("2026-12-01T04:59:00Z", 5 * min),    // still Monday night
            w("2026-12-01T05:00:00Z", 50 * min),   // morning: not late
            w("2026-12-01T23:10:00Z", 10 * min),   // Tuesday night
        ), now, utcOffsetMinutes = 0)
        assertEquals(50 * min, s.lateNightMs)
        assertEquals(2, s.lateNights)
    }

    @Test fun theViewersTimeZoneDecidesTheDayAndTheHour() {
        // 22:30 UTC is 00:30 the next day at UTC+2: late at night, and on Wednesday.
        val s = watchStats(listOf(w("2026-12-01T22:30:00Z", 30 * min)), now, utcOffsetMinutes = 120)
        assertEquals(30 * min, s.todayMs)
        assertEquals(30 * min, s.lateNightMs)
    }

    @Test fun topChannelsByTimeWithHowManyVideos() {
        val s = watchStats(listOf(
            w("2026-12-02T09:00:00Z", 10 * min, "A", "a1"), w("2026-12-02T09:10:00Z", 10 * min, "A", "a2"), w("2026-12-02T09:20:00Z", 5 * min, "A", "a1"),
            w("2026-12-02T10:00:00Z", 40 * min, "B", "b1"),
            w("2026-12-02T11:00:00Z", 1 * min, "", "x"),        // no channel: counts in totals, not in the list
        ), now, utcOffsetMinutes = 0, topChannels = 5)
        assertEquals(listOf("B", "A"), s.topChannels.map { it.channelId })
        assertEquals(listOf(40 * min, 25 * min), s.topChannels.map { it.watchedMs })
        assertEquals(listOf(1, 2), s.topChannels.map { it.videos })
        assertEquals(66 * min, s.todayMs)
    }

    @Test fun sinceReachesBackToTheStartOfTheWeekBefore() {
        assertEquals(Instant.parse("2026-11-19T00:00:00Z"), WatchStats.since(now, 0))
        assertEquals(Instant.parse("2026-11-18T22:00:00Z"), WatchStats.since(now, 120))
    }

    @Test fun watchTimeReadsAsWords() {
        assertEquals("none", formatWatchTime(0))
        assertEquals("under a minute", formatWatchTime(30_000))
        assertEquals("45 min", formatWatchTime(45 * min))
        assertEquals("2 h", formatWatchTime(2 * hour))
        assertEquals("2 h 5 min", formatWatchTime(2 * hour + 5 * min))
    }

    @Test fun incognitoTimeAddsToTheDaysButNoChannel() {
        val today = WatchStats.localDay(now.toEpochMilliseconds(), 0)
        val s = watchStats(emptyList(), now, 0, incognitoMs = mapOf(today to 20 * min, today - 3 to 10 * min, today - 8 to 5 * min, today - 30 to hour))
        assertEquals(20 * min, s.todayMs)
        assertEquals(30 * min, s.weekMs)
        assertEquals(5 * min, s.previousWeekMs)
        assertTrue(s.topChannels.isEmpty())
    }
}
