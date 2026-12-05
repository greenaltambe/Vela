package com.greenaltambe.vela.ui.nav

import com.greenaltambe.vela.extractor.VideoSummary
import kotlin.test.*

/** "Stop after videos in a row" (W7): what the shell and the video page call when a video ends. */
class StopAfterTest {
    private fun v(id: String) = VideoSummary(id, id, "UC1", "Chan")
    private fun Navigator.endedNext(limit: Int) = advanceByItself(limit) { playNext() != null }

    @Test fun withTwoTheQueueGoesOnOnceThenHoldsTheNextAndKeepsIt() {
        val n = Navigator()
        n.playAll(listOf(v("a"), v("b"), v("c")))
        assertEquals("a", n.nowPlaying?.id); assertEquals(1, n.inARow)
        assertTrue(n.endedNext(2)); assertEquals("b", n.nowPlaying?.id); assertEquals(2, n.inARow)
        assertFalse(n.endedNext(2), "the third would make three in a row")
        assertEquals("b", n.nowPlaying?.id)
        assertEquals(listOf("c"), n.queue.map { it.id }, "nothing was taken off the queue")
        assertEquals(2, n.heldBack?.inARow)
    }

    @Test fun playNextFromTheQuestionIsTheViewersChoiceAndStartsTheCountAgain() {
        val n = Navigator()
        n.playAll(listOf(v("a"), v("b"), v("c"), v("d")))
        assertFalse(n.endedNext(1), "1: nothing starts by itself")
        n.playHeldBack()
        assertEquals("b", n.nowPlaying?.id); assertEquals(1, n.inARow); assertNull(n.heldBack)
        assertFalse(n.endedNext(1))
        n.dropHeldBack()
        assertNull(n.heldBack); assertEquals("b", n.nowPlaying?.id); assertEquals(listOf("c", "d"), n.queue.map { it.id })
    }

    @Test fun choosingAVideoYourselfStartsTheCountAgainAndDropsAQuestion() {
        val n = Navigator()
        n.playAll(listOf(v("a"), v("b"), v("c")))
        n.endedNext(3); assertEquals(2, n.inARow)
        n.endedNext(2); assertNotNull(n.heldBack)
        n.replaceWithVideo(v("x"))
        assertEquals(1, n.inARow); assertNull(n.heldBack)
    }

    @Test fun offNeverHolds() {
        val n = Navigator()
        n.playAll(listOf(v("a"), v("b"), v("c"), v("d"), v("e")))
        repeat(4) { assertTrue(n.endedNext(0)) }
        assertEquals("e", n.nowPlaying?.id); assertNull(n.heldBack)
    }
}
