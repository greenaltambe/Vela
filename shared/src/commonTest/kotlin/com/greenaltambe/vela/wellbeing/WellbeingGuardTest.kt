package com.greenaltambe.vela.wellbeing

import com.greenaltambe.vela.core.settings.BedtimeTimer
import com.greenaltambe.vela.core.settings.BreakReminder
import com.greenaltambe.vela.core.settings.DayHour
import com.greenaltambe.vela.core.settings.FocusMode
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.ShortsLimit
import com.greenaltambe.vela.core.settings.StopAfter
import com.greenaltambe.vela.core.settings.Strictness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WellbeingGuardTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val day = 24 * hour
    /** Midnight UTC of some day; the tests run at offset 0 unless they say otherwise. */
    private val midnight = 20_000 * day
    private var clockMs = midnight + 10 * hour
    private var offset = 0
    private val store = InMemorySettingsStore()
    private val settings = SettingsResolver(store)
    private fun guard() = WellbeingGuard(settings, store, { clockMs }, { offset })

    private class Player(var playing: Boolean = true, val inShorts: Boolean = false, val private: Boolean = false) {
        var timer: Int? = null
        fun state() = PlayState(playing, inShorts, private, pause = { playing = false }, startSleepTimer = { timer = it })
    }

    /** [seconds] of ticks, one a second. */
    private fun WellbeingGuard.advance(seconds: Int) { repeat(seconds) { clockMs += 1000; tick() } }

    @Test fun windowsMayRunPastMidnightAndEqualHoursAreEmpty() {
        assertTrue(LocalClock.inWindow(23 * 60 + 30, 23, 6))
        assertTrue(LocalClock.inWindow(5 * 60 + 59, 23, 6))
        assertFalse(LocalClock.inWindow(6 * 60, 23, 6))
        assertFalse(LocalClock.inWindow(12 * 60, 23, 6))
        assertTrue(LocalClock.inWindow(9 * 60, 9, 17))
        assertFalse(LocalClock.inWindow(17 * 60, 9, 17))
        assertFalse(LocalClock.inWindow(10 * 60, 10, 10))
        assertEquals(midnight + day + 6 * hour, LocalClock.windowEnd(midnight + 23 * hour + 30 * min, 0, 23, 6), "in tonight's window: tomorrow 06:00")
        assertEquals(midnight + 6 * hour, LocalClock.windowEnd(midnight + 2 * hour, 0, 23, 6), "after midnight: this morning's 06:00")
        assertEquals(midnight + 17 * hour, LocalClock.windowEnd(midnight + 10 * hour, 0, 9, 17))
    }

    @Test fun localTimeFollowsTheOffset() {
        offset = 120
        assertEquals(60, LocalClock.minuteOfDay(midnight - hour, offset), "23:00 UTC is 01:00 at UTC+2")
        assertEquals(midnight + day - 2 * hour, LocalClock.nextMidnight(midnight + 12 * hour, offset))
    }

    @Test fun remindAsksButPausesNothing() {
        settings.set(Settings.breakReminder, BreakReminder.M15)
        val g = guard(); val p = Player(); g.register(p::state)
        g.advance(15 * 60 + 2)
        val h = assertNotNull(g.hold.value)
        assertEquals(LimitKind.BREAK, h.kind); assertEquals(Strictness.REMIND, h.strictness)
        assertTrue(p.playing)
        assertTrue(g.carryOn())
        assertNull(g.hold.value)
        g.advance(10 * 60); assertNull(g.hold.value, "snoozed for 15 minutes")
        g.advance(6 * 60); assertNotNull(g.hold.value)
    }

    @Test fun delayPausesAndOffersCarryingOnAfterAWaitThatDoublesEachTime() {
        settings.set(Settings.breakReminder, BreakReminder.M15)
        settings.set(Settings.breakStrictness, Strictness.DELAY)
        val g = guard(); val p = Player(); g.register(p::state)
        g.advance(15 * 60 + 2)
        val h = assertNotNull(g.hold.value)
        assertFalse(p.playing, "Delay pauses")
        assertTrue(h.waitUntil!! - clockMs in 55_000L..60_000L, "a minute the first time")
        assertFalse(g.carryOn())
        p.playing = true; g.advance(1); assertFalse(p.playing, "playing during the wait is paused again")
        g.advance(60)
        assertTrue(g.carryOn())
        p.playing = true
        g.advance(15 * 60 + 2)
        val second = assertNotNull(g.hold.value)
        assertTrue(second.waitUntil!! - clockMs in 115_000L..120_000L, "twice as long the second time today")
    }

    @Test fun lockCannotBeAnsweredAndEndsByItself() {
        settings.set(Settings.breakReminder, BreakReminder.M15)
        settings.set(Settings.breakStrictness, Strictness.LOCK)
        val g = guard(); val p = Player(); g.register(p::state)
        g.advance(15 * 60 + 2)
        val h = assertNotNull(g.hold.value)
        assertEquals(Strictness.LOCK, h.strictness); assertFalse(p.playing)
        assertFalse(g.canCarryOn()); assertFalse(g.carryOn())
        g.stop()
        assertEquals(false, g.hold.value?.shown, "OK hides the question, the lock stays")
        p.playing = true; g.advance(1)
        assertFalse(p.playing); assertEquals(true, g.hold.value?.shown, "trying to play shows it again")
        g.advance(5 * 60)
        assertNull(g.hold.value, "the 5 minute break is over")
        p.playing = true; g.advance(60); assertNull(g.hold.value, "the count started over")
    }

    @Test fun theShortsLimitStopsOnlyShortsAndALockLastsUntilMidnight() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.M15)
        settings.set(Settings.shortsStrictness, Strictness.LOCK)
        val g = guard(); val shorts = Player(inShorts = true); val video = Player()
        g.register(shorts::state); g.register(video::state)
        g.advance(15 * 60 + 2)
        val h = assertNotNull(g.hold.value)
        assertEquals(LimitKind.SHORTS, h.kind)
        assertFalse(shorts.playing); assertTrue(video.playing, "a normal video goes on")
        assertEquals(midnight + day, h.lockedUntil)
        clockMs = midnight + day + 1000; g.tick()
        assertNull(g.hold.value)
    }

    @Test fun aShortsLockLeavesTheBreakAndBedtimeWorking() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.M15); settings.set(Settings.shortsStrictness, Strictness.LOCK)
        settings.set(Settings.breakReminder, BreakReminder.M30); settings.set(Settings.breakStrictness, Strictness.LOCK)
        settings.set(Settings.bedtime, true); settings.set(Settings.bedtimeStrictness, Strictness.LOCK)
        clockMs = midnight + 21 * hour
        val g = guard(); val shorts = Player(inShorts = true); val video = Player(playing = false)
        g.register(shorts::state); g.register(video::state)
        g.advance(15 * 60 + 2); assertEquals(LimitKind.SHORTS, g.hold.value?.kind); g.stop()
        video.playing = true; g.advance(15 * 60 + 5)
        assertEquals(LimitKind.BREAK, g.hold.value?.kind); assertFalse(video.playing)
        g.advance(5 * 60 + 1); assertNull(g.hold.value)
        shorts.playing = true; g.advance(1)
        assertFalse(shorts.playing, "Shorts stay locked"); assertEquals(LimitKind.SHORTS, g.hold.value?.kind); assertEquals(midnight + day, g.hold.value?.lockedUntil)
        clockMs = midnight + 23 * hour; video.playing = true; g.advance(1)
        assertEquals(LimitKind.BEDTIME, g.hold.value?.kind); assertFalse(video.playing)
    }

    @Test fun aPauseIsToldWhicheverTickerMadeIt() {
        settings.set(Settings.breakReminder, BreakReminder.M15); settings.set(Settings.breakStrictness, Strictness.LOCK)
        val g = guard(); val p = Player(); g.register(p::state)
        val told = mutableListOf<LimitKind>(); g.onPaused = { told += it.kind }
        // Android: the open activity ticks just before the playback service, which then finds nothing left to pause.
        repeat(16 * 60) { clockMs += 1000; g.tick(); g.tick() }
        assertEquals(listOf(LimitKind.BREAK), told)
    }

    @Test fun carryingOnResumesOnlyWhatTheLimitPaused() {
        settings.set(Settings.breakReminder, BreakReminder.M15); settings.set(Settings.breakStrictness, Strictness.DELAY)
        val g = guard(); var behind = true; var front = false
        g.register { PlayState(front, pause = { front = false }, resume = { front = true }) }
        g.register { PlayState(behind, pause = { behind = false }, resume = { behind = true }) }
        g.advance(15 * 60 + 2); assertFalse(behind)
        g.advance(60); assertTrue(g.carryOn()); assertTrue(g.resumePaused())
        assertTrue(behind); assertFalse(front); assertFalse(g.resumePaused(), "once")
    }

    @Test fun twoPlayersAndTwoTickersDoNotCountTwice() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.M15)
        val g = guard(); val a = Player(inShorts = true); val b = Player(inShorts = true)
        g.register(a::state); g.register(b::state)
        repeat(600) { clockMs += 1000; g.tick(); g.tick() }
        val used = g.shortsUsage.usedMs()
        assertTrue(used in 599_000L..600_000L, "10 minutes, not 20: $used")
    }

    @Test fun incognitoTimeIsCountedWithoutAVideo() {
        val g = guard(); val p = Player(private = true); g.register(p::state)
        g.advance(120)
        assertTrue((g.incognitoDays.all()[LocalClock.day(clockMs, 0)] ?: 0) in 119_000L..120_000L)
        assertTrue(store.get("session.wellbeing.incognitoDays", com.greenaltambe.vela.core.settings.SettingLayer.Global)!!.none { it.isLetter() }, "only days and milliseconds")
    }

    @Test fun aRemovedPlayerNoLongerCounts() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.M15)
        val g = guard(); val p = Player(inShorts = true)
        val off = g.register(p::state)
        g.advance(60); off(); g.advance(60)
        assertTrue(g.shortsUsage.usedMs() <= 60_000L)
    }

    @Test fun loosingADelayOrLockAppliesTomorrowTighteningAtOnce() {
        settings.set(Settings.breakReminder, BreakReminder.M30)
        settings.set(Settings.breakStrictness, Strictness.DELAY)
        val g = guard()
        assertEquals(LimitConf(30, Strictness.DELAY), g.breakConf())
        settings.set(Settings.breakReminder, BreakReminder.OFF)
        settings.set(Settings.breakStrictness, Strictness.REMIND)
        assertEquals(LimitConf(30, Strictness.DELAY), g.breakConf(), "switched off today: still on")
        assertEquals(1, g.keptUntilLater().size)
        settings.set(Settings.breakReminder, BreakReminder.M15)
        settings.set(Settings.breakStrictness, Strictness.LOCK)
        assertEquals(LimitConf(15, Strictness.LOCK), g.breakConf(), "stricter: at once")
        settings.set(Settings.breakReminder, BreakReminder.M60)
        assertEquals(LimitConf(15, Strictness.LOCK), g.breakConf())
        clockMs = midnight + day + hour
        assertEquals(LimitConf(60, Strictness.LOCK), g.breakConf(), "a new day: what the settings say")
        assertTrue(WellbeingGuard(settings, store, { clockMs }, { offset }).keptUntilLater().isEmpty())
    }

    @Test fun remindIsNeverKept() {
        settings.set(Settings.shortsDailyLimit, ShortsLimit.M15)
        val g = guard()
        assertEquals(15, g.shortsConf().minutes)
        settings.set(Settings.shortsDailyLimit, ShortsLimit.OFF)
        assertEquals(0, g.shortsConf().minutes)
    }

    @Test fun bedtimeAsksOnceStopsAutoplayBringsFocusAndSetsTheSleepTimer() {
        settings.set(Settings.bedtime, true)
        settings.set(Settings.bedtimeFrom, DayHour.H23); settings.set(Settings.bedtimeUntil, DayHour.H06)
        settings.set(Settings.bedtimeFocus, true)
        settings.set(Settings.bedtimeSleepTimer, BedtimeTimer.M30)
        settings.set(Settings.stopAfter, StopAfter.THREE)
        clockMs = midnight + 22 * hour + 59 * min
        val g = guard(); val p = Player(); g.register(p::state)
        assertFalse(g.bedtimeNow()); assertEquals(3, g.inARowLimit()); assertFalse(g.focusNow())
        g.advance(62)
        assertTrue(g.bedtimeNow()); assertEquals(1, g.inARowLimit(), "nothing plays by itself"); assertTrue(g.focusNow())
        val h = assertNotNull(g.hold.value)
        assertEquals(LimitKind.BEDTIME, h.kind); assertTrue(p.playing, "Remind pauses nothing")
        assertEquals(30, p.timer)
        assertTrue(g.carryOn())
        g.advance(29 * 60); assertNull(g.hold.value)
        g.advance(2 * 60); assertNotNull(g.hold.value, "asked again after half an hour")
        g.stop(); assertFalse(p.playing)
        g.advance(60); assertNull(g.hold.value, "nothing plays: nothing asked")
        clockMs = midnight + day + 6 * hour + 1000; g.tick()
        assertFalse(g.bedtimeNow())
    }

    @Test fun aBedtimeLockPausesUntilMorningAndItsHoursCannotBeChangedTonight() {
        settings.set(Settings.bedtime, true)
        settings.set(Settings.bedtimeStrictness, Strictness.LOCK)
        clockMs = midnight + 23 * hour + 5 * min
        val g = guard(); val p = Player(); g.register(p::state)
        g.advance(2)
        val h = assertNotNull(g.hold.value)
        assertEquals(midnight + day + 6 * hour, h.lockedUntil); assertFalse(p.playing)
        settings.set(Settings.bedtime, false)
        settings.set(Settings.bedtimeFrom, DayHour.H02)
        assertTrue(g.bedtimeNow(), "switched off tonight: still bedtime")
        assertEquals(23, g.bedConf().from)
        assertEquals(1, g.keptUntilLater().size)
        clockMs = midnight + day + 6 * hour + 1000; g.tick()
        assertNull(g.hold.value)
        assertFalse(g.bedConf().on, "after tonight: off")
    }

    @Test fun focusModeFollowsItsSwitchAndSchedule() {
        val g = guard()
        assertFalse(g.hideRelated()); assertFalse(g.calmHome())
        settings.set(Settings.focusMode, FocusMode.ON)
        assertTrue(g.hideRelated()); assertTrue(g.hideComments()); assertTrue(g.calmHome())
        settings.set(Settings.focusHidesComments, false)
        assertFalse(g.hideComments())
        settings.set(Settings.focusMode, FocusMode.SCHEDULED)
        settings.set(Settings.focusFrom, DayHour.H09); settings.set(Settings.focusUntil, DayHour.H17)
        assertTrue(g.focusNow())
        clockMs = midnight + 18 * hour
        assertFalse(g.focusNow()); assertFalse(g.hideRelated())
        settings.set(Settings.calmHome, true)
        assertTrue(g.calmHome(), "Calm Home has its own switch too")
    }

    @Test fun aHoldSurvivesARestart() {
        settings.set(Settings.breakReminder, BreakReminder.M15)
        settings.set(Settings.breakStrictness, Strictness.LOCK)
        val g = guard(); g.register(Player()::state)
        g.advance(15 * 60 + 2)
        val h = assertNotNull(g.hold.value)
        assertEquals(h, guard().hold.value)
    }

    @Test fun theGuardsStateStaysOnThisDevice() {
        settings.set(Settings.breakReminder, BreakReminder.M15)
        settings.set(Settings.breakStrictness, Strictness.LOCK)
        val g = guard(); g.register(Player(private = true)::state)
        g.advance(15 * 60 + 2)
        val keys = listOf("session.wellbeing.hold", "session.wellbeing.commit.break", "session.wellbeing.incognitoDays")
        keys.forEach { assertNotNull(store.get(it, com.greenaltambe.vela.core.settings.SettingLayer.Global), it) }
        keys.forEach { assertFalse(com.greenaltambe.vela.backup.BackupService.backedUp(it), it) }
    }
}
