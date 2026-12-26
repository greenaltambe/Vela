package com.greenaltambe.vela.extractor.newpipe

import com.greenaltambe.vela.extractor.ExtractorResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * One lookup for everyone who wants the same thing at about the same time: the video page asks for the details and for the related videos, and both are
 * in one answer. A success is handed out for [keepFor]; a failure is never kept, so "Try again" asks again. A caller that goes away does not take the
 * lookup from the others; when the last one goes, the lookup is stopped.
 */
internal class SharedLookup<T>(
    private val keepFor: Duration = 1.minutes,
    private val maxKept: Int = 6,
    private val time: TimeSource = TimeSource.Monotonic,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private class Flight<T>(val answer: Deferred<ExtractorResult<T>>) { var waiting = 0; var keptSince: TimeMark? = null }
    private val flights = LinkedHashMap<Any, Flight<T>>()

    /** The answer for [key], from [load] unless one is on its way or kept. With [keep] false it is shared only while it is on its way. */
    suspend fun get(key: Any, keep: Boolean = true, load: suspend () -> ExtractorResult<T>): ExtractorResult<T> {
        val flight = synchronized(flights) {
            flights.values.removeAll { f -> f.keptSince?.let { it.elapsedNow() >= keepFor } == true }
            flights.getOrPut(key) { Flight(scope.async(start = CoroutineStart.LAZY) { load() }) }.also { it.waiting++ }
        }
        try {
            val result = flight.answer.await()
            if (keep && result is ExtractorResult.Success) synchronized(flights) { if (flight.keptSince == null) flight.keptSince = time.markNow() }
            return result
        } finally {
            synchronized(flights) {
                flight.waiting--
                if (flight.waiting == 0 && flight.keptSince == null) {
                    if (flights[key] === flight) flights.remove(key)
                    flight.answer.cancel()
                }
                // The oldest go first; one that is still being waited for stays.
                val old = flights.entries.filter { it.value.keptSince != null && it.value.waiting == 0 }
                old.take((flights.size - maxKept).coerceAtLeast(0)).forEach { flights.remove(it.key) }
            }
        }
    }
}
