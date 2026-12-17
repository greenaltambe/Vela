@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertTrue

/** Sheets are a side panel in a window wider than tall and a bottom sheet in a taller one (report 253). */
class SheetLayoutUiTest {
    private val sheet = "setting.playback.maxQualityWifi.sheet"

    private fun ComposeUiTest.open() {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.SettingsPage("playback"))
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("settings.pageList").performScrollToNode(hasTestTag("setting.playback.maxQualityWifi"))
        onNodeWithTag("setting.playback.maxQualityWifi").performClick(); waitForIdle()
    }

    @Test fun wideWindowGetsASidePanelWithAClose() = runDesktopComposeUiTest(1280, 720) {
        open()
        onNodeWithTag(sheet).assertExists()
        val b = onNodeWithTag(sheet).getUnclippedBoundsInRoot()
        assertTrue((b.right.value - b.left.value) in 320f..400f, "panel width ${b.left} ${b.right}")
        assertTrue((b.bottom.value - b.top.value) >= 700f, "panel height ${b.top} ${b.bottom}")
        assertTrue(b.right.value >= 1270f, "panel is on the end edge: ${b.right}")
        onNodeWithTag("sheet.close").assertExists().performClick(); waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        onNodeWithTag(sheet).assertDoesNotExist()
    }

    @Test fun tallWindowKeepsTheBottomSheet() = runDesktopComposeUiTest(400, 1200) {
        open()
        onNodeWithTag(sheet).assertExists()
        onNodeWithTag("sheet.close").assertDoesNotExist()
    }
}
