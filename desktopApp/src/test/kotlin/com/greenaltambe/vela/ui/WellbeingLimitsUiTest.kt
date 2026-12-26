@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.BreakReminder
import com.greenaltambe.vela.core.settings.FocusMode
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.ShortsLimit
import com.greenaltambe.vela.core.settings.Strictness
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.wellbeing.PlayState
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Digital wellbeing, second set: Calm Home, Focus mode, the strictness levels as the viewer sees them, and the note about a loosened limit. */
class WellbeingLimitsUiTest {
    private val relatedCalls = AtomicInteger()
    private fun fixture() = buildFixture(withDownloads = false, extractorOverride = object : Extractor by FakeExtractor() {
        override suspend fun related(videoId: String): ExtractorResult<List<VideoSummary>> { if (videoId == FakeData.videos[0].id) relatedCalls.incrementAndGet(); return ExtractorResult.Success(FakeData.videos.drop(1).take(6)) }
    })

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun calmHomeReplacesTheFeed() = runDesktopComposeUiTest(800, 1200) {
        val f = fixture()
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1_000); waitForIdle()
        assertTrue(!has("home.calm"), "ordinary Home by default")
        f.services.settings.set(Settings.calmHome, true)
        mainClock.advanceTimeBy(500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { has("home.calm") }
        onNodeWithTag("home.calm.note", useUnmergedTree = true).assertTextContains("Calm Home", substring = true)
    }

    /** In a wide window the subscription videos are a grid of cards, not rows with a picture as wide as half the window (owner's screenshot). */
    @Test fun calmHomeIsAGridInAWideWindow() = runDesktopComposeUiTest(1600, 1000) {
        val f = fixture()
        f.services.settings.set(Settings.calmHome, true)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { has("calm.subscription") }
        val cards = onAllNodesWithTag("calm.subscription", useUnmergedTree = true).fetchSemanticsNodes()
        val widths = cards.map { it.boundsInRoot.width }
        assertTrue(widths.all { it < 600f }, "card widths $widths")
        assertTrue(cards.map { it.boundsInRoot.top }.distinct().size < cards.size, "several cards share a row")
    }

