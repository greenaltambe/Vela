package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

/** "Mark as watched" on the account: a signed-in player request for the tracking addresses, then a playback ping and one final watch-time ping. */
class MarkWatchedTest {
    private class FixedClock(val at: Instant = Instant.fromEpochSeconds(1_700_000_000)) : Clock { override fun now() = at }
    private val clock = FixedClock()
    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore()))
    private val urls = java.util.Collections.synchronizedList(mutableListOf<String>())
    private var playerAnswer = """{"videoDetails":{"lengthSeconds":"212"},"playbackTracking":{"videostatsPlaybackUrl":{"baseUrl":"https://s.youtube.com/api/stats/playback?docid=v1&ei=E&ptk=P&cpn=old"},"videostatsWatchtimeUrl":{"baseUrl":"https://s.youtube.com/api/stats/watchtime?docid=v1&ei=E&ptk=P"}}}"""
    private val transport = FakeTransport { _, url, _, body ->
        urls += url
        if ("/player" in url) RawResponse(200, if (hasPlayerDay(body)) playerAnswer else RELOAD_ANSWER, emptyMap(), "") else RawResponse(204, "", emptyMap(), "")
    }
    private val registry = GovernorRegistry(clock, { GovernorLimits(minSpacingMs = 0) }, sleeper = {})
    private val actions = InnertubeAccountActions(accounts, registry, transport, WebClient("WEB", "2.0", "en", "US", "UA"), clock)
    private fun signIn() = accounts.addGoogle(GoogleIdentity("T", "t@example.com", null, "UCx"), CookieJar(listOf(Cookie("SID", "sid", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/12345", ".youtube.com"))))
    private fun q(url: String, name: String) = url.substringAfter('?').split('&').filter { it.startsWith("$name=") }.map { it.substringAfter('=') }

    @Test fun signedInItSendsThePlayerRequestThenAPlaybackPingThenOneFinalWatchtimePingCoveringTheWholeVideo() = runBlocking {
        signIn()
        assertEquals(ActionResult.Ok, actions.markWatched("v1", 0))
        assertEquals(3, urls.size, "player, playback, watchtime: $urls")
        assertTrue(transport.calls.all { it.third["User-Agent"] == "UA" }, "every request is the same browser")
        assertTrue("/youtubei/v1/player" in urls[0])
        val (playback, watchtime) = urls[1] to urls[2]
        assertTrue("/stats/playback" in playback && "/stats/watchtime" in watchtime)
        assertEquals(listOf("212.000"), q(playback, "len"), "the length comes from the player answer when the caller does not know it")
        assertEquals(1, q(playback, "cpn").size, "YouTube's own cpn is replaced, not repeated")
        assertEquals(q(playback, "cpn"), q(watchtime, "cpn"), "one viewing")
        assertEquals(listOf("0.000"), q(watchtime, "st")); assertEquals(listOf("212.000"), q(watchtime, "et"))
        assertEquals(listOf("212.000"), q(watchtime, "cmt")); assertEquals(listOf("1"), q(watchtime, "final"))
        assertEquals(listOf("v1"), q(watchtime, "docid"), "YouTube's own parameters stay")
    }

    @Test fun aKnownLengthIsUsedAsGiven() = runBlocking {
        signIn()
        actions.markWatched("v1", 90_500)
        assertEquals(listOf("90.500"), q(urls[2], "et"))
    }

    @Test fun notSignedInNothingIsSentAndTheAnswerIsLocalOnly() = runBlocking {
        assertEquals(ActionResult.LocalOnly, actions.markWatched("v1", 0))
        assertTrue(urls.isEmpty())
    }

    @Test fun withoutTrackingAddressesItFailsWithAReasonAndSendsNoPing() = runBlocking {
        signIn()
        playerAnswer = """{"playabilityStatus":{"status":"ERROR"}}"""
        val r = actions.markWatched("v1", 0)
        assertTrue(r is ActionResult.Failed && "no tracking address" in r.message, "$r")
        assertEquals(1, urls.size)
    }
}
