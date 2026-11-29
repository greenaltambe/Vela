@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals

/** "/" on a results page opens the field with the query in it: typing carries on after it. */
class SearchCursorUiTest {
    private fun ComposeUiTest.text() = onNodeWithTag("search.field").fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    @Test fun theCursorIsAfterTheQueryThatTheFieldOpensWith() = runDesktopComposeUiTest(900, 700) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        f.navigator.push(Route.Search("lofi")); waitForIdle()
        onRoot().performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Slash) }; waitForIdle()
        assertEquals("lofi", text())
        onNodeWithTag("search.field").performTextInput(" beats"); waitForIdle()
        assertEquals("lofi beats", text())
        // Clearing and typing afresh behaves as any field does.
        onNodeWithTag("search.clear").performClick(); waitForIdle()
        onNodeWithTag("search.field").performTextInput("jazz"); waitForIdle()
        assertEquals("jazz", text())
    }
}
