@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/** Portrait sheets are compact: a menu takes well under 60% of a phone-sized window and its targets stay 48 dp (report 255). */
class CompactSheetsUiTest {
    private fun ComposeUiTest.open(): Fixture {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        return f
    }

    private fun ComposeUiTest.height(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }

    @Test fun shareSheetIsShort() = runDesktopComposeUiTest(400, 800) {
        open()
        onNodeWithTag("video.share").performScrollTo().performClick(); waitForIdle()
        val h = height("player.menu.sheet"); println("MEASURE share sheet $h dp, tile ${height("video.share.copy")} dp")
        assertTrue(h < 800 * 0.45f, "share sheet is $h dp of 800")
        assertTrue(height("video.share.copy") >= 72f, "tiles are at least 72 dp")
    }

    @Test fun saveSheetRowsAre48AndNewPlaylistComesFirst() = runDesktopComposeUiTest(400, 800) {
        open()
        onNodeWithTag("video.save").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("video.save.new").assertExists()
        println("MEASURE save sheet ${height("player.menu.sheet")} dp, row ${height("video.save.new")} dp")
        assertTrue(height("video.save.new") in 47.5f..60f, "row is ${height("video.save.new")} dp")
        assertTrue(height("player.menu.sheet") < 800 * 0.6f, "save sheet ${height("player.menu.sheet")}")
    }
}

/** The full title is readable: in the video menu (not cut) and, on desktop, in a hover tooltip (report 256). */
class FullTitleUiTest {
    @Test fun hoveringACardOnDesktopShowsTheWholeTitle() = runDesktopComposeUiTest(1280, 800) {
        val x = object : com.greenaltambe.vela.extractor.Extractor by FakeExtractor() {
            override suspend fun search(query: String, continuation: String?) = com.greenaltambe.vela.extractor.ExtractorResult.Success(com.greenaltambe.vela.extractor.Page(listOf(FakeData.videos[6]), null))
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Search("anything"))
        setContent { androidx.compose.runtime.CompositionLocalProvider(com.greenaltambe.vela.ui.platform.LocalVelaPlatform provides com.greenaltambe.vela.ui.platform.VelaPlatform.DESKTOP) { AppUnderTest(f) } }
        waitForIdle(); mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val card = onAllNodesWithTag("card.title", useUnmergedTree = true).onFirst()
        val title = card.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
        card.performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1500); waitForIdle()
        assertTrue(onAllNodesWithText(title, useUnmergedTree = true).fetchSemanticsNodes().size >= 2, "the title is on the card and in the tooltip")
    }
}
