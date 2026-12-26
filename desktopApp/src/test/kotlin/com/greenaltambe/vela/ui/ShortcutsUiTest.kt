@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.NavLayout
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.ShortsMode
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals

class ShortcutsUiTest {
    private fun ComposeUiTest.press(key: Key, ctrl: Boolean = false) {
        onRoot().performKeyInput { if (ctrl) keyDown(Key.CtrlLeft); pressKey(key); if (ctrl) keyUp(Key.CtrlLeft) }
        waitForIdle()
    }

    @androidx.compose.runtime.Composable private fun Desktop(f: Fixture) =
        CompositionLocalProvider(com.greenaltambe.vela.ui.platform.LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) { AppUnderTest(f) }

    @Test fun ctrlNumberKeysOpenTheNthNavigationItemAndCtrlHOpensHistory() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { Desktop(f) }; waitForIdle()
        // default order: Home, Shorts, Subscriptions, Explore, Library, and in the top bar Notifications
        press(Key.Two, ctrl = true); assertEquals(Route.Shorts, f.navigator.current)
        press(Key.Three, ctrl = true); assertEquals(Route.Subscriptions, f.navigator.current)
        press(Key.Four, ctrl = true); assertEquals(Route.Explore, f.navigator.current)
        press(Key.Five, ctrl = true); assertEquals(Route.Library, f.navigator.current)
        press(Key.Six, ctrl = true); assertEquals(Route.Notifications, f.navigator.current); assertEquals(true, f.navigator.canGoBack, "a button of the top bar opens above the page")
        press(Key.One, ctrl = true); assertEquals(Route.Home, f.navigator.current)
        press(Key.Nine, ctrl = true); assertEquals(Route.Home, f.navigator.current, "no ninth item: nothing happens")
        press(Key.H, ctrl = true); assertEquals(Route.History, f.navigator.current)
    }

    @Test fun hidingShortsRenumbersTheKeys() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        f.services.settings.set(Settings.shortsMode, ShortsMode.HIDE)
        setContent { Desktop(f) }; waitForIdle()
        // Home, Subscriptions, Explore, Library
        press(Key.Two, ctrl = true); assertEquals(Route.Subscriptions, f.navigator.current)
        press(Key.Three, ctrl = true); assertEquals(Route.Explore, f.navigator.current)
        press(Key.Four, ctrl = true); assertEquals(Route.Library, f.navigator.current)
    }

    @Test fun theKeysFollowTheOrderTheViewerChoseAlsoInANarrowWindow() {
        for (width in listOf(1280, 480)) runDesktopComposeUiTest(width, 800) {
            val f = buildFixture(withDownloads = true)
            f.settings.set(LookSettings.desktopLayout, NavLayout(listOf(NavTab.LIBRARY, NavTab.EXPLORE, NavTab.HOME), listOf(NavTab.DOWNLOADS)))
            setContent { Desktop(f) }; waitForIdle()
            assertEquals(Route.Library, f.navigator.current, "the first page is the one the app opens on, at $width")
            press(Key.Two, ctrl = true); assertEquals(Route.Explore, f.navigator.current)
            press(Key.Three, ctrl = true); assertEquals(Route.Home, f.navigator.current)
            press(Key.Four, ctrl = true); assertEquals(Route.Downloads, f.navigator.current)
            press(Key.One, ctrl = true); press(Key.Five, ctrl = true); assertEquals(Route.Library, f.navigator.current, "there is no fifth button: nothing happens")
            f.dir.deleteRecursively()
        }
    }

    @Test fun ctrlMMinimisesTheVideoAndBringsItBack() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        val sheet = f.navigator.playerSheetState!!
        assertEquals(true, sheet.isExpanded)
        press(Key.M, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(false, sheet.isExpanded, "Ctrl+M minimises to the mini player")
        assertEquals(FakeData.videos[0].id, f.navigator.nowPlaying?.id)
        press(Key.M, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(true, sheet.isExpanded, "Ctrl+M again opens the video page")
        press(Key.Three, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(false, sheet.isExpanded, "Ctrl+number minimises a playing video")
        assertEquals(Route.Subscriptions, f.navigator.current)
    }

    @Test fun ctrlXClosesTheVideoFromThePageAndFromTheMiniPlayer() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        val sheet = f.navigator.playerSheetState!!
        assertEquals(true, sheet.isExpanded)
        press(Key.X, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(null, f.navigator.nowPlaying, "closed from the video page")
        assertEquals(false, sheet.isVisible)
        // From the mini player, paused or playing.
        f.navigator.push(Route.Video(FakeData.videos[1])); mainClock.advanceTimeBy(1000); waitForIdle()
        press(Key.M, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(false, sheet.isExpanded); assertEquals(FakeData.videos[1].id, f.navigator.nowPlaying?.id)
        press(Key.X, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(null, f.navigator.nowPlaying, "closed from the mini player")
        press(Key.X, ctrl = true); assertEquals(null, f.navigator.nowPlaying, "nothing to close: nothing happens")
    }

    @Test fun theCrossBesideTheBackArrowClosesTheVideo() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { CompositionLocalProvider(com.greenaltambe.vela.ui.platform.LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) { AppUnderTest(f) } }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        val back = onNodeWithTag("player.back").getUnclippedBoundsInRoot(); val close = onNodeWithTag("player.close").getUnclippedBoundsInRoot()
        kotlin.test.assertTrue(kotlin.math.abs(back.top.value - close.top.value) < 1f && close.left > back.right - 1.dp, "the cross sits on the back arrow's line, after it: $back $close")
        onNodeWithTag("player.close").performClick(); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(null, f.navigator.nowPlaying)
    }

    private fun ComposeUiTest.videoPage(): Fixture {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        return f
    }

    private fun ComposeUiTest.shift(key: Key) {
        onRoot().performKeyInput { keyDown(Key.ShiftLeft); pressKey(key); keyUp(Key.ShiftLeft) }
        waitForIdle()
    }

    @Test fun theVideoKeysWorkOnTheVideoPage() = runDesktopComposeUiTest(1280, 800) {
        val f = videoPage()
        val state = f.controller.state
        val start = state.value.positionMs
        press(Key.K); assertEquals(com.greenaltambe.vela.player.PlaybackStatus.PAUSED, state.value.status, "k pauses")
        press(Key.Spacebar); mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(com.greenaltambe.vela.player.PlaybackStatus.PLAYING, state.value.status, "space plays")
        press(Key.DirectionRight); assertEquals(start + 5_000, state.value.positionMs, "right arrow: +5 s")
        press(Key.DirectionLeft); assertEquals(start, state.value.positionMs, "left arrow: -5 s")
        shift(Key.DirectionRight); assertEquals(start + 10_000, state.value.positionMs, "shift+right: +10 s")
        shift(Key.DirectionLeft); assertEquals(start, state.value.positionMs, "shift+left: -10 s")
        press(Key.L); assertEquals(start + 10_000, state.value.positionMs, "l: +10 s")
        press(Key.J); assertEquals(start, state.value.positionMs, "j: -10 s")
        press(Key.Five); assertEquals(state.value.durationMs * 5 / 10, state.value.positionMs, "5: half way")
        press(Key.Zero); assertEquals(0L, state.value.positionMs, "0: the start")
        press(Key.MoveEnd); assertEquals(state.value.durationMs, state.value.positionMs, "End: the end")
        press(Key.MoveHome); assertEquals(0L, state.value.positionMs, "Home: the start")
        press(Key.Period); assertEquals(1.25f, state.value.speed, "period: faster")
        press(Key.Comma); press(Key.Comma); assertEquals(0.75f, state.value.speed, "comma: slower")
        val muted0 = f.services.player!!.session.muted.value
        press(Key.M); assertEquals(!muted0, f.services.player!!.session.muted.value, "m toggles mute")
        press(Key.DirectionUp); press(Key.DirectionDown)    // volume keys: must not navigate or crash
        assertEquals(true, f.navigator.playerSheetState!!.isExpanded, "the video page stays open")
    }

    @Test fun modifiedKeysAreNeverVideoKeys() = runDesktopComposeUiTest(1280, 800) {
        val f = videoPage()
        val state = f.controller.state
        val start = state.value.positionMs
        press(Key.K, ctrl = true); assertEquals(com.greenaltambe.vela.player.PlaybackStatus.PLAYING, state.value.status, "Ctrl+K is not play/pause")
        press(Key.DirectionRight, ctrl = true); assertEquals(start, state.value.positionMs, "Ctrl+Right does not seek")
        press(Key.F, ctrl = true); press(Key.C, ctrl = true)
        assertEquals(start, state.value.positionMs)
    }

    private fun ComposeUiTest.videoPageWithSearch(): Fixture {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { Desktop(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        onNodeWithTag("nav.searchField").performClick(); waitForIdle()
        onNodeWithTag("nav.searchField").assertIsFocused()
        return f
    }

    @Test fun typingInTheSearchFieldNeverReachesTheVideo() = runDesktopComposeUiTest(1280, 800) {
        val f = videoPageWithSearch()
        val before = f.controller.state.value
        val muted = f.services.player!!.session.muted.value
        val wide = f.navigator.wideVideo
        for (key in listOf(Key.K, Key.Spacebar, Key.J, Key.L, Key.L, Key.M, Key.T, Key.C, Key.Five, Key.Period, Key.DirectionLeft, Key.DirectionRight, Key.DirectionRight, Key.MoveHome, Key.MoveEnd)) {
            press(key); mainClock.advanceTimeBy(600); waitForIdle()
            val now = f.controller.state.value
            assertEquals(before.status, now.status, "$key: playing"); assertEquals(before.positionMs, now.positionMs, "$key: position"); assertEquals(before.speed, now.speed, "$key: speed")
            assertEquals(muted, f.services.player!!.session.muted.value, "$key: mute"); assertEquals(wide, f.navigator.wideVideo, "$key: wide view")
        }
        // Cut is the field's; it closed the video.
        press(Key.X, ctrl = true); assertEquals(FakeData.videos[0].id, f.navigator.nowPlaying?.id)
        // The app's own keys still work from the field.
        press(Key.M, ctrl = true); mainClock.advanceTimeBy(1000); waitForIdle()
        assertEquals(false, f.navigator.playerSheetState!!.isExpanded, "Ctrl+M minimises")
    }

    @Test fun theVideoKeysComeBackAfterTheSearchField() = runDesktopComposeUiTest(1280, 800) {
        val f = videoPageWithSearch()
        val state = f.controller.state
        fun settle() { mainClock.advanceTimeBy(1000); waitForIdle() }
        press(Key.Escape); settle()
        assertEquals(true, f.navigator.playerSheetState!!.isExpanded, "Escape leaves the field, not the video page")
        press(Key.K); assertEquals(com.greenaltambe.vela.player.PlaybackStatus.PAUSED, state.value.status, "after Escape")
        onNodeWithTag("nav.searchField").performClick(); waitForIdle()
        // A press on the video page takes the cursor out of the field.
        onRoot().performMouseInput { click(androidx.compose.ui.geometry.Offset(centerX, height - 20f)) }; settle()
        onNodeWithTag("nav.searchField").assertIsNotFocused()
        val status = state.value.status
        press(Key.K); kotlin.test.assertNotEquals(status, state.value.status, "after a click on the page")
    }
}