    /** The cards of both rows have the menu of other videos, and what it takes away leaves its row at once. */
    @Test fun calmHomeRowsHaveTheVideoMenu() = runDesktopComposeUiTest(400, 1600) {
        val f = fixture()
        val later = f.services.playlists.watchLaterId()
        if (f.services.playlists.items(later).isEmpty()) f.services.playlists.add(later, FakeData.videos.take(2), kotlin.time.Clock.System.now())
        f.services.settings.set(Settings.calmHome, true)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        fun dots(row: String) = onAllNodes(hasTestTag("video.menu") and hasAnyAncestor(hasTestTag("$row.item")), useUnmergedTree = true)
        waitUntil(timeoutMillis = 10_000) { dots("calm.continue").fetchSemanticsNodes().isNotEmpty() && dots("calm.watchLater").fetchSemanticsNodes().isNotEmpty() }
        screenshot("calm-home-menus")

        val started = f.services.history.continueWatching().first()
        fun card() = onAllNodes(hasText(started.title, substring = true) and hasAnyAncestor(hasTestTag("calm.continue.item")), useUnmergedTree = true).fetchSemanticsNodes().size
        assertTrue(card() > 0)
        dots("calm.continue")[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.removeContinue").performScrollTo().performClick(); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { card() == 0 }

        val saved = f.services.playlists.items(later).size
        dots("calm.watchLater")[0].performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("video.menu.watchLater").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { f.services.playlists.items(later).size == saved - 1 }
    }

    @Test fun focusModeHidesRelatedAndCalmsHome() = runDesktopComposeUiTest(1400, 1000) {
        val f = fixture()
        f.services.settings.set(Settings.focusMode, FocusMode.ON)
        setContent { AppUnderTest(f) }; waitForIdle()
        mainClock.advanceTimeBy(1_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { has("home.calm") }
        onNodeWithTag("home.calm.note", useUnmergedTree = true).assertTextContains("Focus mode", substring = true)
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { has("video.title") }
        assertTrue(onAllNodesWithText("Up next", useUnmergedTree = true).fetchSemanticsNodes().isEmpty(), "no related section")
        assertEquals(0, relatedCalls.get())
    }

    /** With related videos hidden, a wide window's right column has the comments instead of standing empty; it never has a close button. */
    @Test fun hiddenRelatedLeavesTheCommentsInTheRightColumn() = runDesktopComposeUiTest(1400, 1000) {
        val f = fixture()
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.replaceWithVideo(FakeData.videos[0]); waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        waitUntil(timeoutMillis = 10_000) { has("video.side") }
        assertTrue(!has("comments.sheet"), "with the next videos shown, the column has those")
        f.services.settings.set(Settings.hideRelated, true)
        mainClock.advanceTimeBy(1_000); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { has("comments.sheet") }
        assertTrue(!has("video.side"))
        assertTrue(!has("video.panel.close"), "it is part of the page: no close button")
        assertTrue(!has("video.panel.handle"), "and no pull bar")
    }

    /** Over the Shorts limit with a Short playing: the question appears, as strict as chosen. */
    private fun ComposeUiTest.shortsLimitReached(strictness: Strictness): Fixture {
        val f = fixture()
        f.services.settings.set(Settings.shortsDailyLimit, ShortsLimit.M15)
        f.services.settings.set(Settings.shortsStrictness, strictness)
        f.services.wellbeing.shortsUsage.add(16 * 60_000L)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.services.wellbeing.register { PlayState(playing = true, inShorts = true) }
        mainClock.advanceTimeBy(2_500); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { has("wellbeing.dialog") }
        return f
    }

    @Test fun remindOffersMoreAtOnce() = runDesktopComposeUiTest(800, 1200) {
        val f = shortsLimitReached(Strictness.REMIND)
        onNodeWithTag("shorts.more").assertIsEnabled().performClick(); waitForIdle()
        assertTrue(!has("wellbeing.dialog"))
        assertTrue(f.services.wellbeing.hold.value == null)
    }

    @Test fun delayCountsDownBeforeMore() = runDesktopComposeUiTest(800, 1200) {
        shortsLimitReached(Strictness.DELAY)
        onNodeWithTag("shorts.more").assertIsNotEnabled().assertTextContains("5 more minutes in", substring = true)
        onNodeWithTag("shorts.leave").assertIsEnabled()
    }

    @Test fun lockOffersNoWayOn() = runDesktopComposeUiTest(800, 1200) {
        val f = shortsLimitReached(Strictness.LOCK)
        assertTrue(!has("shorts.more"))
        onNodeWithTag("wellbeing.text", useUnmergedTree = true).assertTextContains("until tomorrow", substring = true)
        onNodeWithTag("shorts.leave").performClick(); waitForIdle()
        assertTrue(!has("wellbeing.dialog"))
        assertEquals(false, f.services.wellbeing.hold.value?.shown, "the lock stays, quietly")
    }

    @Test fun aLoosenedDelayIsExplainedOnTheSettingsPage() = runDesktopComposeUiTest(800, 700) {
        val f = fixture()
        f.services.settings.set(Settings.breakReminder, BreakReminder.M30)
        f.services.settings.set(Settings.breakStrictness, Strictness.DELAY)
        assertTrue(f.services.wellbeing.keptUntilLater().isEmpty())
        f.services.settings.set(Settings.breakReminder, BreakReminder.OFF)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.SettingsPage("wellbeing")); waitForIdle()
        onNodeWithTag("wellbeing.kept", useUnmergedTree = true).assertTextContains("until tomorrow", substring = true)
        // The Focus mode block may be below the fold (CI's fonts make rows taller): scroll to its switch first.
        onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Focus mode") and hasClickAction()); waitForIdle()
        assertEquals(2, onAllNodesWithText("Focus mode", useUnmergedTree = true).fetchSemanticsNodes().size, "the block and its switch")
    }
}
