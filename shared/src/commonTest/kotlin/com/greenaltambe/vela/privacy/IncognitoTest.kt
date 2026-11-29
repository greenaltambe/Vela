package com.greenaltambe.vela.privacy

import com.greenaltambe.vela.core.settings.AccountFallbackMode
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.extractor.chain.*
import com.greenaltambe.vela.ui.openSharedInIncognito
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

class IncognitoTest {
    private val store = InMemorySettingsStore()

    // ---- the switch ----

    @Test fun theSwitchSurvivesARestart() {
        IncognitoSwitch(store).set(true)
        assertTrue(IncognitoSwitch(store).on, "a restarted app must not come back recording")
        IncognitoSwitch(store).set(false)
        assertFalse(IncognitoSwitch(store).on)
    }

    @Test fun listenersRunBeforeTheFlagFlips() {
        val switch = IncognitoSwitch(store)
        val seen = mutableListOf<String>()
        val remove = switch.listen(object : IncognitoSwitch.Listener {
            override fun beforeOn() { seen += "beforeOn ${switch.on}" }
            override fun beforeOff() { seen += "beforeOff ${switch.on}" }
        })
        switch.set(true); switch.set(true); switch.set(false); remove(); switch.set(true)
        assertEquals(listOf("beforeOn false", "beforeOff true"), seen)
    }

    @Test fun comingBackAfterAWhileAsksAndNeverSwitches() {
        val switch = IncognitoSwitch(store).also { it.set(true) }
        val away = 31.minutes.inWholeMilliseconds
        switch.leftApp(0); switch.returned(away - 2.minutes.inWholeMilliseconds) { false }
        assertFalse(switch.askStay, "a short absence")
        switch.leftApp(0); switch.returned(away) { true }
        assertFalse(switch.askStay, "something is playing")
        switch.leftApp(0); switch.returned(away) { false }
        assertTrue(switch.askStay); assertTrue(switch.on)
        switch.stay(); assertFalse(switch.askStay); assertTrue(switch.on)
        switch.returned(away * 5) { false }
        assertFalse(switch.askStay, "asked once per absence")
    }

    @Test fun nothingIsAskedWhenIncognitoIsOffOrThePlayerIsNotConsulted() {
        val switch = IncognitoSwitch(store)
        switch.leftApp(0); switch.returned(60.minutes.inWholeMilliseconds) { error("not needed while off") }
        assertFalse(switch.askStay)
    }

    @Test fun aLinkSharedIntoIncognitoTurnsItOnAndAsksNothing() {
        val switch = IncognitoSwitch(store)
        val navigator = com.greenaltambe.vela.ui.nav.Navigator()
        val remove = switch.listen(com.greenaltambe.vela.ui.incognitoPages(navigator, com.greenaltambe.vela.ui.screens.HomeFeedStore()))
        val long = 60.minutes.inWholeMilliseconds
        navigator.addToQueue(VideoSummary("playing", "Playing", "UC", "C"))
        navigator.addToQueue(VideoSummary("queued", "Queued", "UC", "C"))
        assertEquals(1, navigator.queue.size)
        switch.leftApp(0)
        assertTrue(navigator.openSharedInIncognito(switch, "look https://www.youtube.com/channel/UCabcdefghijklmnopqrstuv"))
        switch.returned(long) { false }   // the app coming to the front, after the link was handed over
        assertTrue(switch.on); assertFalse(switch.askStay, "they have just chosen it")
        assertTrue(navigator.queue.isEmpty()); assertTrue(navigator.current is com.greenaltambe.vela.ui.nav.Route.Channel, "${navigator.current}")
        navigator.touchedIncognito = true
        switch.set(false)
        assertEquals(com.greenaltambe.vela.ui.nav.Route.Home, navigator.current)

        // Already on and asking after a long absence: a shared link answers the question. Text with no address still leaves incognito on.
        switch.set(true); switch.leftApp(0); switch.returned(long) { false }; assertTrue(switch.askStay)
        assertFalse(navigator.openSharedInIncognito(switch, "no address here"))
        assertTrue(switch.on); assertFalse(switch.askStay)
        remove()
    }

    // ---- requests ----

    /** A tier that answers [answer] and remembers that it was asked, and whether the request was marked incognito. */
    private class Tier(var answer: ExtractorError? = null) : Extractor by StubExtractor() {
        var asked = 0
        var marked = false
        override suspend fun streams(videoId: String): ExtractorResult<StreamSet> {
            asked++; marked = isPrivateRequest()
            return ExtractorResult.Failure(answer ?: ExtractorError.Network("could not reach $videoId"))
        }
        override suspend fun search(query: String, continuation: String?): ExtractorResult<Page<VideoSummary>> {
            asked++; marked = isPrivateRequest()
            return ExtractorResult.Failure(answer ?: ExtractorError.Network("no results for $query"))
        }
    }

    private val anonymous = Tier(ExtractorError.SignInRequired("sign in to confirm for SECRETID"))
    private val account = Tier()
    private val log = DiagnosticsLog()

    private fun chain(mode: AccountFallbackMode) = FallbackChain(
        listOf(ExtractorTier(TierId.ANONYMOUS, anonymous), ExtractorTier(TierId.AUTHENTICATED, account)), { mode }, log,
        signedInAccount = { "google:ab12" },
    )

    @Test fun anIncognitoRequestNeverReachesTheAccountEvenWhenItIsAlwaysUsed() = runTest {
        for (mode in AccountFallbackMode.entries) {
            val result = IncognitoExtractor(chain(mode)) { true }.streams("SECRETID")
            assertIs<ExtractorResult.Failure>(result)
        }
        assertEquals(0, account.asked)
        assertTrue(anonymous.marked)
    }

    @Test fun theFailureSaysThatIncognitoDoesNotUseTheAccount() = runTest {
        val failure = IncognitoExtractor(chain(AccountFallbackMode.ONLY_ON_FAILURE)) { true }.streams("SECRETID") as ExtractorResult.Failure
        assertTrue("Incognito does not use your account." in failure.error.message, failure.error.message)
    }

    @Test fun theLogNamesNeitherTheQueryNorTheVideo() = runTest {
        val incognito = IncognitoExtractor(chain(AccountFallbackMode.ONLY_ON_FAILURE)) { true }
        incognito.streams("SECRETID"); incognito.streamsPreferringOther("SECRETID"); incognito.search("private words")
        val lines = log.attempts.value.map { it.logLine() }
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.none { "SECRETID" in it || "private words" in it }, lines.joinToString("\n"))
        assertTrue(lines.any { "streams(incognito)" in it })
    }

    @Test fun anOrdinaryRequestIsAsBefore() = runTest {
        IncognitoExtractor(chain(AccountFallbackMode.ONLY_ON_FAILURE)) { false }.streams("SECRETID")
        assertEquals(1, account.asked)
        assertFalse(anonymous.marked)
        assertTrue(log.attempts.value.any { "SECRETID" in it.logLine() })
    }
}
