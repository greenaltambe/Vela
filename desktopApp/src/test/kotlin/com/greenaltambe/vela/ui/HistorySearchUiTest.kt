@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asSkiaBitmap
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/** History's search button opens a field that filters the list (owner's report: the button did nothing). */
class HistorySearchUiTest {
    @Test fun theSearchButtonOpensAFieldThatFilters() = runDesktopComposeUiTest(1280, 900) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        // Scrolled down first: the field must still come into view, with the cursor in it.
        onNodeWithTag("history.list").performScrollToIndex(6); waitForIdle()
        onNodeWithTag("history.search").performClick(); waitForIdle()
        mainClock.advanceTimeBy(500); waitForIdle()
        onNodeWithTag("search.field").assertIsDisplayed().assertIsFocused()
        val title = FakeData.videos[1].title
        onNodeWithTag("search.field").performTextInput(title.take(12)); waitForIdle()
        mainClock.advanceTimeBy(500); waitForIdle()
        assertTrue(onAllNodesWithText(FakeData.videos[1].title, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(onAllNodesWithText(FakeData.videos[3].title, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "others filtered out")
    }
}
