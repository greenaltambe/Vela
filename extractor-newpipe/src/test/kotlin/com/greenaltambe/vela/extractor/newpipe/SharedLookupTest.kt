package com.greenaltambe.vela.extractor.newpipe

import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class SharedLookupTest {
    private val time = TestTimeSource()
    private var loads = 0
    private fun TestScope.lookup() = SharedLookup<String>(1.minutes, maxKept = 2, time = time, scope = backgroundScope)
    private suspend fun SharedLookup<String>.ask(key: String = "k", keep: Boolean = true) = get(key, keep) { loads++; ExtractorResult.Success("answer $key") }

    @Test fun aSuccessIsKeptForAWhileOnly() = runTest {
        val l = lookup()
        l.ask(); time += 59.seconds; l.ask(); assertEquals(1, loads)
        time += 2.seconds; l.ask(); assertEquals(2, loads)
        l.ask("p", keep = false); l.ask("p", keep = false); assertEquals(4, loads)
    }

    @Test fun onlyTheNewestFewAreKept() = runTest {
        val l = lookup()
        listOf("a", "b", "c").forEach { l.ask(it) }; assertEquals(3, loads)
        l.ask("c"); l.ask("b"); assertEquals(3, loads)
        l.ask("a"); assertEquals(4, loads)
    }

    @Test fun aFailureIsNotKept() = runTest {
        val l = lookup()
        repeat(2) { l.get("k") { loads++; ExtractorResult.Failure(ExtractorError.Network("off")) } }
        assertEquals(2, loads)
    }

    @Test fun oneCallerLeavingDoesNotStopTheOther() = runTest {
        val l = lookup(); val hold = CompletableDeferred<Unit>(); var stopped = false
        suspend fun wait() = l.get("k") { loads++; try { hold.await() } catch (e: kotlin.coroutines.cancellation.CancellationException) { stopped = true; throw e }; ExtractorResult.Success("late") }
        val a = async { wait() }; val b = async { wait() }; runCurrent()
        a.cancelAndJoin(); runCurrent(); assertTrue(!stopped)
        hold.complete(Unit)
        assertEquals("late", (b.await() as ExtractorResult.Success).value); assertEquals(1, loads)
    }

    @Test fun theLastCallerLeavingStopsIt() = runTest {
        val l = lookup(); var stopped = false
        val a = async { l.get("k") { try { CompletableDeferred<Unit>().await() } finally { stopped = true }; ExtractorResult.Success("") } }
        runCurrent(); a.cancelAndJoin(); runCurrent()
        assertTrue(stopped)
        l.ask(); assertEquals(1, loads, "the next caller starts afresh")
    }
}
