package com.greenaltambe.vela.home

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Lets Home go before the account's background work at start (the session check, reading the history and the playlists): requests of an account are
 * spaced seconds apart, so whichever comes first makes the others wait.
 */
class HomeFirst(private val longest: Duration = 15.seconds) {
    private val done = CompletableDeferred<Unit>()
    /** Home has its first answer, whatever it was, or shows a page that needs none. */
    fun answered() { done.complete(Unit) }
    /** Returns once Home was [answered], or after [longest]: Home may not even be open. */
    suspend fun await() { withTimeoutOrNull(longest) { done.await() } }
}
