@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncognitoUiTest {
    private fun ComposeUiTest.exists(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** The phone: one switch, a bar with Exit on every screen, and nothing visited meanwhile left behind. */
    @Test fun theProfileMenuTurnsItOnAndTheBarTurnsItOff() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        assertFalse(exists("incognito.bar"))
        onNodeWithTag("profile.button").performClick(); waitForIdle()
        onNodeWithTag("profile.incognito").performClick(); waitForIdle()
        assertTrue(f.services.incognito.on)
        // A switch leaves its menu open, so that it shows what it did. A tap beside it closes it.
        onAllNodes(isRoot()).onLast().performTouchInput { click(androidx.compose.ui.geometry.Offset(200f, 100f)) }; waitForIdle()
        assertFalse(exists("profile.menu"))
        onNodeWithTag("incognito.bar").assertExists()
        assertTrue(exists("profile.incognitoIcon"))
        assertFalse(exists("home.signin"), "there is nothing to sign in to in incognito")
        screenshot("incognito-home-phone")

        f.navigator.push(Route.Search("private words")); waitForIdle()
        onNodeWithTag("incognito.bar").assertExists()
        assertTrue(f.services.searchHistory.recent().isEmpty(), "the search is not kept")

        onNodeWithTag("incognito.exit").performClick(); waitForIdle()
        assertFalse(f.services.incognito.on); assertFalse(exists("incognito.bar"))
        assertEquals(Route.Home, f.navigator.current)
        assertFalse(f.navigator.canGoBack, "Back must not reach the search again")
        assertTrue(f.services.searchHistory.recent().isEmpty(), "leaving records nothing")
    }

    @Test fun homeLeavesOutContinueWatchingAndSubscriptionsInIncognito() = runDesktopComposeUiTest(500, 2400) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 5_000) { exists("home.continueWatching") && exists("home.shelf.SUBSCRIPTIONS") }
        f.services.incognito.set(true); waitForIdle()
        mainClock.advanceTimeBy(2_000); waitForIdle()
        assertFalse(exists("home.continueWatching")); assertFalse(exists("home.shelf.SUBSCRIPTIONS")); assertFalse(exists("home.shelf.SHORTS"))
        assertTrue(exists("home.incognito"), "an almost empty Home says why")
        screenshot("incognito-home-card")
        f.services.incognito.set(false); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { exists("home.continueWatching") && exists("home.shelf.SUBSCRIPTIONS") }
    }

    @Test fun aSearchOutsideIncognitoIsKeptAsBefore() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.Search("open words")); waitForIdle()
        assertEquals(listOf("open words"), f.services.searchHistory.recent())
    }

    @Test fun openInIncognitoFromACardTurnsItOnAndClosingThePlayerLeavesItOn() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        onAllNodesWithTag("video.menu")[0].performClick(); waitForIdle()
        onNodeWithTag("video.menu.incognito").performScrollTo().performClick(); waitForIdle()
        assertTrue(f.services.incognito.on)
        val playing = f.navigator.nowPlaying
        assertTrue(playing != null, "the video is open")
        f.navigator.playerSheetState!!.dismiss(); waitForIdle()
        assertEquals(null, f.navigator.nowPlaying)
        assertTrue(f.services.incognito.on, "closing the player changes nothing")
        onNodeWithTag("incognito.bar").assertExists()
        // Already incognito: the menu does not offer it again. (Incognito Home lists no videos, so a search's.)
        f.navigator.push(Route.Search("anything")); waitForIdle()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("video.menu").fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithTag("video.menu")[0].performClick(); waitForIdle()
        assertFalse(exists("video.menu.incognito"))
    }

    @Test fun exitStopsTheVideoOpenedInIncognitoAndForgetsTheQueue() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.services.incognito.set(true); waitForIdle()
        f.navigator.push(Route.Video(FakeData.videos[0])); waitForIdle()
        f.navigator.addToQueue(VideoSummary("queued", "Queued", "UC", "C"))
        f.services.incognito.set(false); waitForIdle()
        assertEquals(null, f.navigator.nowPlaying); assertTrue(f.navigator.queue.isEmpty()); assertTrue(f.navigator.played.isEmpty())
        assertEquals(Route.Home, f.navigator.current)
        assertTrue(f.services.history.recent(50).none { it.videoId == "queued" })
    }

    @Test fun openingTheShortOnScreenInIncognitoKeepsItInTheShortsPlayer() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        val short = FakeData.videos.first { it.isShort }
        f.navigator.push(Route.ShortsPlayer(short)); waitForIdle()
        onNodeWithTag("shorts.menu").performClick(); waitForIdle()
        onNodeWithText("Open in incognito").performScrollTo().performClick(); waitForIdle()
        assertTrue(f.services.incognito.on)
        assertEquals(Route.ShortsPlayer(short, stayOnChannel = true), f.navigator.current)
        assertEquals(null, f.navigator.nowPlaying, "no video page over the Shorts player")
    }

    @Test fun comingBackAfterAWhileAsks() = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.services.incognito.set(true)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.services.incognito.leftApp(0); f.services.incognito.returned(3_600_000) { false }; waitForIdle()
        onNodeWithTag("incognito.stay").performClick(); waitForIdle()
        assertTrue(f.services.incognito.on); assertFalse(exists("incognito.stay"))
        f.services.incognito.leftApp(0); f.services.incognito.returned(3_600_000) { false }; waitForIdle()
        onNodeWithTag("incognito.leave").performClick(); waitForIdle()
        assertFalse(f.services.incognito.on)
    }

    /** The desktop: the host shows it on its tabs, so there is no bar and the menu line says "tab". */
    @Test fun aHostThatShowsItItselfHasNoBarAndNamesItsOwnAction() = runDesktopComposeUiTest(1280, 800) {
        val f = buildFixture(withDownloads = false)
        val opened = mutableListOf<String>()
        val host = IncognitoActions("Open in incognito tab", openInIncognito = { opened += it.id }, openNormally = {})
        setContent { CompositionLocalProvider(LocalIncognitoHost provides host) { AppUnderTest(f) } }; waitForIdle()
        onAllNodesWithTag("video.menu")[0].performClick(); waitForIdle()
        onNodeWithText("Open in incognito tab").assertExists()
        onNodeWithTag("video.menu.incognito").performScrollTo().performClick(); waitForIdle()
        assertEquals(1, opened.size); assertFalse(f.services.incognito.on)
        f.services.incognito.set(true); waitForIdle()
        assertFalse(exists("incognito.bar")); assertTrue(exists("profile.incognitoIcon"))
    }
}
