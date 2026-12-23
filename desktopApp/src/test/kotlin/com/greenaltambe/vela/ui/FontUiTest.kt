@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Customize > Font. Writes pictures of the page and of Home in every font to build/screens/fonts. */
class FontUiTest {
    @Test fun choosingAFontChangesTheWholeAppAndTheMenuResetsIt() = runDesktopComposeUiTest(400, 1300) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        fun width() = onAllNodesWithTag("card.title", useUnmergedTree = true).fetchSemanticsNodes().map { it.size.width to it.size.height }
        val before = width()
        screenshot("fonts/home-FIGTREE")
        f.navigator.push(Route.CustomizePage("font")); waitForIdle()
        screenshot("fonts/page")
        for (font in AppFont.entries - AppFont.FIGTREE) {
            onNodeWithTag("customize.page.font").performScrollToNode(hasTestTag("font.${font.name}"))
            onNodeWithTag("font.${font.name}").performClick(); waitForIdle()
            onNodeWithTag("font.${font.name}").assertIsSelected()
            assertEquals(font, f.settings.resolve(LookSettings.font))
            f.navigator.back(); waitForIdle()
            screenshot("fonts/home-${font.name}")
            if (font == AppFont.YOUTUBE) assertNotEquals(before, width(), "the titles on Home are set in the new font")
            f.navigator.push(Route.CustomizePage("font")); waitForIdle()
        }
        screenshot("fonts/page-end")
        mainClock.advanceTimeBy(6_000)
        onNodeWithTag("customize.menu").performClick(); onNodeWithTag("customize.resetPage").performClick(); waitForIdle()
        assertEquals(AppFont.FIGTREE, f.settings.resolve(LookSettings.font))
    }

    @Test fun theWatchPageInYouTubeStyle() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.font, AppFont.YOUTUBE)
        setContent { AppUnderTest(f) }; waitForIdle()
        onAllNodesWithTag("card.title", useUnmergedTree = true).onFirst().performClick(); waitForIdle()
        screenshot("fonts/watch-YOUTUBE")
    }

}
