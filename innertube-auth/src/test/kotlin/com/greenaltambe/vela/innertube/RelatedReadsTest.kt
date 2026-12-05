package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The watch page's suggestions read as the account, through the real reads class and a fake transport. The answer has the shape measured live on
 * 2026-12-05 (lockups whose view count is bare, "119K", with "119 thousand views" only in its label); ids and titles are made up.
 */
class RelatedReadsTest {
    private class FixedClock : Clock { override fun now() = Instant.fromEpochSeconds(1_700_000_000) }
    private var answer = ""
    private val bodies = mutableListOf<String>()
    private val transport = FakeTransport { _, url, _, body -> bodies += "$url ${body.orEmpty()}"; RawResponse(200, answer, emptyMap(), "") }

    private fun lockup(id: String, type: String = "LOCKUP_CONTENT_TYPE_VIDEO") = """{"lockupViewModel":{"contentType":"$type","contentId":"$id",
        "contentImage":{"thumbnailViewModel":{"image":{"sources":[{"url":"https://i.ytimg.com/vi/$id/hq.jpg"}]},
          "overlays":[{"thumbnailOverlayBadgeViewModel":{"thumbnailBadges":[{"thumbnailBadgeViewModel":{"text":"12:34"}}]}}]}},
        "metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"},"metadata":{"contentMetadataViewModel":{"metadataRows":[
          {"metadataParts":[{"text":{"content":"Channel $id"}}]},
          {"metadataParts":[{"text":{"content":"119K"},"accessibilityLabel":"119 thousand views"},{"text":{"content":"3w ago"}}]}]}}}}}}"""
    private fun watchPage(vararg items: String) = """{"contents":{"twoColumnWatchNextResults":{
        "results":{"results":{"contents":[${lockup("primary1")}]}},
        "secondaryResults":{"secondaryResults":{"results":[{"relatedChipCloudRenderer":{}},{"itemSectionRenderer":{"contents":[${items.joinToString(",")}]}}]}}}}}"""

    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore()))
    init { accounts.addGoogle(GoogleIdentity("T", "t@example.com", null, "UCx"), CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/12345", ".youtube.com")))) }
    private fun reads(perMinute: Int = 100) = InnertubeAccountReads(
        accounts, GovernorRegistry(FixedClock(), { GovernorLimits(minSpacingMs = 0, browsePerMinute = perMinute, writesPerHour = 100) }),
        transport, WebClient("WEB", "2.0", "en", "US", "UA"), FixedClock(),
    )

    @Test fun theSuggestionColumnsVideosInOrderWithTheirViews() = runBlocking<Unit> {
        answer = watchPage(lockup("r1"), lockup("PLx", "LOCKUP_CONTENT_TYPE_PLAYLIST"), lockup("now"), lockup("r2"))
        val list = reads().related("now")!!
        assertEquals(listOf("r1", "r2"), list.map { it.id }, "no playlist, not the video itself, nothing from the main column")
        assertEquals(119_000L, list[0].viewCount)
        assertEquals("3w ago", list[0].publishedText)
        assertEquals("Channel r1", list[0].channelName)
        assertEquals(754, list[0].durationSeconds)
        assertTrue(bodies.single().contains("/next?") && bodies.single().contains("\"videoId\":\"now\""), bodies.single())
    }

    @Test fun anEmptyColumnIsNoAnswer() = runBlocking {
        answer = watchPage()
        assertNull(reads().related("now"))
    }

    @Test fun aSignedOutAnswerIsNoAnswerButDoesNotSignTheAccountOut() = runBlocking {
        answer = """{"contents":{"x":{"signInEndpoint":{}}}}"""
        assertNull(reads().related("now"))
        assertEquals(AuthState.OK, accounts.active.value.authState)
    }

    /** With the browse budget used up the anonymous list must show at once: the read answers nothing rather than wait for the next minute. */
    @Test fun withTheBudgetUsedUpItAnswersNothingAtOnce() = runBlocking {
        answer = watchPage(lockup("r1"))
        val r = reads(perMinute = 1)
        assertNotNull(r.related("a"))
        val t0 = System.nanoTime()
        assertNull(r.related("b"))
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 1_000, "it waited for the budget")
        assertEquals(1, bodies.size)
    }
}
