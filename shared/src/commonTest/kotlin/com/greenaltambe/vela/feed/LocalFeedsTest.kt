package com.greenaltambe.vela.feed

import com.greenaltambe.vela.backup.BackupService
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.data.WatchRecord
import com.greenaltambe.vela.extractor.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class LocalFeedsTest {
    private val now = Instant.fromEpochSeconds(1_800_000_000)
    private val clock = object : Clock { override fun now() = now }
    private fun video(id: String, channel: String = "UCa", title: String = "Video $id", seconds: Long? = 600, daysOld: Int? = 1, live: Boolean = false, short: Boolean = false, text: String? = null) =
        VideoSummary(id, title, channel, "Channel $channel", durationSeconds = seconds, uploadedAt = daysOld?.let { now - it.days }, publishedText = text, isLive = live, isShort = short)
    private fun LocalFeed.passes(v: VideoSummary, watched: Set<String> = emptySet()) = allows(v, now) { it.id in watched }

    @Test fun everyRuleKeepsOutWhatItShouldAndWhatItCannotCheck() {
        val any = LocalFeed(name = "a")
        assertTrue(any.passes(video("v")))
        assertFalse(any.passes(video("s", short = true)))
        assertFalse(any.copy(exclude = setOf("UCa")).passes(video("v")))
        assertFalse(any.copy(include = setOf("UCb")).passes(video("v")))
        val length = any.copy(minMinutes = 10, maxMinutes = 20)
        assertTrue(length.passes(video("v", seconds = 600))); assertTrue(length.passes(video("v", seconds = 1200)))
        for (s in listOf(599L, 1201L, null)) assertFalse(length.passes(video("v", seconds = s)), "$s")
        val fresh = any.copy(newerThanDays = 7)
        assertTrue(fresh.passes(video("v", daysOld = 7))); assertFalse(fresh.passes(video("v", daysOld = 8))); assertFalse(fresh.passes(video("v", daysOld = null)))
        assertTrue(fresh.passes(video("v", daysOld = null, text = "3 days ago"))); assertFalse(fresh.passes(video("v", daysOld = null, text = "Streamed 2 years ago")))
        assertTrue(fresh.passes(video("v", daysOld = null, seconds = null, live = true)), "live is now")
        val old = any.copy(olderThanDays = 30)
        assertTrue(old.passes(video("v", daysOld = null, text = "2 months ago"))); assertFalse(old.passes(video("v", daysOld = 3)))
        assertFalse(any.copy(liveOnly = true).passes(video("v"))); assertTrue(any.copy(liveOnly = true).passes(video("v", live = true)))
        assertFalse(any.copy(hideWatched = true).passes(video("v"), watched = setOf("v")))
    }

    @Test fun wordsIgnoreCaseAndAccentsInTitlesAndChannelNames() {
        val feed = LocalFeed(name = "a", words = listOf("pokemon", "end game"))
        assertTrue(feed.mentions(video("1", title = "Best POKÉMON moments")))
        assertTrue(feed.mentions(video("2", title = "An End Game study")))
        assertTrue(LocalFeed(name = "a", words = listOf("channel uca")).mentions(video("3")))
        assertFalse(feed.mentions(video("4", title = "Games that end")))
    }

    @Test fun rulesThatCouldNeverMatchAreSaid() {
        assertNull(LocalFeed(name = "a", minMinutes = 5, maxMinutes = 5).contradiction())
        assertNotNull(LocalFeed(name = "a", minMinutes = 6, maxMinutes = 5).contradiction())
        assertNotNull(LocalFeed(name = "a", newerThanDays = 7, olderThanDays = 30).contradiction())
        assertNull(LocalFeed(name = "a", newerThanDays = 365, olderThanDays = 30).contradiction())
        assertNotNull(LocalFeed(name = "a", include = setOf("x"), exclude = setOf("x")).contradiction())
    }

    @Test fun feedsAreKeptInOrderPerAccountAndBackedUp() {
        val store = InMemorySettingsStore(); val feeds = LocalFeeds(store, "local")
        val a = feeds.save(LocalFeed(name = "  Tabs\tand \"quotes\"  ", words = listOf(" a ", "A", "", "b, c")))!!
        val b = feeds.save(LocalFeed(name = "Second"))!!
        assertEquals("Tabs\tand \"quotes\"", a.name); assertEquals(listOf("a", "b, c"), a.words)
        assertNull(feeds.save(LocalFeed(name = "second"))); assertNull(feeds.save(LocalFeed(name = " "))); assertNull(feeds.save(a.copy(name = "Second")))
        assertEquals("Renamed", feeds.save(a.copy(name = "Renamed"))!!.name)
        feeds.move(b.id, -1); feeds.move(b.id, -1)
        assertEquals(listOf("Second", "Renamed"), LocalFeeds(store, "local").all().map { it.name })
        val before = feeds.all(); feeds.delete(b.id); assertEquals(1, feeds.all().size); feeds.restore(before); assertEquals(before, feeds.all())
        assertEquals(emptyList(), LocalFeeds(store, "google:1").all())
        assertTrue(BackupService.backedUp("feeds.local.local"))
    }

    // ---- where the videos come from ----

    private class Source(val results: Map<String, List<VideoSummary>?>, val channels: Map<String, List<VideoSummary>> = emptyMap()) : Extractor by StubExtractor() {
        val asked = mutableListOf<String>()
        override suspend fun search(query: String, continuation: String?): ExtractorResult<Page<VideoSummary>> {
            asked += query
            val found = results[query] ?: return ExtractorResult.Failure(ExtractorError.Network("offline"))
            return ExtractorResult.Success(Page(found, null))
        }
        override suspend fun channelVideos(channelId: String, continuation: String?): ExtractorResult<Page<VideoSummary>> {
            asked += channelId
            return ExtractorResult.Success(Page(channels[channelId].orEmpty(), null))
        }
    }

    private fun watch(id: String, title: String) = WatchRecord(1, "local", id, "UCa", title, now, 10, 600_000, 10)
    private fun source(x: Source, uploads: List<VideoSummary> = emptyList(), past: List<WatchRecord> = emptyList(), private: Boolean = false) =
        LocalFeedSource(x, { uploads }, { past }, { { v: VideoSummary -> v.id == "seen" } }, clock, { private })

    @Test fun aWordFeedMergesSearchSubscriptionsAndHistoryNewestFirstWithoutRepeats() = runTest {
        val x = Source(mapOf("chess" to listOf(video("found", daysOld = 3), video("both", daysOld = 9, title = "from search"))))
        val uploads = listOf(video("both", daysOld = 2, title = "chess again"), video("other", title = "cooking"))
        val result = source(x, uploads, listOf(watch("past", "Old chess game"), watch("no", "gardening"))).load(LocalFeed(name = "a", words = listOf("chess")))
        assertEquals(listOf("both", "found", "past"), result.videos.map { it.id }, "newest first, undated last")
        assertEquals("chess again", result.videos.first().title, "the subscription's copy wins")
        assertFalse(result.failed)
    }

    @Test fun aFeedWithoutWordsIsTheSubscriptionsAndChosenChannelsAreRead() = runTest {
        val x = Source(emptyMap(), mapOf("UCz" to listOf(video("z1", channel = "", daysOld = 5))))
        val uploads = listOf(video("a1", seconds = 3_600), video("a2", seconds = 60))
        assertEquals(listOf("a1"), source(x, uploads, listOf(watch("past", "Anything"))).load(LocalFeed(name = "long", minMinutes = 30)).videos.map { it.id })
        assertTrue(x.asked.isEmpty(), "no request of its own")
        assertEquals(listOf("z1"), source(x, uploads).load(LocalFeed(name = "z", include = setOf("UCz"))).videos.map { it.id })
        assertEquals(listOf("UCz"), x.asked)
    }

    @Test fun aSearchThatFailsIsSaidAndIncognitoAsksNothing() = runTest {
        val x = Source(mapOf("ok" to listOf(video("1"), video("seen")), "bad" to null))
        val feed = LocalFeed(name = "a", words = listOf("ok", "bad"), hideWatched = true)
        val result = source(x).load(feed)
        assertEquals(listOf("1"), result.videos.map { it.id }); assertTrue(result.failed)
        x.asked.clear()
        assertEquals(emptyList(), source(x, listOf(video("u")), private = true).load(feed).videos)
        assertTrue(x.asked.isEmpty())
    }
}
