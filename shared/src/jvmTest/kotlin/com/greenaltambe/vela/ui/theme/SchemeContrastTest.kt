package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue

class SchemeContrastTest {
    private fun lin(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun ratio(a: Color, b: Color): Double { val (hi, lo) = luminance(a).let { x -> luminance(b).let { y -> maxOf(x, y) to minOf(x, y) } }; return (hi + 0.05) / (lo + 0.05) }

    private fun problems(name: String, c: ColorScheme): List<String> = buildList {
        fun check(what: String, fg: Color, bg: Color) { val r = ratio(fg, bg); if (r < 4.5) add("$name: $what %.2f:1".format(r)) }
        check("onPrimary/primary", c.onPrimary, c.primary)
        check("onPrimaryContainer/primaryContainer", c.onPrimaryContainer, c.primaryContainer)
        check("onSecondary/secondary", c.onSecondary, c.secondary)
        check("onSecondaryContainer/secondaryContainer", c.onSecondaryContainer, c.secondaryContainer)
        check("onTertiaryContainer/tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer)
        check("onError/error", c.onError, c.error)
        check("onErrorContainer/errorContainer", c.onErrorContainer, c.errorContainer)
        check("onBackground/background", c.onBackground, c.background)
        check("accent text on the page", c.primary, c.background)
        for ((n, bg) in listOf("surface" to c.surface, "surfaceContainerLow" to c.surfaceContainerLow, "surfaceContainer" to c.surfaceContainer, "surfaceContainerHigh" to c.surfaceContainerHigh, "surfaceContainerHighest" to c.surfaceContainerHighest)) {
            check("onSurface/$n", c.onSurface, bg); check("onSurfaceVariant/$n", c.onSurfaceVariant, bg); check("accent text on $n", c.primary, bg)
        }
        check("inverse text", c.inverseOnSurface, c.inverseSurface)
    }

    private fun amoledProblems(p: com.greenaltambe.vela.core.settings.ColorPalette): List<String> = problems("${p.name} amoled", Palettes.dark(p).asAmoled())

    @Test fun textRolesAreAtLeast4_5To1InLightAndDark() {
        val bad = com.greenaltambe.vela.core.settings.ColorPalette.entries.flatMap { p -> problems("${p.name} light", Palettes.light(p)) + problems("${p.name} dark", Palettes.dark(p)) }
            .plus(com.greenaltambe.vela.core.settings.ColorPalette.entries.flatMap { p -> amoledProblems(p) })
        assertTrue(bad.isEmpty(), "contrast failures (${bad.size}):\n" + bad.joinToString("\n"))
    }

    /** Text on a blend is read against every part of it, and the page's text against the glow where it is strongest. */
    @Test fun blendedAccentsAndTheGlowKeepTextReadable() {
        val bad = buildList {
            for (p in com.greenaltambe.vela.core.settings.ColorPalette.entries) for (dark in listOf(false, true)) {
                val look = Palettes.blended(p, dark)
                kotlin.test.assertEquals(p.blends, look != null, "$p says otherwise whether it blends")
                if (look == null) continue
                fun check(what: String, fg: Color, bg: Color) { val r = ratio(fg, bg); if (r < 4.5) add("$p dark=$dark: $what %.2f:1".format(r)) }
                for ((a, b) in look.fill.zipWithNext()) for (i in 0..10) {
                    val t = i / 10f
                    check("text on the blend at $t", look.onFill, Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t))
                }
                val pages = if (dark) listOf(Palettes.dark(p), Palettes.dark(p).asAmoled()) else listOf(Palettes.light(p))
                for (c in pages) {
                    val top = look.glow!!.copy(alpha = glowStrength(dark)).compositeOver(c.background)
                    check("text on the glow", c.onBackground, top); check("quiet text on the glow", c.onSurfaceVariant, top)
                }
            }
        }
        assertTrue(bad.isEmpty(), bad.joinToString("\n"))
    }

    @Test fun aRemovedSchemeBecomesTheOneThatTookItsPlace() {
        val codec = com.greenaltambe.vela.core.settings.LookSettings.colorScheme.codec
        kotlin.test.assertEquals(com.greenaltambe.vela.core.settings.ColorPalette.OPEN_WATER, codec.decode("CLASSIC"))
        kotlin.test.assertEquals(com.greenaltambe.vela.core.settings.ColorPalette.EMERALD, codec.decode("FOREST"))
    }
}
