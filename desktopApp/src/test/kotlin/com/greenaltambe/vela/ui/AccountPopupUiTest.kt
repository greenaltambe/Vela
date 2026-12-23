@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The account popup and About: a floating sheet with touch, a menu under the picture and a card in the middle with a mouse. Pictures. */
class AccountPopupUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private val opened = mutableListOf<String>()

    private fun ComposeUiTest.exists(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.press(tag: String) { onNodeWithTag(tag).performScrollTo().performClick(); settle() }
    private fun ComposeUiTest.settle() { repeat(3) { mainClock.advanceTimeBy(400); waitForIdle() } }

    private fun popup(name: String, touch: Boolean = true, accounts: Int = 2, dark: Boolean = false, font: Float = 1f, seeThrough: Boolean = false, check: DesktopComposeUiTest.(Fixture) -> Unit = {}) =
        runDesktopComposeUiTest(if (touch) 360 else 1280, 800) {
            val f = buildFixture(dark = dark, withDownloads = false)
            f.services.settings.set(LookSettings.translucentNavBar, seeThrough)
            // The last one added is the active one.
            (accounts downTo 1).forEach { f.services.accounts.addGoogle(GoogleIdentity(if (it == 1) "Mira Holm" else "Studio Holm", "p$it@example.com", null, "UC$it"), jar) }
            val links = object : UriHandler { override fun openUri(uri: String) { opened += uri } }
            setContent { CompositionLocalProvider(LocalVelaPlatform provides if (touch) VelaPlatform.ANDROID else VelaPlatform.DESKTOP, LocalDensity provides Density(1f, font), LocalUriHandler provides links) { AppUnderTest(f) } }
            waitForIdle()
            onNodeWithTag("profile.button").performClick(); settle()
            onNodeWithTag("profile.menu").assertExists()
            screenshot("popups/$name")
            check(f)
        }

    @Test fun oneTapSwitchesToAnotherAccount() = popup("account-phone") { f ->
        onNodeWithTag("profile.name").assertTextEquals("Mira Holm")
        assertEquals(2, onAllNodesWithTag("profile.switchTo").fetchSemanticsNodes().size, "the other account and Local, without unfolding anything")
        onNodeWithText("Studio Holm").performClick(); settle()
        assertEquals("Studio Holm", f.services.accounts.active.value.displayName)
        assertFalse(exists("profile.menu"))
    }

    @Test fun signOutAsksAfterTheMenuHasClosed() = popup("account-phone-dark", dark = true) { f ->
        press("profile.signOut")
        assertFalse(exists("profile.menu"))
        onNodeWithTag("profile.signOut.confirm").performClick(); settle()
        assertEquals(AuthState.NEEDS_RELOGIN, f.services.accounts.all.value.single { it.displayName == "Mira Holm" }.authState, "the account stays, without its sign-in")
        assertFalse(exists("profile.signOut.confirm"))
        // The menu can be opened again: nothing of the last visit is left.
        onNodeWithTag("profile.button").performClick(); settle(); assertTrue(exists("profile.menu"))
    }

    @Test fun incognitoIsASwitchAndLeavesTheAccountsOut() = popup("account-phone-one", accounts = 1) { f ->
        press("profile.incognito")
        assertTrue(f.services.incognito.on)
        onNodeWithTag("profile.menu").assertExists()
        onNodeWithTag("profile.name").assertTextEquals("Incognito")
        assertFalse(exists("profile.switchTo")); assertFalse(exists("profile.add"))
        screenshot("popups/account-phone-incognito")
        press("profile.incognito")
        assertFalse(f.services.incognito.on); assertTrue(exists("profile.switchTo"))
    }

    @Test fun nobodySignedInGetsTheButton() = popup("account-phone-local", accounts = 0) {
        onNodeWithTag("profile.signIn").assertIsDisplayed()
        assertFalse(exists("profile.add")); assertFalse(exists("profile.signOut"))
    }

    /** With see-through bars a page with a header of its own is laid out in another way than Home, which must not start the popup anew. */
    private fun leaves(touch: Boolean, seeThrough: Boolean) = popup("account-leaves", touch, seeThrough = seeThrough) { f ->
        fun again() { f.navigator.back(); settle(); assertFalse(exists("profile.menu"), "nor on the way back"); onNodeWithTag("profile.button").performClick(); settle(); assertTrue(exists("profile.menu")) }
        press("profile.settings")
        assertEquals(Route.Settings, f.navigator.current); assertFalse(exists("profile.menu"), "Settings")
        again(); press("profile.add")
        assertEquals(Route.Accounts, f.navigator.current); assertFalse(exists("profile.menu"), "Add account")
        again(); press("profile.about")
        assertTrue(exists("about.text")); assertFalse(exists("profile.menu"), "About")
    }

    @Test fun whatItOpensClosesItWithAMouse() = leaves(touch = false, seeThrough = false)
    @Test fun whatItOpensClosesItWithAMouseAndSeeThroughBars() = leaves(touch = false, seeThrough = true)
    @Test fun whatItOpensClosesItWithTouch() = leaves(touch = true, seeThrough = false)
    @Test fun whatItOpensClosesItWithTouchAndSeeThroughBars() = leaves(touch = true, seeThrough = true)

    @Test fun largeText() = popup("account-phone-200", font = 2f) { press("profile.about"); screenshot("popups/about-phone-200") }

    @Test fun withAMouseItHangsUnderThePicture() = popup("account-desktop", touch = false) {
        val menu = onNodeWithTag("profile.menu").fetchSemanticsNode().boundsInWindow
        val button = onNodeWithTag("profile.button").fetchSemanticsNode().boundsInWindow
        assertTrue(menu.top >= button.center.y, "$menu under $button")
        assertTrue(abs(menu.right - (1280 - 16)) <= 1, "in line with the picture: $menu")
        onNodeWithTag("profile.name").assertTextEquals("Mira Holm")
        press("profile.about"); assertFalse(exists("profile.menu"))
        screenshot("popups/about-desktop")
        val card = onNodeWithTag("about.text").fetchSemanticsNode().boundsInWindow
        assertTrue(abs(card.center.x - 640) <= 1 && card.width <= 440, "$card")
        press("about.parts"); onNodeWithTag("about.partsList").assertExists()
        screenshot("popups/parts-desktop")
        val close = onNodeWithTag("sheet.close").fetchSemanticsNode().boundsInWindow
        assertTrue(close.left > card.center.x, "Close is at the end, clear of the way back: $close")
        onNodeWithTag("sheet.close").performClick(); settle()
        assertFalse(exists("about.text"))
    }

    @Test fun aboutOpensItsPartsInPlaceAndItsLinks() = popup("account-phone-again") {
        press("profile.about")
        screenshot("popups/about-phone")
        press("about.source"); assertTrue(exists("about.text"), "a link leaves About open")
        press("about.parts"); onNodeWithTag("about.partsList").assertExists()
        screenshot("popups/parts-phone")
        press("about.notices")
        assertEquals(listOf("https://github.com/greenaltambe/Vela", "https://github.com/greenaltambe/Vela/blob/main/THIRD_PARTY_NOTICES.md"), opened)
        press("menu.back"); assertTrue(exists("about.source"))
    }
}
