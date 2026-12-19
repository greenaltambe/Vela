@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertTrue

/**
 * The row-edge rule for the channel's own lists, which RowEdgesUiTest (the library lists) does not reach: the picture of a Playlists or Shows row begins as far
 * from the left edge as its three dots end from the right one, and the dots' highlight is whole. A channel's Playlists and Courses tabs share one row.
 */
class ChannelRowEdgesUiTest {
    private val dotsInset = 14f

    private fun edges(kind: ChannelTabKind, title: String, name: String) = runDesktopComposeUiTest(360, 800) {
        val lists = List(4) { PlaylistRef("PL$it", "Sailing the long way round, part $it", "https://invalid.invalid/p.jpg", videoCount = 12L + it, isCourse = kind == ChannelTabKind.COURSES, lessonCountText = if (kind == ChannelTabKind.COURSES) "12 lessons" else null) }
        val x = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(
                ChannelLanding(ChannelPage(channelId, "Salt and Rope", subscriberCount = 1000), listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true), ChannelTab(kind, title)), ChannelTabPage(items = emptyList())),
            )
            override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?): ExtractorResult<ChannelTabPage> =
                ExtractorResult.Success(ChannelTabPage(items = lists.map { ChannelItem.Playlist(it) }))
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Channel("UCsalt", "Salt and Rope"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }
        waitForIdle(); repeat(4) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() }
        onNodeWithTag("channel.tab.${kind.name.lowercase()}").performClick()
        waitForIdle(); repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() }
        val row = onAllNodesWithTag("channel.playlist").onFirst().fetchSemanticsNode()
        val dots = onAllNodesWithTag("playlist.menu").onFirst().fetchSemanticsNode()
        val left = row.positionInRoot.x
        val right = 360 - (dots.positionInRoot.x + dots.size.width) + dotsInset
        println("EDGES $name left=$left right=$right")
        assertTrue(dots.size.width - dots.boundsInRoot.width <= 0.5f, "$name: the three dots' highlight is cut")
        assertTrue(abs(left - right) <= 1.5f, "$name: the row starts $left from the left and ends $right from the right")
        screenshot("channel/edges-$name")
    }

    @Test fun playlists() = edges(ChannelTabKind.PLAYLISTS, "Playlists", "playlists")
    @Test fun shows() = edges(ChannelTabKind.COURSES, "Shows", "shows")
}
