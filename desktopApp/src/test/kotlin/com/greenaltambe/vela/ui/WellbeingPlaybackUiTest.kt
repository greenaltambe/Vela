@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import com.greenaltambe.vela.App
import com.greenaltambe.vela.TabLimits
import com.greenaltambe.vela.Workspace
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.ui.nav.LocalTabPlayer
import com.greenaltambe.vela.ui.nav.TabPlayer
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Digital wellbeing where videos follow each other and where they play in several tabs. */
class WellbeingPlaybackUiTest {
    private val v = FakeData.videos
    private fun fixture() = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
        override suspend fun related(videoId: String): ExtractorResult<List<VideoSummary>> = ExtractorResult.Success(v.drop(5).take(4))
    })
    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.pass(ms: Long = 2_500) { repeat((ms / 250).toInt()) { mainClock.advanceTimeBy(250); Thread.sleep(20); waitForIdle() } }
    private fun ComposeUiTest.end(f: Fixture) { runOnIdle { f.controller.state.value = f.controller.state.value.copy(status = PlaybackStatus.ENDED) }; pass() }

    @Test fun aQueueGoesOnOneVideoAtATimeWithAutoplayOnAndOff() {
        for (autoplay in listOf(true, false)) runDesktopComposeUiTest(1400, 1000) {
            val f = fixture(); f.settings.set(Settings.autoplayNext, autoplay)
            setContent { AppUnderTest(f) }; pass(1_500)
            runOnIdle { f.navigator.playAll(v.take(3)) }; pass()
            end(f); assertEquals(v[1].id, f.navigator.nowPlaying?.id, "autoplay $autoplay")
            end(f); assertEquals(v[2].id, f.navigator.nowPlaying?.id, "the last of the queue, not a related video; autoplay $autoplay")
            end(f); assertEquals(if (autoplay) v[5].id else v[2].id, f.navigator.nowPlaying?.id, "then autoplay alone; autoplay $autoplay")
        }
    }

    @Test fun stopAfterTwoCountsTheQueueOnceWithAutoplayOn() = runDesktopComposeUiTest(1400, 1000) {
        val f = fixture(); f.settings.set(Settings.autoplayNext, true); f.settings.set(Settings.stopAfter, StopAfter.TWO)
        setContent { AppUnderTest(f) }; pass(1_500)
        runOnIdle { f.navigator.playAll(v.take(4)) }; pass()
        end(f); assertEquals(v[1].id, f.navigator.nowPlaying?.id); assertFalse(has("stopAfter.dialog"))
        end(f); assertEquals(v[1].id, f.navigator.nowPlaying?.id); assertTrue(has("stopAfter.dialog"))
    }

    @Test fun bedtimeStopsAVideoInATabBehindTheOneInFront() = runDesktopComposeUiTest(1400, 1000) {
        val hosts = listOf(fixture(), fixture()); val f = hosts[0]; var made = 0
        val ws = Workspace(DpSize(1400.dp, 1000.dp), WindowPosition.PlatformDefault, WindowPlacement.Floating) { val h = hosts[made++].services.player; TabPlayer({ h }, null) }
        val w = ws.windows.first(); val first = w.tabs.first()
        setContent {
            TabLimits(ws, f.services.wellbeing)
            CompositionLocalProvider(LocalTabPlayer provides w.selected.player) { key(w.selected.id) { App(f.services, w.selected.navigator) } }
        }
        pass(1_500); runOnIdle { first.navigator.playAll(listOf(v[0])) }; pass()
        assertEquals(PlaybackStatus.PLAYING, f.controller.state.value.status)
        runOnIdle { ws.newTab(w).player!!.ensure() }; pass()
        val hour = java.time.LocalTime.now(java.time.ZoneOffset.UTC).hour
        f.settings.set(Settings.bedtimeFrom, DayHour.entries[hour]); f.settings.set(Settings.bedtimeUntil, DayHour.entries[(hour + 3) % 24])
        f.settings.set(Settings.bedtimeStrictness, Strictness.LOCK); f.settings.set(Settings.bedtime, true); pass()
        assertEquals(PlaybackStatus.PAUSED, f.controller.state.value.status); assertTrue(has("wellbeing.dialog"), "the tab in front says why")
    }
}
