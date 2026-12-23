@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class, androidx.compose.ui.InternalComposeUiApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.AuthState
import com.greenaltambe.vela.auth.Cookie
import com.greenaltambe.vela.auth.CookieJar
import com.greenaltambe.vela.auth.GoogleIdentity
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With a status bar over the top of the window, as on a phone: a warning starts below it on every page, and the page under the warning leaves no second gap for it. */
class StatusBarUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private val identity = GoogleIdentity("Test Person", "test.person@example.com", null, "UCtest")
    private val bar = 60
    private val insets = object : PlatformWindowInsets {
        override val statusBars = PlatformInsets(top = bar)
        override val systemBars = PlatformInsets(top = bar)
    }

    private fun check(translucent: Boolean) = runDesktopComposeUiTest(400, 800) {
        val f = buildFixture(withDownloads = false)
        f.settings.set(LookSettings.translucentNavBar, translucent)
        val g = f.services.accounts.addGoogle(identity, jar)
        f.services.accounts.setAuthState(g.id, AuthState.NEEDS_RELOGIN)
        setContent { CompositionLocalProvider(LocalPlatformWindowInsets provides insets) { AppUnderTest(f) } }; waitForIdle()
        val pages = listOf(
            Route.Home, Route.Library, Route.Subscriptions, Route.Settings, Route.Accounts, Route.SettingsPage("playback"), Route.Customize, Route.AccountActivity, Route.Health,
            Route.History, Route.Notifications, Route.ManageSubscriptions, Route.Search("cats"), Route.Channel("UC1", "Channel"), Route.Shorts,
        )
        for (page in pages) {
            runOnIdle { f.navigator.selectTab(page) }
            waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
            val banner = onNodeWithTag("account.banner").fetchSemanticsNode().boundsInRoot
            assertTrue(banner.top >= bar, "$page: the warning starts at ${banner.top}, behind the status bar")
            val back = onAllNodesWithTag("nav.back").fetchSemanticsNodes()
            // The header is a bar's height at most: a second gap for the status bar would push the arrow further down.
            back.forEach { assertTrue(it.boundsInRoot.top - banner.bottom in -bar.toFloat()..20f || it.boundsInRoot.bottom <= banner.top, "$page: the arrow is ${it.boundsInRoot.top - banner.bottom} under the warning") }
        }
        // Without a warning the page itself keeps clear of the status bar again.
        runOnIdle { f.services.accounts.setAuthState(g.id, AuthState.OK); f.navigator.selectTab(Route.Home); f.navigator.push(Route.Accounts) }
        waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        onNodeWithTag("account.banner").assertDoesNotExist()
        assertEquals(true, onNodeWithTag("nav.back").fetchSemanticsNode().boundsInRoot.top >= bar)
        f.dir.deleteRecursively()
    }

    @Test fun warningsStayBelowTheStatusBarUnderSolidBars() = check(translucent = false)
    @Test fun warningsStayBelowTheStatusBarUnderTranslucentBars() = check(translucent = true)
}
