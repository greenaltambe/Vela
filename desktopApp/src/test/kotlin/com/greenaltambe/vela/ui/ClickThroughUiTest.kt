@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A bar laid over a page takes the clicks that land on it: one on an empty part of it must not open the video hidden behind. */
class ClickThroughUiTest {
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size

    /** The page open and the video playing: a video opens in the player, over the same page. */
    private fun Fixture.where(): Pair<Route, String?> = navigator.current to navigator.nowPlaying?.id

    /** Scrolls [list] a step at a time, clicking across the empty parts of the bar [strip] after each, and expects to stay on [route]. */
    private fun DesktopComposeUiTest.poke(f: Fixture, route: Route, list: String, strip: String, xs: List<Float>, controlBelow: String = strip) {
        waitUntil(timeoutMillis = 5_000) { count(list) == 1 }
        repeat(6) { step ->
            onNodeWithTag(list, useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.68f), 600) }; waitForIdle()
            val bar = onAllNodesWithTag(strip, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
            for (x in xs) for (y in listOf(bar.top + 6f, bar.top + 28f, bar.bottom - 6f)) {
                onRoot().performMouseInput { click(Offset(x, y)) }; waitForIdle()
                assertEquals(route to null, f.where(), "$list, step $step: a click at $x, $y on the bar opened something")
            }
        }
        // The control: the same kind of click just below the bar does reach the page, so the clicks above would have too, had the bar let them through.
        val under = onAllNodesWithTag(controlBelow, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.bottom
        val opened = (1..14).any { n -> xs.any { x -> onRoot().performMouseInput { click(Offset(x, under + n * 28f)) }; waitForIdle(); f.where() != route to null } }
        assertTrue(opened, "$list: no click below the bar opened anything, so this proves nothing")
    }

    @Test fun theDesktopsBar() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false); f.settings.set(LookSettings.translucentNavBar, true); f.navigator.selectTab(Route.Explore)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) { AppUnderTest(f) } }; waitForIdle()
        poke(f, Route.Explore, "explore.list", "topbar", listOf(260f, 340f, 980f, 1100f))
    }

    @Test fun thePhonesBar() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false); f.settings.set(LookSettings.translucentNavBar, true); f.navigator.selectTab(Route.Subscriptions)
        setContent { AppUnderTest(f) }; waitForIdle()
        poke(f, Route.Subscriptions, "subs.feed", "topbar", listOf(180f, 210f, 240f))
    }

    @Test fun aSearchPagesHeader() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false); f.settings.set(LookSettings.translucentNavBar, true); f.navigator.push(Route.Search("kotlin"))
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 5_000) { count("search.list") == 1 }
        // Beside the kind chips and in the gap under the field.
        repeat(6) { step ->
            onNodeWithTag("search.list", useUnmergedTree = true).performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.68f), 600) }; waitForIdle()
            val strip = onNodeWithTag("page.top", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            for (x in listOf(6f, 200f, 394f)) { onRoot().performMouseInput { click(Offset(x, strip.bottom - 4f)) }; waitForIdle(); assertEquals<Pair<Route, String?>>(Route.Search("kotlin") to null, f.where(), "step $step, x $x") }
        }
        val under = onNodeWithTag("page.top", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue((1..14).any { n -> onRoot().performMouseInput { click(Offset(200f, under + n * 28f)) }; waitForIdle(); f.navigator.nowPlaying != null || f.navigator.current != Route.Search("kotlin") }, "the control opened nothing")
    }

    private fun phone(route: Route, list: String, controlBelow: String = "topbar") = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false); f.settings.set(LookSettings.translucentNavBar, true)
        f.navigator.selectTab(Route.Library); f.navigator.push(route)
        setContent { AppUnderTest(f) }; waitForIdle()
        poke(f, route, list, "topbar", listOf(200f, 280f), controlBelow)
    }

    @Test fun aChannelsHeader() = phone(Route.Channel("UC1", FakeData.longChannel), "channel.list", controlBelow = "channel.top")
    @Test fun historysHeader() = phone(Route.History, "history.list")
}
