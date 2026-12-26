package com.greenaltambe.vela.library

import com.greenaltambe.vela.data.AccountWatchedEntry
import com.greenaltambe.vela.data.WatchRecord
import kotlin.test.*
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** One list out of this device's watches and the YouTube account's. */
class HistoryMergeTest {
    private val midnight = Instant.parse("2026-03-10T00:00:00Z")
    private var ids = 0L
    private fun here(id: String, at: Instant) = WatchRecord(++ids, "g", id, "UC", "T $id", at, 1, 2, 1)
    /** As the sync stores them: from the end of the day back, a millisecond apart. */
    private fun account(daysAgo: Int, vararg videos: String) = videos.mapIndexed { i, id -> AccountWatchedEntry(id, "T $id", "UC", 50, midnight + 1.days - daysAgo.days - (1 + i).milliseconds) }
    private fun List<WatchRecord>.names() = map { it.videoId + if (it.fromAccount) "*" else "" }

    @Test fun withoutAnAccountTheListIsThisDevices() {
        val local = listOf(here("a", midnight)); assertSame(local, mergeHistory(local, emptyList(), 0))
    }

    @Test fun daysInterleaveAndAVideoOfBothIsListedOnce() {
        val local = listOf(here("a", midnight + 10.hours), here("b", midnight - 10.hours))
        assertEquals(listOf("x*", "a", "b", "y*"), mergeHistory(local, account(0, "x", "a") + account(1, "b", "y"), 0).names())
    }

    @Test fun withinADayYouTubesOrderHoldsAroundWhatWasWatchedHere() {
        val local = listOf(here("late", midnight + 20.hours), here("early", midnight + 2.hours))
        assertEquals(listOf("late", "x*", "early", "y*"), mergeHistory(local, account(0, "late", "x", "early", "y"), 0).names())
    }

    @Test fun aVideoWatchedAgainElsewhereStandsOnBothDaysAndAnOlderAccountWatchAddsNothing() {
        assertEquals(listOf("a*", "a"), mergeHistory(listOf(here("a", midnight - 5.hours)), account(0, "a"), 0).names())
        assertEquals(listOf("a"), mergeHistory(listOf(here("a", midnight + 5.hours)), account(1, "a"), 0).names())
    }

    @Test fun anEntryNeverLeavesItsDay() {
        val merged = mergeHistory(listOf(here("a", midnight)), account(0, "a", "x", "y"), 0)
        assertTrue(merged.all { it.watchedAt >= midnight }); assertEquals(3, merged.size)
        assertEquals(3, merged.map { it.id }.distinct().size)
    }
}
