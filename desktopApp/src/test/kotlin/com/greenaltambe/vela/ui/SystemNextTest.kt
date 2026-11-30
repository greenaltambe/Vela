package com.greenaltambe.vela.ui

import com.greenaltambe.vela.player.SessionState
import com.greenaltambe.vela.ui.nav.skipToNext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** "Next" from the system's media controls: no page is drawing, so it has to start the player itself. */
class SystemNextTest {
    private fun onMain(block: suspend () -> Unit) = runBlocking { withContext(Dispatchers.Main.immediate) { withTimeout(20_000) { block() } } }
    private fun Fixture.playingId() = (services.player!!.session.state.value as? SessionState.Ready)?.videoId

    private fun Fixture.play(index: Int) {
        val v = FakeData.videos[index]
        navigator.replaceWithVideo(v)
        services.player!!.session.start(v.id, v)
    }

    @Test fun theQueueComesFirstThenRelatedVideos() = onMain {
        val f = buildFixture(withDownloads = false)
        f.navigator.playAll(listOf(FakeData.videos[0], FakeData.videos[3]))
        f.services.player!!.session.start(FakeData.videos[0].id, FakeData.videos[0])
        f.services.skipToNext(f.navigator)
        assertEquals(FakeData.videos[3].id, f.navigator.nowPlaying?.id)
        assertEquals(FakeData.videos[3].id, f.playingId(), "loaded when it returns")
        // The queue is empty now: the first related video that is not this one and not a Short.
        val related = FakeData.videos.take(6).first { it.id != FakeData.videos[3].id && !it.isShort }
        f.services.skipToNext(f.navigator)
        assertEquals(related.id, f.navigator.nowPlaying?.id)
        assertEquals(related.id, f.playingId())
    }

    @Test fun nothingPlayingOrAnotherVideoInThePlayerDoesNothing() = onMain {
        val f = buildFixture(withDownloads = false)
        f.services.skipToNext(f.navigator)
        assertNull(f.navigator.nowPlaying)
        f.play(0)
        // A Short took the one player; the navigator is still on the earlier video.
        f.services.player!!.session.start("short", FakeData.videos[4])
        f.services.skipToNext(f.navigator)
        assertEquals(FakeData.videos[0].id, f.navigator.nowPlaying?.id)
        assertEquals("short", f.playingId())
    }
}
