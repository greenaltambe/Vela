package com.greenaltambe.vela

import com.greenaltambe.vela.ui.screens.channelRhythm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChannelRhythmTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    @Test fun tooFewVideosSayNothing() = assertNull(channelRhythm(List(9) { now - it * 7 * day }, now))

    @Test fun oneAWeekIsNamedAndLastOneIsToday() {
        val r = assertNotNull(channelRhythm(List(12) { now - it * 7 * day }, now))
        assertEquals("About one a week", r.summary)
        assertEquals("Last one today", r.last)
        assertEquals(List(12) { 1 }, r.weeks)
    }

    @Test fun manyAWeek() = assertEquals("About 3 a week", channelRhythm(List(36) { now - (it / 3) * 7 * day - day }, now)?.summary)

    @Test fun aQuietChannelWithOldVideos() {
        val r = assertNotNull(channelRhythm(List(10) { now - (200 + it) * day }, now))
        assertEquals("Quiet for 12 weeks", r.summary)
        assertEquals("Last one 6 months ago", r.last)
    }
}
