@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.*
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The generated settings pages: what depends on another setting, checked text, text size, density, and how the pages look. */
class SettingsGroupsUiTest {
    @Test fun aRowWhoseDependencyIsNotMetIsGreyedOutAndSaysWhatItNeeds() = runDesktopComposeUiTest(400, 1400) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.Customize)
        f.settings.set(LookSettings.theme, ThemeMode.LIGHT)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("setting.look.amoled.switch").assertIsNotEnabled()
        onNodeWithText("Only in the dark theme.").assertExists()
        onNodeWithTag("setting.look.theme.pills.2").performClick(); waitForIdle()
        onNodeWithTag("setting.look.amoled.switch").assertIsEnabled().performClick(); waitForIdle()
        assertTrue(f.settings.resolve(LookSettings.amoled))
    }

    @Test fun anAddressThatIsNoneStaysInTheDialogWhichSaysWhy() = runDesktopComposeUiTest(400, 1400) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.SettingsPage("extras"))
        setContent { AppUnderTest(f) }; waitForIdle()
        val row = "setting.sponsorblock.server"
        onNodeWithTag("settings.pageList").performScrollToNode(hasTestTag(row)); onNodeWithTag(row).performClick(); waitForIdle()
        onNodeWithTag("$row.field").performTextReplacement("somewhere"); onNodeWithTag("$row.save").performClick(); waitForIdle()
        onNodeWithText("This has to be a web address, such as https://example.org.").assertExists()
        assertFalse(f.settings.isOverridden(Settings.sponsorBlockServer))
        onNodeWithTag("$row.field").performTextReplacement("https://sponsor.example.org"); onNodeWithTag("$row.save").performClick(); waitForIdle()
        onNodeWithTag("$row.field").assertDoesNotExist()
        assertEquals("https://sponsor.example.org", f.settings.resolve(Settings.sponsorBlockServer))
    }

    @Test fun textSizeAndDensityChangeTheRowsAtOnceAndTouchKeepsFortyEight() = runDesktopComposeUiTest(400, 1400) {
        val f = buildFixture(withDownloads = false)
        f.navigator.selectTab(Route.Settings); f.navigator.push(Route.Customize)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        fun height() = onNodeWithTag("customize.row.icons").getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }
        val normal = height()
        f.settings.set(LookSettings.layoutDensity, LayoutDensity.COMPACT); waitForIdle()
        val compact = height()
        assertTrue(compact < normal && compact >= 48f, "$normal then $compact")
        f.settings.set(LookSettings.textSize, TextSize.LARGER); waitForIdle()
        assertTrue(height() > compact, "bigger text makes the row taller")
    }

    @Test fun screenshots() {
        picturesOnly()
        for (dark in listOf(false, true)) for (wide in listOf(false, true)) for (density in LayoutDensity.entries) {
            if (dark && density == LayoutDensity.COMPACT) continue
            val pages = mapOf("home" to Route.Settings, "playback" to Route.SettingsPage("playback"), "extras" to Route.SettingsPage("extras"), "customize" to Route.Customize, "icons" to Route.CustomizePage("icons"), "shelves" to Route.CustomizePage("home"), "accounts" to Route.Accounts, "backup" to Route.Backup)
            for ((name, route) in pages) runDesktopComposeUiTest(if (wide) 1200 else 400, 860) {
                val f = buildFixture(withDownloads = false)
                f.settings.set(LookSettings.theme, if (dark) ThemeMode.DARK else ThemeMode.LIGHT); f.settings.set(LookSettings.layoutDensity, density)
                f.navigator.selectTab(Route.Settings); if (route != Route.Settings) f.navigator.push(route)
                setContent { CompositionLocalProvider(LocalVelaPlatform provides if (wide) VelaPlatform.DESKTOP else VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
                screenshot("settings/$name-${if (wide) "wide" else "phone"}-${if (dark) "dark" else "light"}-${density.name.lowercase()}")
            }
        }
    }
}
