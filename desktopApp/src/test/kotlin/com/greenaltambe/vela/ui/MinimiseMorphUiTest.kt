@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/**
 * A wide window shows the video page in two columns. Minimising must start from where the picture is (the left column), not from the whole
 * width: before, the first frame of the morph made the picture as wide as the window, which looked like fullscreen.
 */
class MinimiseMorphUiTest {
    private fun ComposeUiTest.playerWidth() = onNodeWithTag("video.player", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width

    @Test fun inATwoColumnWindowThePictureOnlyShrinksAsItMinimises() = runDesktopComposeUiTest(1400, 1000) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Video(FakeData.videos[0]))
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        val sheet = f.navigator.playerSheetState!!
        val open = playerWidth()
        val window = onRoot().fetchSemanticsNode().boundsInRoot.width
        assertTrue(open < window * 0.75f, "fully open, the picture is the left column: $open of $window")

        var last = open
        for (p in listOf(0.98f, 0.9f, 0.6f, 0.3f)) {
            runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(p) } }; waitForIdle()
            val w = playerWidth()
            assertTrue(w <= last + 2f, "at $p the picture is $w wide, after $last: it must not grow")
            last = w
        }
        // At the first step the related videos are still beside the picture.
        runOnUiThread { kotlinx.coroutines.runBlocking { sheet.snapProgress(0.98f) } }; waitForIdle()
        assertTrue(onAllNodesWithTag("video.side", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "related videos stay in their column")
    }
}
