@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import org.junit.Test
import kotlin.test.assertTrue

/** The desktop's top bar with translucent bars: pages without a header of their own run under it, the others and the side bar start below it. */
class FrostedDesktopBarUiTest {
    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    /** The window's own bar; a page's header carries the same tag and sits lower. */
    private fun ComposeUiTest.windowBar(): Rect = onAllNodesWithTag("topbar", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.minBy { it.top }
    private fun ComposeUiTest.rows(list: String) = onNodeWithTag(list, useUnmergedTree = true).onChildren().fetchSemanticsNodes().map { it.boundsInRoot }.filterNot { it.isEmpty }
    private fun ComposeUiTest.up(list: String) { onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.4f), 600) }; waitForIdle() }

    private fun desktop(body: DesktopComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) { AppUnderTest(f) } }
        waitForIdle(); body(f)
    }

    @Test fun pagesWithoutAHeaderOfTheirOwnRunUnderTheBar() = desktop { f ->
        for ((route, list) in listOf(Route.Explore to "explore.list", Route.Library to "library.list", Route.Subscriptions to "subs.feed", Route.Home to "home.list")) {
            f.settings.set(LookSettings.translucentNavBar, false); f.navigator.selectTab(route); waitForIdle()
            waitUntil(timeoutMillis = 5_000) { count(list) == 1 }
            val bar = windowBar()
            assertTrue(bounds(list).top >= bar.bottom - 1f, "$list, solid: starts under the bar")
            val side = bounds(ComponentIds.SIDE_RAIL)
            f.settings.set(LookSettings.translucentNavBar, true); waitForIdle()
            waitUntil(timeoutMillis = 5_000) { count(list) == 1 }
            assertTrue(bounds(list).top <= windowBar().top + 1f, "$list: runs under the bar (${bounds(list).top})")
            assertTrue(rows(list).minOf { it.top } >= bar.bottom - 1f, "$list: the first row starts below it (${rows(list).minOf { it.top }})")
            assertTrue(kotlin.math.abs(bounds(ComponentIds.SIDE_RAIL).top - side.top) <= 1f, "$list: the side bar stays where it was")
            // The blurred strip lies over the whole width of the page, at least as far down as the bar.
            val strip = bounds("shell.top")
            assertTrue(strip.width >= bounds(list).width - 1f && strip.bottom >= bar.bottom - 1f, "$list: the strip covers $strip, the page is ${bounds(list)}")
            screenshot("desktop-bar-${list.substringBefore('.')}")
            up(list)
            screenshot("desktop-bar-${list.substringBefore('.')}-scrolled")
        }
    }

    @Test fun theBarStillWorksOverThePage() = desktop { f ->
        f.settings.set(LookSettings.translucentNavBar, true); f.navigator.selectTab(Route.Explore); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { count("explore.list") == 1 }
        up("explore.list")
        onNodeWithTag("nav.notifications", useUnmergedTree = true).performClick(); waitForIdle()
        assertTrue(f.navigator.current == Route.Notifications)
        onNodeWithTag("topbar.logo", useUnmergedTree = true).performClick(); waitForIdle()
        assertTrue(f.navigator.current == Route.Home)
    }

    @Test fun pagesWithTheirOwnHeaderStartBelowTheBar() = desktop { f ->
        f.settings.set(LookSettings.translucentNavBar, true)
        for ((route, list) in listOf(Route.History to "history.list", Route.Settings to "settings.list", Route.Search("kotlin") to "search.list", Route.Channel("UC1", FakeData.longChannel) to "channel.list")) {
            f.navigator.selectTab(Route.Library); f.navigator.push(route); waitForIdle()
            waitUntil(timeoutMillis = 5_000) { count(list) == 1 }
            assertTrue(bounds(list).top >= windowBar().bottom - 1f, "$list: starts below the window's bar (${bounds(list).top})")
            screenshot("desktop-bar-${list.substringBefore('.')}")
        }
    }
}
