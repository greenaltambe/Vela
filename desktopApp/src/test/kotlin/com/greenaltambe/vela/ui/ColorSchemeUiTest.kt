@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppTheme
import com.greenaltambe.vela.ui.theme.LocalSystemDark
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The colour scheme cards in Customize, and the Gold scheme's seek bar. */
class ColorSchemeUiTest {
    /** The brightness of a scheme card's own background (a point just inside its left edge, below the rounded corner). */
    private fun cardBrightness(systemDark: Boolean, mode: ThemeMode): Float {
        var result = -1f
        runDesktopComposeUiTest(500, 1200) {
            val f = buildFixture(withDownloads = false)
            f.settings.set(LookSettings.theme, mode)
            f.navigator.selectTab(Route.Settings); f.navigator.push(Route.Customize)
            setContent { CompositionLocalProvider(LocalSystemDark provides systemDark) { AppUnderTest(f) } }
            waitForIdle()
            val card = onNodeWithTag("customize.scheme.${ColorPalette.VELA_RED.name}")
            card.performScrollTo(); waitForIdle()
            val px = card.captureToImage().toPixelMap()
            result = px[6, px.height / 2].luminance()
            screenshot("color-schemes-${mode.name}-systemDark-$systemDark")
        }
        return result
    }

    @Test fun theCardsAreDarkWhenTheDesktopIsDarkAndTheThemeFollowsIt() {
        val b = cardBrightness(systemDark = true, mode = ThemeMode.SYSTEM)
        assertTrue(b < 0.2f, "the card is light in a dark app: $b")
    }

    @Test fun theCardsFollowTheChosenThemeOverTheSystem() {
        assertTrue(cardBrightness(systemDark = true, mode = ThemeMode.LIGHT) > 0.6f)
        assertTrue(cardBrightness(systemDark = false, mode = ThemeMode.DARK) < 0.2f)
    }

    @Test fun withPlainAccentsGoldKeepsABrightSeekBarAndOtherSchemesTakeTheirPrimary() {
        val (gold, goldPrimary) = seek(ColorPalette.GOLD, blend = false)
        assertTrue(gold.first().luminance() > 0.5f && gold.first().red > 0.9f && gold.first().blue < 0.2f, "not a bright yellow: $gold")
        assertTrue(goldPrimary.luminance() < 0.2f, "the light primary must stay readable: $goldPrimary")
        val (ocean, oceanPrimary) = seek(ColorPalette.OCEAN, blend = false)
        assertEquals(listOf(oceanPrimary, oceanPrimary), ocean)
    }

    @Test fun theSwitchBlendsTheSeekBarOnlyInSchemesThatHaveABlend() {
        assertEquals(3, seek(ColorPalette.AURORA, blend = true).first.distinct().size)
        assertEquals(1, seek(ColorPalette.AURORA, blend = false).first.distinct().size)
        assertEquals(1, seek(ColorPalette.LAVENDER, blend = true).first.distinct().size)
        // YouTube's bar is red for four fifths and ends in pink, whatever the switch says; its buttons are black.
        val (youtube, black) = seek(ColorPalette.YOUTUBE, blend = false)
        assertEquals(List(5) { Color(0xFFFF0033) } + Color(0xFFFF2791), youtube); assertEquals(Color(0xFF0F0F0F), black)
    }

    /** The seek bar's colours and the primary, in the light theme. */
    private fun seek(p: ColorPalette, blend: Boolean): Pair<List<Color>, Color> {
        var out = emptyList<Color>() to Color.Unspecified
        runDesktopComposeUiTest(100, 100) {
            val s = SettingsResolver(InMemorySettingsStore())
            s.set(LookSettings.theme, ThemeMode.LIGHT); s.set(LookSettings.colorScheme, p); s.set(LookSettings.twoColorAccents, blend)
            setContent { AppTheme(s) { out = Accent.seekColors to androidx.compose.material3.MaterialTheme.colorScheme.primary; Box {} } }
            waitForIdle()
        }
        return out
    }

    /** Pictures of the schemes on real pages, to look at; the chips and the tabs have to work in them too. */
    @Test fun blendedSchemesDrawHomeAndTheirBar() {
        for ((p, mode) in listOf(ColorPalette.YOUTUBE to ThemeMode.LIGHT, ColorPalette.YOUTUBE to ThemeMode.DARK, ColorPalette.AURORA to ThemeMode.DARK, ColorPalette.GOLD to ThemeMode.LIGHT, ColorPalette.ROYAL to ThemeMode.DARK, ColorPalette.LAVENDER to ThemeMode.DARK, ColorPalette.BERRY to ThemeMode.LIGHT, ColorPalette.CLAY to ThemeMode.LIGHT, ColorPalette.ROSE_MILK to ThemeMode.DARK, ColorPalette.MINT to ThemeMode.LIGHT)) runDesktopComposeUiTest(412, 915) {
            val f = buildFixture(withDownloads = false)
            f.settings.set(LookSettings.theme, mode); f.settings.set(LookSettings.colorScheme, p)
            val name = if (p == ColorPalette.YOUTUBE) "${p.name}-$mode" else p.name
            setContent { AppUnderTest(f) }; waitForIdle()
            screenshot("scheme-$name-home")
            onNodeWithTag("nav.tab.LIBRARY").performClick(); waitForIdle()
            onNodeWithTag("nav.tab.LIBRARY").assertIsSelected()
            screenshot("scheme-$name-library")
            f.navigator.push(Route.Customize); waitForIdle(); screenshot("scheme-$name-customize")
            f.navigator.push(Route.History); waitForIdle(); screenshot("scheme-$name-history")
        }
        for ((p, mode) in listOf(ColorPalette.NEON to ThemeMode.DARK, ColorPalette.YOUTUBE to ThemeMode.DARK, ColorPalette.YOUTUBE to ThemeMode.LIGHT)) runDesktopComposeUiTest(1280, 800) {
            val f = buildFixture(withDownloads = false)
            f.settings.set(LookSettings.theme, mode); f.settings.set(LookSettings.colorScheme, p)
            setContent { AppUnderTest(f) }; waitForIdle(); screenshot("scheme-${p.name}-$mode-wide")
        }
    }
}
