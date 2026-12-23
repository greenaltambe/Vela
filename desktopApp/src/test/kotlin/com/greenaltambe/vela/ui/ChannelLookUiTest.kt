@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.LookSettings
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

    /** A Home tab with shelves and a banner that comes with the landing, with see-through bars on: they once ran over the top of the identity column. */
    private fun wideHome(name: String, width: Int, dark: Boolean = false, banner: Boolean = true, downloads: Boolean = false, look: Fixture.() -> Unit = {}, body: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width, 980) {
        val videos = List(14) { FakeData.videos[it % FakeData.videos.size].copy(id = "cv$it", channelId = "UCsalt", thumbnailUrl = DrawnPictures.video(it)) }
        val landed = kotlinx.coroutines.CompletableDeferred<Unit>()
        val extractor = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true)
            override suspend fun channelLanding(channelId: String): ExtractorResult<ChannelLanding> {
                landed.await()
                return ExtractorResult.Success(ChannelLanding(
                    header = ChannelPage(channelId, "Salt and Rope", "Slow films about boats, knots and the people who still use them. New film most Tuesdays.", avatarUrl = DrawnPictures.channel("Salt", 0), bannerUrl = if (banner) DrawnPictures.video(1) else null, subscriberCount = 214_000, handle = "@saltandrope", videoCount = 312),
                    tabs = listOf(ChannelTab(ChannelTabKind.FEATURED, "Home", selected = true), ChannelTab(ChannelTabKind.VIDEOS, "Videos"), ChannelTab(ChannelTabKind.PLAYLISTS, "Playlists")),
                    initialPage = ChannelTabPage(shelves = List(4) { ChannelShelf("Shelf ${it + 1}", videos.map { v -> ChannelItem.Video(v) }) }),
                ))
            }
        }
        val f = buildFixture(dark = dark, withDownloads = downloads, extractorOverride = extractor)
        f.settings.set(LookSettings.translucentNavBar, true); f.look()
        f.navigator.push(Route.Channel("UCsalt", "Salt and Rope"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }
        waitForIdle(); settle(); landed.complete(Unit); waitForIdle(); settle()
        screenshot("channel/$name")
        body()
    }
    private fun DesktopComposeUiTest.box(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun DesktopComposeUiTest.count(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size

    /** The page's own bar: the shell's header above it has the same tag. */
    private fun DesktopComposeUiTest.pageBar() = onAllNodesWithTag("topbar", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.maxBy { it.bottom }

    private fun DesktopComposeUiTest.wideRules(width: Int) {
        val bar = pageBar(); val id = box("channel.identity"); val banner = box("channel.banner"); val tabs = box("channel.tabs"); val list = box("channel.list")
        assertTrue(id.top >= bar.bottom - 1f, "the identity column starts below the bar: $id, $bar")
        assertTrue(banner.left >= id.right && banner.top >= bar.bottom, "the banner is beside the column and whole: $banner")
        assertTrue(kotlin.math.abs(banner.width / banner.height - 1060f / 175f) < 0.3f, "in the shape of YouTube's banner: $banner")
        assertTrue(tabs.top >= banner.bottom && tabs.left >= id.right, "the tabs are under the banner: $tabs")
        assertTrue(list.left <= id.right + 2f && list.right >= width - 1f, "the list fills the room beside the column: $list")
        val about = box("channel.aboutTrigger"); val words = onNodeWithText("Slow films", substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(words.left - about.left >= 8f && words.top - about.top >= 4f, "the about text keeps clear of its round corners: $words in $about")
        val edge = box("channel.name").left
        for ((what, left) in listOf("handle" to box("channel.handle").left, "stats" to box("channel.stats").left, "about" to words.left, "subscribe" to box("channel.subscribe").left, "rhythm" to onNodeWithText("About one a week", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left))
            assertTrue(kotlin.math.abs(left - edge) <= 1f, "$what starts at $left and the name at $edge")
        onNodeWithTag("channel.aboutTrigger").performMouseInput { moveTo(center) }; waitForIdle(); settle()
        screenshot("channel/wide-about-hover-$width")
        onNodeWithTag("channel.list").performMouseInput { moveTo(center); scroll(20f) }; waitForIdle(); settle()
        screenshot("channel/wide-scrolled-$width")
        assertTrue(count("channel.subscribe") == 1 && count("channel.subscribe.bar") == 0, "one Subscribe, in the column")
        assertTrue(box("channel.identity").top == id.top, "the column stays")
        assertTrue(kotlin.math.abs(box("channel.tabs").top - bar.bottom) <= 1f, "the tabs stop under the bar: ${box("channel.tabs")}")
    }

    @Test fun wideWindow() = wideHome("wide-1920", 1920, dark = true) { wideRules(1920) }
    @Test fun ordinaryWindow() = wideHome("wide-1200", 1200) { wideRules(1200) }
    @Test fun aMediumWindowHasNoRoomForTheColumn() = wideHome("medium-800", 800) {
        assertTrue(count("channel.identity") == 0, "the header is in the list")
        assertTrue(box("channel.banner").top >= pageBar().bottom - 1f, "and its banner is whole")
        assertTrue(count("channel.subscribe") == 1)
    }
    /** The switch that comes with a subscription has its words on the left edge of the column and its switch on the right one, and says all of them. */
    @Test fun theDownloadSwitchIsInLineWithTheColumn() = wideHome("wide-subscribed", 1920, dark = true, downloads = true, look = { settings.set(LookSettings.colorScheme, ColorPalette.SAKURA) }) {
        onNodeWithTag("channel.subscribe").performClick(); waitForIdle(); settle(); settle()
        screenshot("channel/wide-subscribed")
        val words = onNodeWithText("Download new videos automatically", useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(kotlin.math.abs(words.boundsInRoot.left - box("channel.name").left) <= 1f, "the words start at ${words.boundsInRoot.left} and the name at ${box("channel.name").left}")
        val lines = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        words.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(lines)
        assertTrue(!lines.single().hasVisualOverflow && !lines.single().isLineEllipsized(lines.single().lineCount - 1), "all the words are shown")
        onNodeWithTag("channel.autoDownload").performMouseInput { moveTo(center) }; waitForIdle(); settle()
        screenshot("channel/wide-subscribed-hover")
    }
    @Test fun wideWindowWithoutABanner() = wideHome("wide-no-banner", 1920, dark = true, banner = false) {
        assertTrue(count("channel.banner") == 0)
        assertTrue(box("channel.tabs").top - pageBar().bottom in 0f..32f, "no hole where the banner would be")
    }

    /** The side bar, the channel's column and the list are one surface: across the window, at any height, the bare page has one colour. Sakura's wash was once grey. */
    private fun oneSurface(palette: ColorPalette, dark: Boolean, black: Boolean = false, folded: Boolean = false) {
        val name = "one-surface-${palette.name.lowercase()}-${if (black) "black" else if (dark) "dark" else "light"}${if (folded) "-folded" else ""}"
        wideHome(name, 1400, dark = dark, look = { settings.set(LookSettings.colorScheme, palette); settings.set(LookSettings.amoled, black); settings.set(LookSettings.railCollapsed, folded) }) {
            val map = onAllNodes(isRoot()).onLast().captureToImage().toPixelMap()
            val rail = box(com.greenaltambe.vela.ui.look.ComponentIds.SIDE_RAIL); val id = box("channel.identity"); val list = box("channel.list")
            fun near(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) = maxOf(kotlin.math.abs(a.red - b.red), kotlin.math.abs(a.green - b.green), kotlin.math.abs(a.blue - b.blue)) <= 0.02f
            for (y in listOf(rail.top + 100f, 300f, 700f)) {
                val column = map[(id.right - 6f).toInt(), y.toInt()]; val page = map[(list.left + 6f).toInt(), y.toInt()]
                assertTrue(near(column, page), "$name at $y: the column is $column and the list $page")
            }
            // Below the wash the side bar and the page meet in the page's own colour.
            val bar = map[(rail.right - 4f).toInt(), 860]; val page = map[(id.left + 6f).toInt(), 860]
            assertTrue(near(bar, page), "$name: the side bar is $bar and the page $page")
            if (palette == ColorPalette.SAKURA) map[(id.left + 6f).toInt(), (id.top + 80f).toInt()].let { assertTrue(it.red > it.green + 0.03f && it.blue > it.green, "$name: the wash is pink, not grey: $it") }
        }
    }
    @Test fun sakuraIsOneSurface() { oneSurface(ColorPalette.SAKURA, dark = true); oneSurface(ColorPalette.SAKURA, dark = true, folded = true); oneSurface(ColorPalette.SAKURA, dark = false); oneSurface(ColorPalette.SAKURA, dark = true, black = true) }
    @Test fun otherSchemesAreOneSurface() { oneSurface(ColorPalette.OPEN_WATER, dark = true); oneSurface(ColorPalette.OPEN_WATER, dark = false); oneSurface(ColorPalette.OCEAN, dark = true); oneSurface(ColorPalette.EMERALD, dark = false); oneSurface(ColorPalette.YOUTUBE, dark = true); oneSurface(ColorPalette.YOUTUBE, dark = false) }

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
