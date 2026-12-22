@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertTrue
import kotlin.time.Clock

/** Explore and Search on a phone: the field has the cursor at once, the recent searches and the suggestions end where the page's margin does. Pictures. */
class SearchLookUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(4) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }

    private fun phone(name: String, font: Float = 1f, route: Route, after: DesktopComposeUiTest.(Fixture) -> Unit = {}) = runDesktopComposeUiTest(360, 800) {
        val f = buildFixture(withDownloads = false)
        val now = Clock.System.now()
        listOf("sailing knots", "tomato soup", "desert documentary").forEach { f.services.searchHistory.add(it, now) }
        f.navigator.selectTab(if (route == Route.Explore) Route.Explore else Route.Home)
        if (route != Route.Explore) f.navigator.push(route)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID, LocalDensity provides Density(1f, font)) { AppUnderTest(f) } }
        waitForIdle(); settle()
        screenshot("search/$name")
        after(f)
    }

    @Test fun exploreHasTheHomeChipsWithIcons() = phone("explore-phone", route = Route.Explore) {
        onNodeWithTag("explore.topics").assertIsDisplayed()
        onNodeWithTag("explore.topic.Gaming").assertIsDisplayed()
    }

    @Test fun theFieldHasTheCursorWhenSearchOpens() = phone("search-start", route = Route.Search()) {
        onNodeWithTag("search.field").assertIsFocused()
        assertTrue(onAllNodesWithTag("search.recent").fetchSemanticsNodes().size == 3)
    }

    @Test fun theArrowOfARecentSearchPutsItInTheFieldWithoutSearching() = phone("search-fill", route = Route.Search()) { f ->
        onAllNodesWithTag("search.recent.fill").onFirst().performClick(); settle()
        assertTrue(onNodeWithTag("search.field").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text.trim() in listOf("sailing knots", "tomato soup", "desert documentary"))
        assertTrue(f.navigator.current == Route.Search(), "nothing is searched yet")
    }

    @Test fun searchLargeText() = phone("search-start-200", font = 2f, route = Route.Search())

    @Test fun theCrossesEndAsFarFromTheEdgeAsTheIconsBegin() = phone("search-edges", route = Route.Search()) {
        val row = onAllNodesWithTag("search.recent").onFirst().fetchSemanticsNode()
        val cross = onAllNodesWithTag("search.recent.remove").onFirst().fetchSemanticsNode()
        val left = row.positionInRoot.x
        val right = 360f - (cross.positionInRoot.x + cross.size.width)
        // The button's touch area reaches past the margin by the room around its icon; the icon itself ends at the margin.
        assertTrue(abs(left - (right + 14f)) <= 2f, "the first icon begins $left from the left, the cross area ends $right from the right")
    }

    @Test fun exploreOnDesktopHasNoFieldOfItsOwn() = runDesktopComposeUiTest(1200, 800) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Explore)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }
        waitForIdle(); settle()
        screenshot("search/explore-desktop")
        onNodeWithTag("explore.topics").assertIsDisplayed()
        onNodeWithTag("explore.search").assertDoesNotExist()
    }

    @Test fun exploreChipsStartWhereTheSearchFieldStartsAndReachTheEdge() = phone("explore-chips", route = Route.Explore) {
        val field = onNodeWithTag("explore.search").fetchSemanticsNode()
        val chip = onNodeWithTag("explore.topic.Gaming").fetchSemanticsNode()
        assertTrue(abs(field.positionInRoot.x - chip.positionInRoot.x) <= 1.5f, "search starts ${field.positionInRoot.x}, first chip ${chip.positionInRoot.x}")
        // A chip that begins inside the screen is drawn to the screen's edge, not cut off at the page margin: the last one in view is partly out of the window.
        val last = onAllNodesWithTag("explore.topics").onFirst().fetchSemanticsNode().children.maxOf { it.positionInRoot.x + it.size.width }
        assertTrue(last >= 359.5f, "the chips are cut at $last, short of the screen edge (360)")
    }
}
