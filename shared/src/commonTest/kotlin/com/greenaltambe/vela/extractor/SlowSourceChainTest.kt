package com.greenaltambe.vela.extractor

import com.greenaltambe.vela.core.settings.AccountFallbackMode
import com.greenaltambe.vela.extractor.chain.*
import com.greenaltambe.vela.privacy.PrivateRequest
import com.greenaltambe.vela.privacy.isPrivateRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.*

/** A source that hangs holds a request up for a few seconds, not for its own time limit of up to a minute. */
@OptIn(ExperimentalCoroutinesApi::class)
class SlowSourceChainTest {
    private val log = DiagnosticsLog()
    private var stopped = 0
    private var private = false

    /** Answers after [ms], or never when it is null. */
    private fun source(name: String, ms: Long?, error: ExtractorError? = null) = object : Extractor by StubExtractor() {
        var calls = 0
        private suspend fun <T> after(value: T): ExtractorResult<T> {
            calls++; private = isPrivateRequest()
            try { if (ms == null) awaitCancellation() else delay(ms) } catch (e: CancellationException) { stopped++; throw e }
            return error?.let { ExtractorResult.Failure(it) } ?: ExtractorResult.Success(value)
        }
        override suspend fun streams(videoId: String) = after(StreamSet(emptyList(), emptyList(), client = name))
        override suspend fun search(query: String, continuation: String?) = after(Page<VideoSummary>(emptyList()))
    }

    private fun chain(vararg sources: Pair<TierId, Extractor>) = FallbackChain(
        sources.map { (id, e) -> ExtractorTier(id, e) }, { AccountFallbackMode.ONLY_ON_FAILURE }, log, signedInAccount = { "google:ab12cd" }, tierOrder = { TierOrder.Default },
    )
    private suspend fun Extractor.client() = assertIs<ExtractorResult.Success<StreamSet>>(streams("x")).value.client

    @Test fun aHangingSourceGivesWayAfterFiveSecondsAndIsStopped() = runTest {
        assertEquals("alt", chain(TierId.ANONYMOUS to source("newpipe", null), TierId.ALT_CLIENT to source("alt", 300)).client())
        assertEquals(5_300, currentTime)
        testScheduler.runCurrent(); assertEquals(1, stopped)
    }

    @Test fun aSlowSourceThatAnswersFirstStillServes() = runTest {
        assertEquals("newpipe", chain(TierId.ANONYMOUS to source("newpipe", 7_000), TierId.ALT_CLIENT to source("alt", 9_000)).client())
        assertEquals(7_000, currentTime)
    }

    @Test fun aSlowSourceIsWaitedForWhenTheNextOneFails() = runTest {
        assertEquals("newpipe", chain(TierId.ANONYMOUS to source("newpipe", 8_000), TierId.ALT_CLIENT to source("alt", 100, ExtractorError.Unplayable("no"))).client())
        assertEquals(8_000, currentTime)
    }

    @Test fun theAccountIsNotAskedWhileAnotherSourceMayStillAnswer() = runTest {
        val account = source("account", 100)
        assertEquals("newpipe", chain(TierId.ANONYMOUS to source("newpipe", 20_000), TierId.AUTHENTICATED to account).client())
        assertEquals(0, account.calls)
    }

    @Test fun aFastSourceIsNeverDoubled() = runTest {
        val alt = source("alt", 100)
        assertEquals("newpipe", chain(TierId.ANONYMOUS to source("newpipe", 4_000), TierId.ALT_CLIENT to alt).client())
        assertEquals(0, alt.calls)
    }

    @Test fun aLaterPageStaysWithItsSource() = runTest {
        val alt = source("alt", 100)
        assertIs<ExtractorResult.Success<*>>(chain(TierId.ANONYMOUS to source("newpipe", 9_000), TierId.ALT_CLIENT to alt).search("boats", "more"))
        assertEquals(0, alt.calls)
    }

    @Test fun leavingStopsEverySource() = runTest {
        val job = launch { chain(TierId.ANONYMOUS to source("newpipe", null), TierId.ALT_CLIENT to source("alt", null)).streams("x") }
        delay(6_000); job.cancel(); testScheduler.runCurrent()
        assertEquals(2, stopped)
    }

    @Test fun theIncognitoMarkReachesTheSource() = runTest {
        withContext(PrivateRequest) { chain(TierId.ANONYMOUS to source("newpipe", 10)).streams("x") }
        assertTrue(private)
    }
}
