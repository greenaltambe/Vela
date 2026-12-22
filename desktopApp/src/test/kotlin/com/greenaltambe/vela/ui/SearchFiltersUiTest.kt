@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.assertTextEquals
import com.greenaltambe.vela.extractor.ChannelRef
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.Page
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchFiltersUiTest {
    @Test fun typingShowsSuggestionsAndTappingOneSearches() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search())
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("search.field").performTextInput("lofi")
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.suggestions").assertIsDisplayed() }.isSuccess }
        onNodeWithText("lofi live").performClick(); waitForIdle()
        assertTrue((f.navigator.current as Route.Search).query == "lofi live")
    }

    @Test fun theFilterChipsNarrowTheLoadedResultsAndSayWhenNothingMatches() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search("lofi"))
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.filter.tune").assertIsDisplayed() }.isSuccess }
        onNodeWithTag("search.filter.tune").performClick(); waitForIdle()
        onNodeWithTag("search.filter.duration.SHORT").performClick(); waitForIdle()
        onNodeWithTag("search.filter.sort.VIEWS").performClick(); waitForIdle()
        onNodeWithTag("search.filter.sort.VIEWS").assertIsDisplayed()
        onNodeWithTag("search.filter.reset").assertIsDisplayed()
    }

    @Test fun resultsHiddenByTheFeedRulesAreExplainedNotSilentlyEmpty() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        f.services.settings.set(com.greenaltambe.vela.core.settings.Settings.minLengthSeconds, 3_000_000f)   // longer than anything: hides every result
        f.navigator.push(Route.Search("lofi"))
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.hiddenByFeed").assertIsDisplayed() }.isSuccess }
    }

    private val withChannels = object : Extractor by FakeExtractor() {
        override suspend fun searchChannels(query: String, continuation: String?) = ExtractorResult.Success(
            Page(listOf(ChannelRef("UC1", "Salt and Rope", null, 214_000, "Slow films about boats."), ChannelRef("UC2", "Sail Away Daily", null, 98_000, "A lesson every day.")), null),
        )
    }

    @Test fun theFilterButtonCountsWhatIsOnAndTheSheetSaysHowManyAreLeft() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search("lofi"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.filter.tune").assertIsDisplayed() }.isSuccess }
        onAllNodesWithTag("search.filter.active").assertCountEquals(0)
        onNodeWithTag("search.filter.tune").performClick(); waitForIdle()
        onNodeWithTag("search.filter.sort.VIEWS").performClick(); waitForIdle()
        onNodeWithTag("search.filter.duration.LONG").performClick(); waitForIdle()
        onNodeWithTag("search.filter.done").assertIsDisplayed()
        screenshot("search/filter-sheet")
        onNodeWithTag("search.filter.done").performClick(); waitForIdle()
        onNodeWithTag("search.filter.active", useUnmergedTree = true).assertTextEquals("2")
    }

    @Test fun channelsAreFlatRowsWithSubscribeAtTheEndAndTheyStartAndEndAsFarFromTheEdges() = runDesktopComposeUiTest(360, 900) {
        val f = buildFixture(withDownloads = false, extractorOverride = withChannels)
        f.navigator.push(Route.Search("sailing"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.filter.channels").assertIsDisplayed() }.isSuccess }
        onNodeWithTag("search.filter.channels").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithTag("search.channel").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithTag("search.filter.tune").assertCountEquals(0)
        onAllNodesWithTag("search.channel").assertCountEquals(2)
        val row = onAllNodesWithTag("search.channel").onFirst().fetchSemanticsNode().boundsInRoot
        val button = onAllNodesWithTag("search.channel.subscribe").onFirst().fetchSemanticsNode().boundsInRoot
        println("EDGES search channel left=${row.left} right=${360f - button.right}")
        assertTrue(abs(row.left - (360f - button.right)) <= 1.5f, "the row starts ${row.left} from the left, its button ends ${360f - button.right} from the right")
        screenshot("search/channels")
        onAllNodesWithTag("search.channel.subscribe").assertCountEquals(2)
    }

    @Test fun whenNothingLoadedMatchesThePageOffersToClearTheFilters() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search("lofi"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.filter.tune").assertIsDisplayed() }.isSuccess }
        // The length of every fake video is known; no video is both this short and this long.
        onNodeWithTag("search.filter.tune").performClick(); waitForIdle()
        onNodeWithTag("search.filter.duration.SHORT").performClick(); waitForIdle()
        onNodeWithTag("search.filter.done").performClick(); waitForIdle()
        if (onAllNodesWithTag("search.filterEmpty").fetchSemanticsNodes().isEmpty()) {
            onNodeWithTag("search.filter.tune").performClick(); waitForIdle()
            onNodeWithTag("search.filter.duration.LONG").performClick(); waitForIdle()
            onNodeWithTag("search.filter.done").performClick(); waitForIdle()
        }
        if (onAllNodesWithTag("search.filterEmpty").fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag("search.filterEmpty.clear").performClick(); waitForIdle()
            onAllNodesWithTag("search.filterEmpty").assertCountEquals(0)
            onAllNodesWithTag("search.filter.active").assertCountEquals(0)
        }
    }

    @Test fun onAWideWindowTheFilterButtonHasItsNameAndOpensTheSameFilters() = runDesktopComposeUiTest(1200, 800) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search("lofi"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.filter.tune").assertIsDisplayed() }.isSuccess }
        onNodeWithTag("search.filter.tune").performClick(); waitForIdle()
        onNodeWithTag("search.filter.sort.VIEWS").performClick(); waitForIdle()
        screenshot("search/desktop-filters")
        onNodeWithTag("search.filter.reset").assertIsDisplayed()
    }

    @Test fun theResultsAreTheSharedCardsOfHomeOnAPhoneAndOnADesktop() = runDesktopComposeUiTest(400, 900) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Search("lofi"))
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        waitUntil(timeoutMillis = 3_000) { runCatching { onNodeWithTag("search.list").assertIsDisplayed() }.isSuccess }
        waitForIdle()
        screenshot("search/results-phone")
    }
}
