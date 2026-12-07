@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every page change moves the same way: a tab, a pushed page and the search page come in with the same slide from the same side; Back and an
 * earlier tab from the other side; a replace (a new search) only cross-fades. Measured as where the incoming page stands part-way through.
 */
class PageTransitionUiTest {
    /** The incoming page's left edge (unclipped, so a page still partly off the left of the window reads negative) [ms] into the change made by [act]. */
    private fun ComposeUiTest.leftDuring(tag: String, ms: Long = 64, act: () -> Unit): Float {
        mainClock.autoAdvance = false
        act()
        mainClock.advanceTimeBy(ms)
        val left = onAllNodesWithTag("destination.$tag").fetchSemanticsNodes().last().positionInRoot.x
        mainClock.autoAdvance = true
        waitForIdle()
        return left
    }

    @Test fun tabsPushesBackAndSearchAllMoveAlike() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val tab = leftDuring("Subscriptions") { f.navigator.selectTab(Route.Subscriptions) }
        val search = leftDuring("Search") { f.navigator.push(Route.Search()) }
        val back = leftDuring("Subscriptions") { f.navigator.back() }
        val push = leftDuring("History") { f.navigator.push(Route.History) }
        val replace = leftDuring("Search") { f.navigator.push(Route.Search()) }.let { leftDuring("Search") { f.navigator.replace(Route.Search("cats")) } }
        f.navigator.selectTab(Route.Library); waitForIdle()
        val earlierTab = leftDuring("Home") { f.navigator.selectTab(Route.Home) }
        println("page offsets at 64 ms: tab=$tab search=$search back=$back push=$push replace=$replace earlierTab=$earlierTab")
        assertTrue(tab > 1f, "a later tab comes in from the right: $tab")
        assertEquals(tab, search, 1f, "the search page moves like a tab: $search vs $tab")
        assertEquals(tab, push, 1f, "a pushed page moves like a tab: $push vs $tab")
        assertTrue(back < -1f && earlierTab < -1f, "Back and an earlier tab come in from the left: $back, $earlierTab")
        assertEquals(-tab, back, 1f, "Back mirrors a push")
        assertEquals(0f, replace, 0.5f, "a replace does not slide")
    }
}
