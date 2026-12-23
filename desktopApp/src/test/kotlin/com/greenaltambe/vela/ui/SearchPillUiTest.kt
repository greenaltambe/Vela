@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class, androidx.compose.ui.InternalComposeUiApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

/** The desktop's search pill is the field: a click or "/" puts the cursor in it and opens the recent searches, typing asks for suggestions, Enter searches. */
class SearchPillUiTest {
    private fun DesktopComposeUiTest.settle() { repeat(4) { Thread.sleep(40); mainClock.advanceTimeBy(300); waitForIdle() } }
    private fun DesktopComposeUiTest.pillText() = onNodeWithTag("nav.searchField").fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /** One press of "/" as a real window sends it: the key, its character as an event of its own, the release. The test's own `pressKey` leaves the character out. */
    private fun DesktopComposeUiTest.pressSlash() {
        fun send(type: KeyEventType, id: Int, code: Int) = onAllNodes(isRoot()).onFirst().performKeyPress(
            KeyEvent(if (type == KeyEventType.Unknown) Key.Unknown else Key.Slash, type, '/'.code, nativeEvent = java.awt.event.KeyEvent(java.awt.Label(), id, 0L, 0, code, '/')),
        )
        send(KeyEventType.KeyDown, java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.VK_SLASH); waitForIdle()
        send(KeyEventType.Unknown, java.awt.event.KeyEvent.KEY_TYPED, java.awt.event.KeyEvent.VK_UNDEFINED); waitForIdle()
        send(KeyEventType.KeyUp, java.awt.event.KeyEvent.KEY_RELEASED, java.awt.event.KeyEvent.VK_SLASH); settle()
    }

    private fun open(after: DesktopComposeUiTest.(Fixture) -> Unit) = runDesktopComposeUiTest(1200, 800) {
        val f = buildFixture(withDownloads = false)
        val now = Clock.System.now()
        listOf("sailing knots", "tomato soup", "desert documentary").forEach { f.services.searchHistory.add(it, now) }
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }
        waitForIdle(); settle()
        after(f)
    }

    @Test fun aClickOpensTheRecentSearchesUnderThePill() = open {
        onNodeWithTag("nav.searchField").performClick(); settle()
        screenshot("search/pill-recent")
        onNodeWithTag("nav.searchPanel").assertIsDisplayed()
        assertEquals(3, onAllNodesWithTag("nav.searchRow").fetchSemanticsNodes().size)
    }

    @Test fun slashPutsTheCursorInThePillWithoutOpeningAPage() = open { f ->
        onRoot().performKeyInput { pressKey(Key.Slash) }; settle()
        onNodeWithTag("nav.searchPanel").assertIsDisplayed()
        assertEquals("", pillText(), "the slash is the shortcut, not a letter")
        assertTrue(f.navigator.current !is Route.Search)
        onNodeWithTag("nav.searchField").performTextInput("sail"); settle()
        assertEquals("sail", pillText())
    }

    @Test fun theSlashThatOpensSearchIsNotTypedButTheNextOneIs() = open {
        pressSlash()
        onNodeWithTag("nav.searchField").assertIsFocused()
        assertEquals("", pillText())
        pressSlash()
        assertEquals("/", pillText(), "with the cursor in the pill a slash is a letter")
        onNodeWithTag("nav.searchField").performTextInput("sail"); settle()
        onNodeWithTag("nav.searchField").performKeyInput { pressKey(Key.Escape) }; settle()
        pressSlash()
        onNodeWithTag("nav.searchField").assertIsFocused()
        assertEquals("/sail", pillText(), "what was typed before stays as it was")
    }

    @Test fun thePillKeepsItsPlaceAndWidthWhileSearching() = open {
        fun bounds() = onNodeWithTag("nav.searchBar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val idle = bounds()
        onNodeWithTag("nav.searchField").performClick(); settle()
        assertEquals(idle, bounds())
    }

    @Test fun enterSearchesAndTheResultsKeepTheWords() = open { f ->
        onNodeWithTag("nav.searchField").performClick(); settle()
        onNodeWithTag("nav.searchField").performTextInput("sailing"); settle()
        onNodeWithTag("nav.searchField").performKeyInput { pressKey(Key.Enter) }; settle()
        assertEquals(Route.Search("sailing"), f.navigator.current)
        assertEquals("sailing", pillText())
    }

    @Test fun theArrowPutsARecentSearchInThePillToGoOnTyping() = open { f ->
        onNodeWithTag("nav.searchField").performClick(); settle()
        onAllNodesWithTag("nav.searchFill").onFirst().performClick(); settle()
        assertTrue(pillText().trim() in listOf("sailing knots", "tomato soup", "desert documentary"), pillText())
        assertTrue(f.navigator.current !is Route.Search)
        onNodeWithTag("nav.searchField").performTextInput("easy"); settle()
        assertTrue(pillText().endsWith(" easy"), "the cursor is at the end: ${pillText()}")
    }

    @Test fun aRecentSearchSearchesWhenChosen() = open { f ->
        onNodeWithTag("nav.searchField").performClick(); settle()
        onAllNodesWithTag("nav.searchRow").onFirst().performClick(); settle()
        assertTrue(f.navigator.current is Route.Search)
    }

    @Test fun escapeClosesThePanel() = open {
        onNodeWithTag("nav.searchField").performClick(); settle()
        onNodeWithTag("nav.searchField").performKeyInput { pressKey(Key.Escape) }; settle()
        onNodeWithTag("nav.searchPanel").assertDoesNotExist()
    }
}
