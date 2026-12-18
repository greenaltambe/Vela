@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.ui.nav.Route
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.LocalWindowControls
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.platform.WindowControls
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

    private class Win : WindowControls { override val isFullscreen = false; override fun toggleFullscreen() {} }

    /** On desktop (a window with controls) the menu opens as a card next to the button that was clicked, not at the screen edge. */
    @Test fun desktopMenuOpensNextToTheClick() = runDesktopComposeUiTest(1280, 720) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.SettingsPage("playback"))
        setContent { CompositionLocalProvider(LocalWindowControls provides Win(), LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }; waitForIdle()
        onNodeWithTag("settings.pageList").performScrollToNode(hasTestTag("setting.playback.maxQualityWifi"))
        val row = onNodeWithTag("setting.playback.maxQualityWifi")
        val r = row.getUnclippedBoundsInRoot()
        row.performMouseInput { click(Offset(40f, 10f)) }; waitForIdle()
        val b = onNodeWithTag(sheet).getUnclippedBoundsInRoot()
        assertTrue((b.right.value - b.left.value) <= 361f, "card width")
        assertTrue((b.bottom.value - b.top.value) < 700f, "card is not full height: ${b.top} ${b.bottom}")
        assertTrue(kotlin.math.abs(b.left.value - r.left.value) < 400f, "card ${b.left} near the click ${r.left}")
        onNodeWithTag("sheet.close").assertExists()
    }

    /** A phone has window controls too (fullscreen): held sideways it still gets the side panel, not the desktop's card. */
    @Test fun aPhoneWithWindowControlsKeepsTheSidePanel() = runDesktopComposeUiTest(800, 360) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.SettingsPage("playback"))
        setContent { CompositionLocalProvider(LocalWindowControls provides Win()) { AppUnderTest(f) } }; waitForIdle()
        onNodeWithTag("settings.pageList").performScrollToNode(hasTestTag("setting.playback.maxQualityWifi"))
        onNodeWithTag("setting.playback.maxQualityWifi").performClick(); waitForIdle()
        mainClock.advanceTimeBy(1000); waitForIdle()
        val b = onNodeWithTag(sheet).getUnclippedBoundsInRoot()
        assertTrue(b.right.value >= 790f && (b.bottom.value - b.top.value) >= 350f, "not a side panel: $b")
        f.dir.deleteRecursively()
    }

    /** Interface size is a desktop setting: a synced or restored value must not scale a phone. */
    @Test fun interfaceSizeScalesOnlyTheDesktop() {
        fun width(platform: VelaPlatform): Float {
            var out = 0f
            runDesktopComposeUiTest(1280, 800) {
                val f = buildFixture(withDownloads = false)
                f.settings.set(com.greenaltambe.vela.core.settings.LookSettings.uiScale, com.greenaltambe.vela.core.settings.UiScale.P150)
                f.navigator.selectTab(Route.Settings)
                setContent { CompositionLocalProvider(LocalWindowControls provides Win(), LocalVelaPlatform provides platform) { AppUnderTest(f) } }; waitForIdle()
                out = onNodeWithTag("rail.tab.HOME").fetchSemanticsNode().size.width.toFloat()
                f.dir.deleteRecursively()
            }
            return out
        }
        assertTrue(width(VelaPlatform.DESKTOP) > width(VelaPlatform.ANDROID) * 1.3f, "desktop ${width(VelaPlatform.DESKTOP)}, phone ${width(VelaPlatform.ANDROID)}")
    }
}
