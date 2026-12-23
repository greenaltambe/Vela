@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.NavPlace
import com.greenaltambe.vela.core.settings.NavRules
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals

/** Home without a button: the app opens on Subscriptions, Home's feed is never asked for, and nothing leads back to Home. */
class HomeHiddenUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private class Reads : AccountReads {
        var homeAsked = 0
        override suspend fun home(chip: String?, continuation: String?): HomePage? { homeAsked++; return HomePage(listOf(VideoSummary("v", "Title v", "UC", "C")), null) }
        override suspend fun recommended(): List<VideoSummary>? { homeAsked++; return null }
        override suspend fun playlists(): List<AccountPlaylist>? = null
        override suspend fun playlistVideos(playlistId: String): List<VideoSummary>? = null
    }

    private fun ComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.press(key: Key) { onRoot().performKeyInput { keyDown(Key.CtrlLeft); pressKey(key); keyUp(Key.CtrlLeft) }; waitForIdle() }

    @Test fun theAppOpensOnSubscriptionsAndNeverAsksForHomesFeed() = runDesktopComposeUiTest(1280, 800) {
        val reads = Reads()
        val f = buildFixture(withDownloads = false, reads = reads)
        f.services.accounts.addGoogle(GoogleIdentity("P", "p@example.com", null, "UC1"), jar)
        f.settings.set(LookSettings.phoneLayout, NavRules.PHONE.default.without(listOf(NavTab.HOME, NavTab.SHORTS)))
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(Route.Subscriptions, f.navigator.current)
        assertEquals(false, has("nav.tab.HOME")); assertEquals(false, has("home.list")); assertEquals(false, has("home.chips"))
        // The number keys follow the bar as it now is: Subs, Library, Search, and the notifications at the top.
        press(Key.Two); assertEquals(Route.Library, f.navigator.current)
        press(Key.One); assertEquals(Route.Subscriptions, f.navigator.current)
        // Whatever used to lead to Home (the app's mark, leaving Shorts) comes here instead.
        f.navigator.selectTab(Route.Library); f.navigator.selectTab(Route.Home); waitForIdle()
        assertEquals(Route.Subscriptions, f.navigator.current)
        // Leaving incognito lands here too.
        f.services.incognito.set(true); waitForIdle(); f.navigator.selectTab(Route.Library); waitForIdle()
        f.services.incognito.set(false); waitForIdle()
        assertEquals(Route.Subscriptions, f.navigator.current)
        assertEquals(0, reads.homeAsked, "Home's feed was never asked for")
    }

    @Test fun theSwitchActsAtOnceFromTheNavigationPage() = runDesktopComposeUiTest(400, 1500) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.CustomizePage("navigation"))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("customize.nav.menu.HOME", useUnmergedTree = true).performClick(); waitForIdle()
        onNodeWithTag("customize.nav.place.OFF", useUnmergedTree = true).performClick(); waitForIdle()
        assertEquals(NavPlace.OFF, f.settings.resolve(LookSettings.phoneLayout).placeOf(NavTab.HOME))
        assertEquals(false, has("nav.tab.HOME")); assertEquals(Route.CustomizePage("navigation"), f.navigator.current, "the page open stays")
        f.navigator.back(); waitForIdle(); assertEquals(Route.Subscriptions, f.navigator.current, "Back no longer leads to Home")
        f.settings.set(LookSettings.phoneLayout, NavRules.PHONE.default); waitForIdle()
        assertEquals(true, has("nav.tab.HOME")); assertEquals(Route.Subscriptions, f.navigator.current, "switching it on moves nobody")
    }
}
