@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The channel page with translucent bars: the page runs under the top bar, and the tab row, once it gets there, is shown with the bar as one blurred strip. */
class FrostedChannelUiTest {
    private val channel = object : Extractor by FakeExtractor() {
        override val capabilities = ExtractorCapabilities(channelTabs = true, channelTabFilters = true)
        override suspend fun channelLanding(channelId: String): ExtractorResult<ChannelLanding> = ExtractorResult.Success(
            ChannelLanding(
                header = ChannelPage(channelId, "Glass Channel", subscriberCount = 50_000, description = "A channel about things."),
                tabs = listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true), ChannelTab(ChannelTabKind.SHORTS, "Shorts")),
                initialPage = ChannelTabPage(items = (1..30).map { ChannelItem.Video(FakeData.videos[it % FakeData.videos.size].copy(id = "v$it", title = "Channel video $it")) }),
            ),
        )
        override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?): ExtractorResult<ChannelTabPage> =
            ExtractorResult.Success(ChannelTabPage(items = (1..30).map { ChannelItem.Video(FakeData.videos[it % FakeData.videos.size].copy(id = "s$it", title = "Other video $it", isShort = false)) }))
    }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size
    private fun ComposeUiTest.scrollUp(by: Float = 0.5f) { onNodeWithTag("channel.list").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(centerX, height * 0.8f), androidx.compose.ui.geometry.Offset(centerX, height * (0.8f - by)), 600) }; waitForIdle() }
    private fun ComposeUiTest.scrollDown() { onNodeWithTag("channel.list").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(centerX, height * 0.3f), androidx.compose.ui.geometry.Offset(centerX, height * 0.9f), 600) }; waitForIdle() }

    private fun open(translucent: Boolean, hideTabs: Boolean = false, dark: Boolean = false, body: DesktopComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(dark = dark, withDownloads = false, extractorOverride = channel)
        f.settings.set(LookSettings.translucentNavBar, translucent)
        f.settings.set(LookSettings.hideChannelTabsOnScroll, hideTabs)
        f.navigator.push(Route.Channel("UC_GLASS", "Glass Channel"))
        setContent { AppUnderTest(f) }
        waitUntil(timeoutMillis = 5_000) { count("channel.tabs") == 1 }
        waitForIdle(); body(f)
    }

    @Test fun thePageRunsUnderTheBarAndTheTabRowJoinsItWhenItGetsThere() = open(translucent = true) {
        val bar = bounds("topbar")
        assertTrue(bounds("channel.list").top <= bar.top + 1f, "the list starts under the bar")
        assertTrue(bounds("channel.name").top >= bar.bottom - 1f, "the header starts below the bar")
        assertTrue(bounds("channel.tabs").top > bar.bottom + 40f, "the tabs start under the header, in the page")
        assertEquals(bar.bottom, bounds("channel.top").bottom, "only the bar is on the strip so far")
        screenshot("frosted-channel-start")
        scrollUp(); scrollUp()
        assertEquals(1, count("channel.tabs"), "one tab row, wherever it is")
        assertTrue(kotlin.math.abs(bounds("channel.tabs").top - bar.bottom) <= 1f, "pinned right under the bar: ${bounds("channel.tabs").top} against ${bar.bottom}")
        assertTrue(kotlin.math.abs(bounds("channel.top").bottom - bounds("channel.tabs").bottom) <= 1f, "and part of the strip")
        screenshot("frosted-channel-pinned")
        // Choosing a tab from the strip works, and the new tab starts under it.
        onNodeWithTag("channel.tab.shorts").performClick(); waitForIdle()
        assertTrue(kotlin.math.abs(bounds("channel.tabs").top - bar.bottom) <= 1f, "still pinned on the other tab: ${bounds("channel.tabs").top}")
        onNodeWithTag("channel.tab.videos").performClick(); waitForIdle()
        assertTrue(kotlin.math.abs(bounds("channel.tabs").top - bar.bottom) <= 1f, "still pinned after changing tabs")
        // Back at the top the row is in the page again.
        repeat(6) { scrollDown() }
        assertEquals(1, count("channel.tabs"))
        assertTrue(bounds("channel.tabs").top > bar.bottom + 40f, "back under the header")
        assertEquals(bar.bottom, bounds("channel.top").bottom)
    }

    @Test fun theTabRowCanHideOnScrollAndTakesItsBlurredStripWithIt() = open(translucent = true, hideTabs = true) {
        val bar = bounds("topbar")
        scrollUp(); scrollUp(); scrollUp()
        assertTrue(bounds("channel.top").bottom <= bar.bottom + 1f, "scrolling on: the strip is the bar alone (${bounds("channel.top").bottom} against ${bar.bottom})")
        onNodeWithTag("channel.list").performTouchInput { swipe(androidx.compose.ui.geometry.Offset(centerX, height * 0.5f), androidx.compose.ui.geometry.Offset(centerX, height * 0.6f), 400) }; waitForIdle()
        assertTrue(bounds("channel.top").bottom >= bar.bottom + 40f, "scrolling back: the tabs return")
    }

    @Test fun theLastVideoScrollsClearOfBothBars() = open(translucent = true) {
        repeat(20) { scrollUp(0.6f) }
        val lowest = onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        assertTrue(lowest <= bounds("component.bottom_nav").top + 2f, "the last title ends at $lowest")
    }

    @Test fun inTheDarkToo() = open(translucent = true, dark = true) { scrollUp(); scrollUp(); screenshot("frosted-channel-pinned-dark") }

    @Test fun solidBarsLeaveThePageAsItWas() = open(translucent = false) {
        assertEquals(0, count("channel.top"))
        assertTrue(bounds("channel.list").top >= bounds("topbar").bottom - 1f)
        scrollUp(); scrollUp()
        assertTrue(kotlin.math.abs(bounds("channel.tabs").top - bounds("topbar").bottom) <= 1f)
    }
}
