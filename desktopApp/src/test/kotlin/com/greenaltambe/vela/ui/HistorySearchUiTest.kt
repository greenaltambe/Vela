@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asSkiaBitmap
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/** History's search button opens a field that filters the list (owner's report: the button did nothing). */
class HistorySearchUiTest {
    @Test fun aSearchReachesWatchesTheListHasNotLoaded() = runDesktopComposeUiTest(1280, 900) {
        val f = buildFixture(withDownloads = false)
        val old = f.services.history.recent().last()
        val now = f.services.clock.now()
        f.services.database.transaction { for (i in 1..600) f.services.history.markWatched("fill$i", "UCf", "Filler $i", 60_000, now) }
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        onNodeWithTag("history.search").performClick(); mainClock.advanceTimeBy(500); waitForIdle()
        onNodeWithTag("search.field").performTextInput(old.title.take(12))
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(old.title, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun aRemovedVideoStaysRemovedWhenThePageIsLeftAtOnce() = runDesktopComposeUiTest(1280, 900) {
        val f = buildFixture(withDownloads = false)
        val v = f.services.history.recent(1).single()
        f.navigator.selectTab(Route.Library); f.navigator.push(Route.History)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        fun remove() {
            onAllNodes(hasTestTag("history.row"), useUnmergedTree = true).onFirst().performTouchInput { longClick() }
            mainClock.advanceTimeBy(1000); waitForIdle()
            onNodeWithTag("history.deleteSelected").performClick(); mainClock.advanceTimeBy(500); waitForIdle()
        }
        fun kept() = f.services.history.recent().any { it.videoId == v.videoId }
        remove(); f.navigator.back(); waitForIdle()
        onNodeWithTag("undo.action").performClick(); mainClock.advanceTimeBy(8_000); waitForIdle()
        assertTrue(kept(), "Undo still works after leaving")
        f.navigator.push(Route.History); waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        remove(); f.navigator.back(); waitForIdle()
        waitUntil("removed once the message is gone (its 5 seconds are real ones)", 10_000) { !kept() }
    }

    @Test fun signingInOffersTheHistoryKeptWithoutAnAccount() = runDesktopComposeUiTest(1280, 900) {
        val f = buildFixture(withDownloads = false)
        val mine = f.services.history.count()
        setContent { AppUnderTest(f) }; waitForIdle()
        val g = f.services.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("P", "p@example.com", null, "UC1"),
            com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SAPISID", "x", ".youtube.com"))))
        f.services.accounts.signedInNow.value = g.id
        waitUntil(timeoutMillis = 5_000) { mainClock.advanceTimeBy(100); onAllNodesWithTag("history.copy").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("history.copy").performClick(); waitForIdle(); mainClock.advanceTimeBy(500); waitForIdle()
        assertTrue(mine > 0 && f.services.history.count() == mine)
        onNodeWithTag("history.copy").assertDoesNotExist()
    }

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
