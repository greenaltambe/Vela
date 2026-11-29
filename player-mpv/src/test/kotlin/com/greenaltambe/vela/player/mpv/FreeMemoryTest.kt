package com.greenaltambe.vela.player.mpv

import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class FreeMemoryTest {
    private val player = MutableStateFlow(PlayerState())
    private var released = 0
    private fun status(s: PlaybackStatus) { player.value = PlayerState(status = s) }

    @Test fun releasesShortlyAfterAVideoIsClosed() = runTest {
        backgroundScope.launch { FreeMemory.keepReleasing(player, 5.seconds, 60.minutes) { released++ } }
        advanceTimeBy(30.seconds); assertEquals(0, released, "nothing has played")
        status(PlaybackStatus.PLAYING); runCurrent(); status(PlaybackStatus.PAUSED); advanceTimeBy(30.seconds)
        assertEquals(0, released, "pausing is not closing")
        status(PlaybackStatus.IDLE); advanceTimeBy(4.seconds); assertEquals(0, released)
        advanceTimeBy(2.seconds); assertEquals(1, released)
    }

    @Test fun anotherVideoFollowingAtOnceIsNotAClose() = runTest {
        backgroundScope.launch { FreeMemory.keepReleasing(player, 5.seconds, 60.minutes) { released++ } }
        status(PlaybackStatus.PLAYING); runCurrent(); status(PlaybackStatus.IDLE); advanceTimeBy(1.seconds)
        status(PlaybackStatus.BUFFERING); advanceTimeBy(30.seconds)
        assertEquals(0, released)
    }

    @Test fun releasesEverySoOftenWhilePlaying() = runTest {
        backgroundScope.launch { FreeMemory.keepReleasing(player, 5.seconds, 5.minutes) { released++ } }
        status(PlaybackStatus.PLAYING); advanceTimeBy(16.minutes)
        assertEquals(3, released)
    }

    @Test fun theRealReleaseIsSafeToCall() { FreeMemory.release(); FreeMemory.release() }
}
