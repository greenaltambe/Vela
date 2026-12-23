@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Back returns to a settings page where it was left; opening it anew starts at its top. */
class SettingsPlaceUiTest {
    private fun ComposeUiTest.settle() { waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle() }
    private fun ComposeUiTest.topOf(tag: String) = onNodeWithTag(tag).fetchSemanticsNode().positionInRoot.y

    /** Opens [row] of [list] after scrolling to it, goes back, and expects the row where it was. */
    private fun ComposeUiTest.opensAndReturns(f: Fixture, list: String, row: String) {
        onNodeWithTag(list).performScrollToNode(hasTestTag(row)); settle()
        // Clear of the floating bar, which would take the tap.
        if (topOf(row) > 300f) { onNodeWithTag(list).performTouchInput { swipeUp(startY = 300f, endY = 150f, durationMillis = 600) }; settle() }
        val scrolled = onNodeWithTag(list).fetchSemanticsNode().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)!!.value()
        assertTrue(scrolled > 0f, "$list has to be scrolled for this to test anything")
        val before = topOf(row)
        val page = f.navigator.current
        onNodeWithTag(row).performClick(); settle()
        assertEquals(page, f.navigator.previous, "$row opens a page over $page")
        runOnIdle { f.navigator.back() }; settle()
        assertEquals(before, topOf(row), 1f, "$row after Back")
    }

    @Test fun backKeepsThePlaceInTheListAndInNestedPages() = runDesktopComposeUiTest(400, 500) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Settings)
        setContent { AppUnderTest(f) }; settle()
        opensAndReturns(f, "settings.list", "settings.page.auto")
        opensAndReturns(f, "settings.list", "settings.page.health")
        runOnIdle { f.navigator.push(Route.Customize) }; settle()
        opensAndReturns(f, "customize.list", "customize.row.navigation")
        runOnIdle { f.navigator.back() }; settle()
        onNodeWithTag("settings.page.health").assertExists()   // still where the list was left, two pages up
        // A page that was left with Back starts at its top the next time, and so does Settings.
        runOnIdle { f.navigator.back() }; settle()
        runOnIdle { f.navigator.push(Route.Settings) }; settle()
        onNodeWithTag("settings.search.field").assertIsDisplayed()
    }

    @Test fun backKeepsTheSearch() = runDesktopComposeUiTest(400, 500) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Settings)
        setContent { AppUnderTest(f) }; settle()
        onNodeWithTag("settings.search.field").performTextInput("subtitle"); settle()
        val results = onAllNodes(SemanticsMatcher("result") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("settings.result.") == true })
        val count = results.fetchSemanticsNodes().size
        assertTrue(count > 0)
        results[0].performClick(); settle()
        runOnIdle { f.navigator.back() }; settle()
        assertEquals(count, results.fetchSemanticsNodes().size)
    }

    @Test fun onAWideWindowTheListKeepsItsPlaceBesideAPageThatCoversSettings() = runDesktopComposeUiTest(1200, 500) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Settings)
        setContent { AppUnderTest(f) }; settle()
        onNodeWithTag("settings.list").performScrollToNode(hasTestTag("settings.page.health")); settle()
        val before = topOf("settings.page.health")
        onNodeWithTag("settings.page.health").performClick(); settle()
        runOnIdle { f.navigator.push(Route.Diagnostics) }; settle()
        runOnIdle { f.navigator.back() }; settle()
        assertEquals(before, topOf("settings.page.health"), 1f)
    }
}
