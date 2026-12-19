@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/** The channel page: Home's chips for the tabs, Home's video cards, the colour wash and the posting rhythm, and on a wide window the identity column. Pictures. */
class ChannelLookUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(5) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }

    private fun open(name: String, width: Int, platform: VelaPlatform, videos: Int = 14, after: DesktopComposeUiTest.() -> Unit = {}) = runDesktopComposeUiTest(width, 800) {
        val now = Clock.System.now()
        val list = List(videos) { FakeData.videos[it % FakeData.videos.size].copy(id = "cv$it", uploadedAt = now - (it * 7).days - 1.days) }
        val extractor = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true)
            override suspend fun channelLanding(channelId: String): ExtractorResult<ChannelLanding> = ExtractorResult.Success(
                ChannelLanding(
                    header = ChannelPage(channelId, "Salt and Rope", "Slow films about boats, knots and the people who still use them. New film most Tuesdays.", subscriberCount = 214_000, handle = "@saltandrope", videoCount = 312),
                    tabs = listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true), ChannelTab(ChannelTabKind.SHORTS, "Shorts"), ChannelTab(ChannelTabKind.PLAYLISTS, "Playlists")),
                    initialPage = ChannelTabPage(items = list.map { ChannelItem.Video(it) }),
                ),
            )
        }
        val f = buildFixture(withDownloads = false, extractorOverride = extractor)
        f.navigator.push(Route.Channel("UCsalt", "Salt and Rope"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides platform) { AppUnderTest(f) } }
        waitForIdle(); settle()
        screenshot("channel/$name")
        after()
    }

    @Test fun phone() = open("phone", 360, VelaPlatform.ANDROID) {
        onNodeWithTag("channel.tabs").assertIsDisplayed()
        onNodeWithTag("channel.rhythm").assertIsDisplayed()
        onNodeWithTag("channel.tab.videos").assertIsDisplayed()
    }

    @Test fun phoneWithFewVideosHasNoRhythm() = open("phone-few", 360, VelaPlatform.ANDROID, videos = 4) {
        onNodeWithTag("channel.rhythm").assertDoesNotExist()
    }

    @Test fun desktopKeepsTheIdentityBesideTheTabs() = open("desktop", 1200, VelaPlatform.DESKTOP) {
        val id = onNodeWithTag("channel.identity").fetchSemanticsNode()
        val tabs = onNodeWithTag("channel.tabs").fetchSemanticsNode()
        assertTrue(tabs.positionInRoot.x >= id.positionInRoot.x + id.size.width - 1f, "the tabs stand right of the identity column")
        onNodeWithTag("channel.subscribe").assertIsDisplayed()
        onNodeWithTag("channel.rhythm").assertIsDisplayed()
    }

    @Test fun swipingToALaterTabBringsItsChipIntoView() = runDesktopComposeUiTest(360, 800) {
        val kinds = listOf(ChannelTabKind.VIDEOS, ChannelTabKind.SHORTS, ChannelTabKind.STREAMS, ChannelTabKind.PLAYLISTS, ChannelTabKind.POSTS, ChannelTabKind.SEARCH)
        val x = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(
                ChannelLanding(ChannelPage(channelId, "Salt and Rope", subscriberCount = 1000), kinds.mapIndexed { i, k -> ChannelTab(k, k.name.lowercase().replaceFirstChar { it.uppercase() } + " tab", selected = i == 0) }, ChannelTabPage(items = emptyList())),
            )
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Channel("UCsalt", "Salt and Rope"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }
        waitForIdle(); settle()
        repeat(4) { onNodeWithTag("channel.pager").performTouchInput { swipeLeft() }; waitForIdle(); settle() }
        // A chip scrolled far out of the strip is not composed at all, so only the ones that exist are asked.
        val chosen = kinds.map { it.name.lowercase() }.first { k ->
            onAllNodesWithTag("channel.tab.$k", useUnmergedTree = true).fetchSemanticsNodes(false).firstOrNull()?.config?.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Selected) { null } == true
        }
        val chip = onNodeWithTag("channel.tab.$chosen", useUnmergedTree = true).fetchSemanticsNode()
        println("CHOSEN $chosen left=${chip.boundsInRoot.left} right=${chip.boundsInRoot.right}")
        assertTrue(chosen != "videos", "the pages moved")
        assertTrue(chip.boundsInRoot.left >= 0f && chip.boundsInRoot.right <= 360f, "the chosen tab's chip is whole on the screen: ${chip.boundsInRoot}")
    }
}
