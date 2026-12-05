package com.greenaltambe.vela.health

import com.greenaltambe.vela.chaos.ChaosExtractor
import com.greenaltambe.vela.chaos.Fault.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.extractor.chain.ExtractorTier
import com.greenaltambe.vela.extractor.chain.TierId
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** A tier that works: one search hit and one playable stream. */
private fun good(): Extractor = object : Extractor by StubExtractor() {
    override suspend fun search(query: String, continuation: String?) = ExtractorResult.Success(Page(listOf(VideoSummary("v", "T", "c", "C"))))
    override suspend fun streams(videoId: String) = ExtractorResult.Success(StreamSet(listOf(VideoStream("https://rr.example/v", "video/mp4", "avc1", 1, 640, 360, 30)), emptyList()))
}

class ExtractorHealthTest {
    private val clock = FakeClock()

    @Test fun healthyTierPassesEveryCheckAndFailingTierShowsItsReason() = runTest {
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good()), ExtractorTier(TierId.ALT_CLIENT, ChaosExtractor(FORBIDDEN_403))), { _, _ -> 206 }, clock = clock)
        h.run()
        val (a, alt) = h.summary()
        assertTrue(a.healthy && a.lastFailure == null)
        assertFalse(alt.healthy); assertEquals("HTTP 403 page", alt.lastFailureReason)
    }

    @Test fun aSlowTierGetsOneVideoAndOnlyTheStreamChecks() = runTest {
        val calls = mutableListOf<String>()
        val slow = object : Extractor by good() {
            override suspend fun search(query: String, continuation: String?): ExtractorResult<Page<VideoSummary>> { calls += "search"; return good().search(query, continuation) }
            override suspend fun videoInfo(videoId: String): ExtractorResult<VideoInfo> { calls += "videoInfo"; return StubExtractor().videoInfo(videoId) }
            override suspend fun streams(videoId: String): ExtractorResult<StreamSet> { calls += "streams:$videoId"; return good().streams(videoId) }
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.YT_DLP, slow)), { _, _ -> 206 }, clock = clock, slowTiers = setOf(TierId.YT_DLP))
        h.run()
        assertEquals(listOf("streams:${ExtractorHealth.DefaultCanaries.first().videoId}"), calls)
        assertEquals(listOf("streams(normal)", "GET(normal)"), h.results.value.map { it.check }); assertTrue(h.summary().single().healthy)
    }

    @Test fun theAccountTierIsNeverProbed() = runTest {
        val auth = ChaosExtractor(OK)
        ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good()), ExtractorTier(TierId.AUTHENTICATED, auth)), { _, _ -> 206 }, clock = clock).run()
        assertEquals(0, auth.calls)
    }

    @Test fun aStreamUrlThatDoesNot206IsAFailureOfThatCheck() = runTest {
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good())), { _, _ -> 403 }, clock = clock)
        h.run()
        assertTrue(h.results.value.any { it.check.startsWith("GET") && !it.ok && it.detail == "HTTP 403, again after 2s: HTTP 403" })
    }

    @Test fun anEmptyStreamSetIsReportedAsPossibleSabr() = runTest {
        val noStreams = object : Extractor by good() {
            override suspend fun streams(videoId: String) = ExtractorResult.Success(StreamSet(emptyList(), emptyList()))
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, noStreams)), { _, _ -> 206 }, clock = clock)
        h.run()
        assertTrue(h.results.value.any { it.detail?.contains("SABR") == true })
    }

    @Test fun staleAfterSevenDaysAndResultsPersistThroughTheCodec() = runTest {
        val store = InMemoryHealthStore()
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good())), { _, _ -> 206 }, store, clock)
        assertTrue(h.isStale(), "never run counts as stale")
        h.run(); assertFalse(h.isStale())
        clock.advance(8.days); assertTrue(h.isStale())
        assertEquals(h.results.value, ExtractorHealth(emptyList(), { _, _ -> 0 }, store, clock).results.value)
        assertEquals(h.results.value.map { it.copy(detail = it.detail) }, HealthCodec.decode(HealthCodec.encode(h.results.value)))
    }

    @Test fun ageAloneNeverWarns() {
        // Counted from the bundled release's date (gradle/libs.versions.toml), whatever version that is.
        assertEquals(74L, NewPipeVersion.ageDays(Instant.parse("${NewPipeVersion.RELEASED}T00:00:00Z") + kotlin.time.Duration.parse("74d")))
    }

    @Test fun theShortsFeedIsCheckedOnTheTierThatHasItStartAndSequence() = runTest {
        var second: ExtractorResult<Page<VideoSummary>> = ExtractorResult.Success(Page(listOf(VideoSummary("s2", "", "", "")), null))
        val tier = object : Extractor by good() {
            override val capabilities = ExtractorCapabilities(shortsFeed = true)
            override suspend fun shortsFeed(seed: String?, continuation: String?) =
                if (continuation == null) ExtractorResult.Success(Page(listOf(VideoSummary("s1", "", "", "")), "t")) else second
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ALT_CLIENT, tier)), { _, _ -> 206 }, clock = clock)
        h.run()
        assertTrue(h.results.value.single { it.check == "shortsFeed" }.ok)
        second = ExtractorResult.Success(Page(emptyList(), null))
        h.run()
        assertEquals("no Shorts in the sequence", h.results.value.last { it.check == "shortsFeed" }.detail)
        val without = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good())), { _, _ -> 206 }, clock = clock)
        without.run()
        assertTrue(without.results.value.none { it.check == "shortsFeed" })
    }

    @Test fun channelTabsAndFilterCanariesRunOnSupportingTiers() = runTest {
        val tierWithTabs = object : Extractor by good() {
            override val capabilities = ExtractorCapabilities(channelTabs = true, channelTabFilters = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(
                ChannelLanding(
                    header = ChannelPage(channelId, "Test"),
                    tabs = listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos")),
                )
            )
            override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?) =
                if (filterOption?.label == "Oldest") {
                    ExtractorResult.Success(ChannelTabPage(items = listOf(ChannelItem.Video(VideoSummary("v_old", "Oldest", channelId, "Test")))))
                } else {
                    ExtractorResult.Success(ChannelTabPage(
                        items = listOf(ChannelItem.Video(VideoSummary("v_new", "Latest", channelId, "Test"))),
                        filters = listOf(ChannelFilterGroup(isDropdown = false, options = listOf(ChannelFilterOption("Latest", true), ChannelFilterOption("Oldest", false))))
                    ))
                }
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ALT_CLIENT, tierWithTabs)), { _, _ -> 206 }, clock = clock)
        h.run()
        assertTrue(h.results.value.any { it.check == "channelTabs" && it.ok })
        assertTrue(h.results.value.any { it.check == "channelSortOldest" && it.ok })
    }

    private fun broken() = ChaosExtractor(FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403, FORBIDDEN_403)

    @Test fun alertNeedsTwoFullFailuresInARowAndNamesTheTiers() = runTest {
        val store = InMemoryHealthStore()
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, broken()), ExtractorTier(TierId.ALT_CLIENT, broken())), { _, _ -> 206 }, store, clock)
        h.run(); assertNull(h.alert.value, "one bad run is not enough")
        clock.advance(1.days); h.run()
        val a = assertNotNull(h.alert.value)
        assertEquals(listOf(TierId.ANONYMOUS, TierId.ALT_CLIENT), a.failingTiers); assertNull(a.lastGood)
        assertTrue("Playback may be broken" in a.message() && "never" in a.message())
        // survives a restart
        assertNotNull(ExtractorHealth(emptyList(), { _, _ -> 0 }, store, clock).alert.value)
    }

    @Test fun oneWorkingTierMeansNoAlertAndRecoveryClearsIt() = runTest {
        val flaky = object : Extractor by good() { var broken = true
            override suspend fun streams(videoId: String) = if (broken) ExtractorResult.Failure(ExtractorError.Blocked("403")) else ExtractorResult.Success(StreamSet(listOf(VideoStream("https://rr.example/v", "video/mp4", "avc1", 1, 640, 360, 30)), emptyList()))
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, flaky), ExtractorTier(TierId.ALT_CLIENT, good())), { _, _ -> 206 }, clock = clock)
        h.run(); h.run(); assertNull(h.alert.value, "alt client still works")
        val h2 = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, flaky)), { _, _ -> 206 }, clock = clock)
        h2.run(); h2.run(); assertNotNull(h2.alert.value)
        flaky.broken = false; h2.run(); assertNull(h2.alert.value)
    }

    @Test fun anEarly403ThatPassesAfterTheWaitIsOkAndBothAttemptsAreLogged() = runTest {
        var calls = 0
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good())), { _, _ -> if (++calls == 1) 403 else 206 }, clock = clock)
        h.run()
        val get = h.results.value.single { it.check.startsWith("GET") && it.detail != null }
        assertTrue(get.ok && "first attempt HTTP 403" in get.detail!!, get.detail)
    }

    @Test fun statusComesFromTheLatestRunOnlyAndOlderRunsGoToHistory() = runTest {
        var code = 403
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, good())), { _, _ -> code }, clock = clock)
        h.run(); clock.advance(1.days); code = 206; h.run()
        val t = h.summary().single()
        assertTrue(t.healthy, "the older failing run does not make the tier failing"); assertNull(t.lastFailure)
        assertEquals(1, t.runs.size); assertTrue(t.runs.single().any { !it.ok })
    }

    @Test fun codecReadsRowsSavedBeforeRunsExisted() {
        val old = "ANONYMOUS|GET(x)|0|12|1700000000000|HTTP 403"
        val r = HealthCodec.decode(old).single()
        assertEquals("HTTP 403", r.detail); assertEquals(0L, r.run)
        assertEquals(r.copy(run = 5), HealthCodec.decode(HealthCodec.encode(listOf(r.copy(run = 5)))).single())
    }

    @Test fun theOsAlertFiresOncePerFailureStreakAndAgainAfterARecovery() = runTest {
        val sent = mutableListOf<HealthAlert>()
        val flaky = object : Extractor by good() { var broken = true
            override suspend fun streams(videoId: String) = if (broken) ExtractorResult.Failure(ExtractorError.Blocked("403")) else ExtractorResult.Success(StreamSet(listOf(VideoStream("https://rr.example/v", "video/mp4", "avc1", 1, 640, 360, 30)), emptyList()))
        }
        val h = ExtractorHealth(listOf(ExtractorTier(TierId.ANONYMOUS, flaky)), { _, _ -> 206 }, clock = clock, onAlert = { sent += it })
        h.run(); assertEquals(0, sent.size, "one bad run is not enough")
        h.run(); assertEquals(1, sent.size)
        h.run(); h.run(); assertEquals(1, sent.size, "the streak going on does not notify again")
        flaky.broken = false; h.run()
        flaky.broken = true; h.run(); h.run(); assertEquals(2, sent.size, "a new streak notifies again")
    }
}

