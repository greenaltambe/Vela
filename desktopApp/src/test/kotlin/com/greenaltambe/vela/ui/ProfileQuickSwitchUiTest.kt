@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import org.junit.Test
import kotlin.test.assertEquals

/** The profile button: a hold lists the accounts (tap one, or slide onto one and let go); a swipe up or down switches to the next or previous one. */
class ProfileQuickSwitchUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))

    private fun ComposeUiTest.withAccounts(n: Int): Pair<Fixture, List<String>> {
        val f = buildFixture(withDownloads = false)
        val ids = (1 until n).map { f.services.accounts.addGoogle(GoogleIdentity("Person $it", "p$it@example.com", null, "UC$it"), jar).id }
        f.services.accounts.switchTo("local")
        setContent { AppUnderTest(f) }
        waitForIdle()
        return f to f.services.accounts.all.value.map { it.id }.also { assertEquals(n, it.size) }
    }

    @Test fun aTapStillOpensTheMenu() = runDesktopComposeUiTest(800, 1000) {
        withAccounts(2)
        onNodeWithTag("profile.button").performClick(); waitForIdle()
        onNodeWithTag("profile.menu").assertExists()
        onNodeWithTag("profile.quickSwitcher").assertDoesNotExist()
    }

    @Test fun aHoldListsEveryAccountAndATapSwitches() = runDesktopComposeUiTest(800, 1000) {
        val (f, ids) = withAccounts(3)
        onNodeWithTag("profile.button").performTouchInput { longClick() }; waitForIdle()
        onNodeWithTag("profile.quickSwitcher").assertExists()
        onNodeWithTag("profile.menu").assertDoesNotExist()
        ids.forEach { onNodeWithTag("profile.quick.$it").assertExists() }
        onNodeWithTag("profile.quick.${ids.last()}").performClick(); waitForIdle()
        assertEquals(ids.last(), f.services.accounts.active.value.id)
        onNodeWithTag("profile.quickSwitcher").assertDoesNotExist()
    }

    @Test fun holdSlideAndLetGoSwitches() = runDesktopComposeUiTest(800, 1000) {
        val (f, ids) = withAccounts(3)
        val target = ids[1]
        val button = onNodeWithTag("profile.button")
        val buttonBounds = button.getBoundsInRoot()
        button.performTouchInput { down(center); advanceEventTime(1000); move() }
        waitForIdle()
        val row = onNodeWithTag("profile.quick.$target").getBoundsInRoot()
        val dx = ((row.left + row.right) / 2 - (buttonBounds.left + buttonBounds.right) / 2).value * density.density
        val dy = ((row.top + row.bottom) / 2 - (buttonBounds.top + buttonBounds.bottom) / 2).value * density.density
        button.performTouchInput { moveBy(Offset(dx / 2, dy / 2)); moveBy(Offset(dx / 2, dy / 2)); up() }
        waitForIdle()
        assertEquals(target, f.services.accounts.active.value.id)
        onNodeWithTag("profile.quickSwitcher").assertDoesNotExist()
    }

    @Test fun swipeUpGoesToTheNextAccountAndDownToThePrevious() = runDesktopComposeUiTest(800, 1000) {
        val (f, ids) = withAccounts(3)
        assertEquals(ids.indexOf("local"), ids.indexOf(f.services.accounts.active.value.id))
        val start = ids.indexOf("local")
        onNodeWithTag("profile.button").performTouchInput { swipeUp(startY = bottom, endY = top - 60f, durationMillis = 120) }; waitForIdle()
        assertEquals(ids[(start + 1) % 3], f.services.accounts.active.value.id)
        onNodeWithTag("profile.switched").assertExists()
        onNodeWithTag("profile.button").performTouchInput { swipeDown(startY = top, endY = bottom + 60f, durationMillis = 120) }; waitForIdle()
        onNodeWithTag("profile.button").performTouchInput { swipeDown(startY = top, endY = bottom + 60f, durationMillis = 120) }; waitForIdle()
        assertEquals(ids[(start + 2) % 3], f.services.accounts.active.value.id, "down twice from the next one wraps to the last")
        onNodeWithTag("profile.menu").assertDoesNotExist()
    }

    @Test fun theNewPictureSlidesInRatherThanSnapping() = runDesktopComposeUiTest(800, 1000) {
        val (f, ids) = withAccounts(2)
        fun letters() = onAllNodes(hasAnyAncestor(hasTestTag("profile.button")) and (hasText("L") or hasText("P")), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { t -> t.text } }.sorted()
        assertEquals(listOf("L"), letters())
        mainClock.autoAdvance = false
        onNodeWithTag("profile.button").performTouchInput { swipeUp(startY = bottom, endY = top - 60f, durationMillis = 120) }
        mainClock.advanceTimeBy(100)
        assertEquals(ids.first { it != "local" }, f.services.accounts.active.value.id)
        assertEquals(listOf("L", "P"), letters(), "half-way, the old picture is leaving and the new one arriving")
        mainClock.advanceTimeBy(1000)
        assertEquals(listOf("P"), letters())
    }

    @Test fun withOneAccountAHoldDoesNothingSpecial() = runDesktopComposeUiTest(800, 1000) {
        val (f, _) = withAccounts(1)
        onNodeWithTag("profile.button").performTouchInput { swipeUp(startY = bottom, endY = top - 60f, durationMillis = 120) }; waitForIdle()
        assertEquals("local", f.services.accounts.active.value.id)
        onNodeWithTag("profile.button").performTouchInput { longClick() }; waitForIdle()
        onNodeWithTag("profile.quickSwitcher").assertDoesNotExist()
    }
}
