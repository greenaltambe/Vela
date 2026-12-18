package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.Typography
import com.greenaltambe.vela.core.settings.ColorPalette
import com.greenaltambe.vela.core.settings.LayoutDensity
import com.greenaltambe.vela.core.settings.TextSize
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class VelaStylesTest {
    private val schemes = ColorPalette.entries.flatMap { p ->
        listOf("$p light" to Palettes.light(p), "$p dark" to Palettes.dark(p), "$p black" to Palettes.dark(p).asAmoled())
    }

    /** The side bar, the page and the cards never look like one surface, in any palette; nor does the selected item of the side bar disappear in it. */
    @Test fun sideBarPageAndCardsAreNeverTheSameShade() = schemes.forEach { (name, scheme) ->
        val s = VelaSurfaces.of(scheme)
        assertNotEquals(s.page, s.sideBar, "$name: side bar and page")
        assertNotEquals(s.sideBar, s.card, "$name: side bar and card")
        assertNotEquals(s.sideBar, s.sideBarSelected, "$name: selected item")
        assertTrue(s.page != s.card || s.cardOutline != s.page, "$name: card and page")
    }

    @Test fun everythingIsBigEnoughForAFinger() {
        for (density in LayoutDensity.entries) {
            val s = VelaStyles.of(VelaPlatform.ANDROID, density = density)
            listOf(s.button.minHeight, s.row.minHeight, s.chip.target, s.field.minHeight, s.menu.rowHeight, s.target).forEach { assertTrue(it >= Spacing.minTouch, "$density $it") }
        }
    }

    @Test fun compactIsTighterOnBothPlatforms() = VelaPlatform.entries.forEach { p ->
        val normal = VelaStyles.of(p)
        val compact = VelaStyles.of(p, density = LayoutDensity.COMPACT)
        assertTrue(compact.row.minHeight < normal.row.minHeight && compact.row.verticalPadding < normal.row.verticalPadding && compact.card.padding < normal.card.padding, "$p")
    }

    @Test fun theScaleHasNoTextUnderTwelve() {
        for (t: Typography in TextSize.entries.map { DefaultTypography.scaled(it.factor) }) listOf(t.displayLarge, t.headlineLarge, t.headlineMedium, t.headlineSmall, t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall, t.labelLarge, t.labelMedium, t.labelSmall)
            .forEach { assertTrue(it.fontSize.value >= 12f, "$it") }
    }

    /** Material You takes the system's colours where there are some and is Open water where there are none. */
    @Test fun materialYouUsesTheSystemsColours() {
        val system = DynamicColors(Palettes.light(ColorPalette.OCEAN), Palettes.dark(ColorPalette.OCEAN))
        val you = Appearance(palette = ColorPalette.MATERIAL_YOU)
        assertEquals(system.light.primary, you.withDynamic(system).lightColors.primary)
        assertEquals(OpenWaterColorSchemes.Light.primary, you.withDynamic(null).lightColors.primary)
        assertEquals(OpenWaterColorSchemes.Light.primary, Appearance().withDynamic(system).lightColors.primary, "another palette is left alone")
        assertTrue(ColorPalette.MATERIAL_YOU !in Palettes.offered(false) && ColorPalette.MATERIAL_YOU in Palettes.offered(true))
    }
}
