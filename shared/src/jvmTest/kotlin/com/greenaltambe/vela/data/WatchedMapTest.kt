package com.greenaltambe.vela.data

import com.greenaltambe.vela.extractor.FakeClock
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class WatchedMapTest {
    private val db = createDatabase(JvmDatabaseDriverFactory(null))
    private val clock = FakeClock()
    private var signedIn = true
    private val map = WatchedMap(db, "a1") { signedIn }
    private val history = SqlDelightWatchHistoryRepository(db)
    private val account = AccountWatchedRepository(db, "a1")

    private fun here(id: String, percent: Int, who: String = "a1") = history.begin(who, id, "UC", id, clock.now(), percent * 1_000L, 100_000, percent * 1_000L)
    private fun youTube(id: String, percent: Int?) = account.upsert(AccountWatchedEntry(id, id, "UC", percent, clock.now()))
    private fun video(id: String, reported: Int? = null) = VideoSummary(id, id, "UC", "C", watchedPercent = reported)

    @Test fun bothHistoriesCountAndNoFigureFromYouTubeIsWatched() {
        here("l95", 95); here("l40", 40); youTube("a100", 100); youTube("a30", 30); youTube("aNull", null); here("both", 20); youTube("both", 97)
        here("other", 100, who = "a2")
        assertEquals(setOf("l95", "a100", "aNull", "both"), map.now().ids(90))
        assertTrue(map.now().isWatched("a30", 30)); assertFalse(map.now().isWatched("none", 1)); assertNull(map.now().percent("other"))
        val rule = WatchedRule(map.now().ids(90), 90)
        assertTrue(rule(video("none", reported = 92)), "the listing's own figure counts too"); assertFalse(rule(video("l40", reported = 50)))
    }

    @Test fun theAccountsHistoryCountsOnlyWhileSignedIn() {
        youTube("a", 100); assertTrue(map.now().isWatched("a", 90))
        signedIn = false; assertFalse(map.now().isWatched("a", 90)); assertNull(map.now().bar(video("a")))
    }

    @Test fun theBarShowsWhereAVideoIsNow() {
        youTube("again", 100); clock.advance(30.hours); here("again", 10)
        assertEquals(0.1f, map.now().bar(video("again", reported = 100)), "started again here after it was seen on YouTube")
        here("further", 10); clock.advance(30.hours); youTube("further", 60)
        assertEquals(0.6f, map.now().bar(video("further")))
        assertEquals(0.8f, map.now().bar(video("further", reported = 80)), "the listing knows more than the last sync")
        assertEquals(0.3f, map.now().bar(video("new", reported = 30))); assertNull(map.now().bar(video("new")))
    }

    @Test fun itIsReadOnceUntilSomethingChanges() {
        here("a", 50); map.now(); map.now(); assertEquals(1, map.reads)
        here("b", 95); assertTrue(map.now().isWatched("b", 90)); assertEquals(2, map.reads)
        HistoryLibrary(db, "a1").deleteVideo("b"); assertFalse(map.now().isWatched("b", 90))
        youTube("c", 95); assertTrue(map.now().isWatched("c", 90)); account.hide("c", clock.now()); assertFalse(map.now().isWatched("c", 90))
        val undo = HistoryLibrary(db, "a1").markWatched("d", "UC", "d", 60_000, clock.now()); assertTrue(map.now().isWatched("d", 90)); undo(); assertFalse(map.now().isWatched("d", 90))
    }

    @Test fun whoFollowsItHearsOfAChange() = runBlocking {
        val seen = async { map.live(MutableStateFlow(0)).map { it.isWatched("a", 90) }.first { it } }
        here("a", 95)
        withTimeout(5.seconds) { assertTrue(seen.await()) }
    }
}
