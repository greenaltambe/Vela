package com.greenaltambe.vela.library

import com.greenaltambe.vela.data.CacheMaintenance
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import com.greenaltambe.vela.extractor.FakeClock
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.home.SavedHome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class SavedHomeTest {
    private val db = createDatabase(JvmDatabaseDriverFactory(null))
    private val clock = FakeClock()
    private val home = SavedHome(db, "a1", clock)
    private val video = VideoSummary("v1", "A boat", "UC1", "Boats", "https://i/t.jpg", 61, 5, publishedText = "2 days ago", watchedPercent = 40, notInterestedToken = "secret")

    @Test fun theListComesBackWithoutYouTubesTokens() {
        home.save("US", listOf(video))
        assertEquals(listOf(video.copy(notInterestedToken = null)), home.load("US").videos.items)
        assertEquals(null, home.load("US").videos.continuation)
        assertTrue("secret" !in db.apiCacheQueries.selectEntry(SavedHome.key("a1")).executeAsOne().body)
    }

    @Test fun itIsForOneAccountAndOneRegionAndNotForever() {
        home.save("US", listOf(video))
        assertTrue(home.load("IN").isEmpty); assertTrue(SavedHome(db, "a2", clock).load("US").isEmpty)
        clock.advance(3.days); assertEquals(1, home.load("US").videos.items.size)
        clock.advance(1.days); assertTrue(home.load("US").isEmpty)
    }

    @Test fun aProfileDoesNotGetTheListOfAnother() {
        home.save("US", listOf(video))
        val other = SavedHome(db, "a1", clock, profile = "page2")
        assertTrue(other.load("US").isEmpty)
        other.save("US", listOf(video.copy(id = "v2")))
        assertEquals("v2", other.load("US").videos.items.single().id); assertTrue(home.load("US").isEmpty)
    }

    @Test fun clearingTheCacheRemovesItAndDamageIsNoList() {
        home.save("US", listOf(video)); CacheMaintenance.rebuild(db); assertTrue(home.load("US").isEmpty)
        db.apiCacheQueries.upsertEntry(SavedHome.key("a1"), 200, "{broken", clock.now().toEpochMilliseconds()); assertTrue(home.load("US").isEmpty)
    }
}
