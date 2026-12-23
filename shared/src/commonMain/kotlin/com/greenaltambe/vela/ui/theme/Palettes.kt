package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.greenaltambe.vela.core.settings.ColorPalette

/**
 * The colour schemes you can pick in Customize. Each palette is a handful of hand-chosen accent colours (primary, secondary and tertiary with their containers,
 * for the light and the dark theme) and one tint; the neutral surfaces and the text colours are built from that tint, so a scheme's page, cards and sheets
 * all carry a little of its colour (a plain grey page is what made the old dark theme look dull). Open water has its own [OpenWaterColorSchemes], and YouTube [YoutubeColorSchemes].
 * Every text/background pair is checked to 4.5:1 by `SchemeContrastTest`. The raw colour values live in this file and in those two only.
 */
object Palettes {
    fun light(p: ColorPalette): ColorScheme = when (p) { ColorPalette.OPEN_WATER, ColorPalette.MATERIAL_YOU -> OpenWaterColorSchemes.Light; ColorPalette.YOUTUBE -> YoutubeColorSchemes.Light; else -> lightScheme(spec(p)) }
    fun dark(p: ColorPalette): ColorScheme = when (p) { ColorPalette.OPEN_WATER, ColorPalette.MATERIAL_YOU -> OpenWaterColorSchemes.Dark; ColorPalette.YOUTUBE -> YoutubeColorSchemes.Dark; else -> darkScheme(spec(p)) }

    /** One palette: accent roles for light then dark, and the tint the neutrals take. */
    private class Spec(
        val tint: Color,
        val lPrimary: Color, val lPrimaryContainer: Color, val lOnPrimaryContainer: Color,
        val lSecondary: Color, val lSecondaryContainer: Color, val lOnSecondaryContainer: Color,
        val lTertiary: Color, val lTertiaryContainer: Color, val lOnTertiaryContainer: Color,
        val dPrimary: Color, val dOnPrimary: Color, val dPrimaryContainer: Color, val dOnPrimaryContainer: Color,
        val dSecondary: Color, val dOnSecondary: Color, val dSecondaryContainer: Color, val dOnSecondaryContainer: Color,
        val dTertiary: Color, val dOnTertiary: Color, val dTertiaryContainer: Color, val dOnTertiaryContainer: Color,
        /** The tint of the dark theme's surfaces, where the light one would turn them muddy. */
        val darkTint: Color = tint,
        /** How much more than usual the light theme's surfaces take of [tint] (1: the usual faint wash). */
        val lightSurfaceTint: Float = 1f,
        /** The same for the dark theme and [darkTint]. */
        val darkSurfaceTint: Float = 1f,
    )

    /** A palette written as its key colours; the containers and the quieter accents it does not name are worked out from them. */
    private fun keyed(
        tint: Long, lightSurfaceTint: Float, darkTint: Long, darkSurfaceTint: Float,
        lPrimary: Long, lContainer: Long, lOnContainer: Long, lTertiary: Long,
        dPrimary: Long, dOnPrimary: Long, dContainer: Long, dOnContainer: Long, dTertiary: Long,
    ) = Spec(
        tint = c(tint), lightSurfaceTint = lightSurfaceTint, darkTint = c(darkTint), darkSurfaceTint = darkSurfaceTint,
        lPrimary = c(lPrimary), lPrimaryContainer = c(lContainer), lOnPrimaryContainer = c(lOnContainer),
        lSecondary = lerp(c(lOnContainer), c(lPrimary), 0.5f), lSecondaryContainer = c(lContainer), lOnSecondaryContainer = c(lOnContainer),
        lTertiary = c(lTertiary), lTertiaryContainer = lerp(white, c(lTertiary), 0.18f), lOnTertiaryContainer = lerp(Color.Black, c(lTertiary), 0.45f),
        dPrimary = c(dPrimary), dOnPrimary = c(dOnPrimary), dPrimaryContainer = c(dContainer), dOnPrimaryContainer = c(dOnContainer),
        dSecondary = c(dOnContainer), dOnSecondary = c(dOnPrimary), dSecondaryContainer = c(dContainer), dOnSecondaryContainer = c(dOnContainer),
        dTertiary = c(dTertiary), dOnTertiary = lerp(Color.Black, c(dTertiary), 0.25f), dTertiaryContainer = lerp(Color.Black, c(dTertiary), 0.42f), dOnTertiaryContainer = lerp(white, c(dTertiary), 0.3f),
    )

    /**
     * What buttons, the chosen tab, the logo and the progress bar are filled with. [blend] is the setting "Two-color accents"; without it, and in a scheme that has
     * no blend, that is the one primary. Null in the schemes that keep a neutral tint behind the chosen tab.
     */
    fun accents(p: ColorPalette, dark: Boolean, blend: Boolean): AccentLook? {
        if (p == ColorPalette.OPEN_WATER || p == ColorPalette.MATERIAL_YOU || p == ColorPalette.SAKURA || p == ColorPalette.YOUTUBE) return null
        if (blend) blended(p, dark)?.let { return it }
        val scheme = if (dark) dark(p) else light(p)
        // A yellow that carries text on white is brown, too dark for a progress bar over video.
        val progress = if (p == ColorPalette.GOLD) c(0xFFFFC400) else scheme.primary
        return AccentLook(listOf(scheme.primary, scheme.primary), scheme.onPrimary, listOf(progress, progress), null)
    }

    /** The blended accents of a scheme that has them; null for one with a single accent. */
    fun blended(p: ColorPalette, dark: Boolean): AccentLook? = when (p) {
        ColorPalette.VELA_RED -> if (dark) look(0xFF2E0005, 0xFFB3182C, listOf(0xFFFF4D5E, 0xFFFF8A70)) else look(0xFFFFFFFF, 0xFFFF8A8A, listOf(0xFFA80F1C, 0xFFD3203F), listOf(0xFFD4142A, 0xFFFF4A5E))
        ColorPalette.OCEAN -> if (dark) look(0xFF00243D, 0xFF0F7FD0, listOf(0xFF4FA8FF, 0xFF3FE0DC)) else look(0xFFFFFFFF, 0xFF6FD0FF, listOf(0xFF0B57C5, 0xFF007A96), listOf(0xFF1E7BFF, 0xFF00BCD4))
        ColorPalette.EMERALD -> if (dark) look(0xFF00291A, 0xFF0B8A5C, listOf(0xFF45D69A, 0xFFECD06A)) else look(0xFFFFFFFF, 0xFF8FE6BF, listOf(0xFF005C3F, 0xFF0F7F5C), listOf(0xFF10A871, 0xFFE0B22E))
        ColorPalette.AURORA -> if (dark) look(0xFF04211F, 0xFF1AA88A, listOf(0xFF5CF2A8, 0xFF4CC9F0, 0xFFB79AFF)) else look(0xFFFFFFFF, 0xFF7DF0CF, listOf(0xFF0A7350, 0xFF0B6A9E, 0xFF6A45D1), listOf(0xFF19C98A, 0xFF1FA8E8, 0xFF8E6BFF))
        ColorPalette.TWILIGHT -> if (dark) look(0xFF200A4D, 0xFF7A3FD0, listOf(0xFFA08CFF, 0xFFF59ADE)) else look(0xFFFFFFFF, 0xFFD3A8FF, listOf(0xFF5B3BD1, 0xFFA32E94), listOf(0xFF7A5CFF, 0xFFE85BC4))
        ColorPalette.NEON -> if (dark) look(0xFF22002E, 0xFF7A1AB0, listOf(0xFFFF6CC8, 0xFF5CE1FF)) else look(0xFFFFFFFF, 0xFFFFA0E0, listOf(0xFFC2127F, 0xFF5A3BE0), listOf(0xFFFF2FA8, 0xFF22B8F0))
        ColorPalette.SUNSET -> if (dark) look(0xFF3A0A08, 0xFFD0483A, listOf(0xFFFFB547, 0xFFFF6B84)) else look(0xFFFFFFFF, 0xFFFFB06A, listOf(0xFFBF3F00, 0xFFC21F5B), listOf(0xFFFF9020, 0xFFFF3D77))
        // Gold itself with dark text: white text would need a brown.
        ColorPalette.GOLD -> if (dark) look(0xFF2A1D00, 0xFF7A5A14, listOf(0xFFFBE79A, 0xFFD9A324)) else look(0xFF2A1D00, 0xFFFFDF80, listOf(0xFFFFD95A, 0xFFEFA900), listOf(0xFFFFCF33, 0xFFEB9F00))
        ColorPalette.ROYAL -> if (dark) look(0xFF2A1D00, 0xFF2648B8, listOf(0xFFFAE3A0, 0xFFDFAE3C)) else look(0xFFFFFFFF, 0xFFA9C0FF, listOf(0xFF16307F, 0xFF3157C8), listOf(0xFF2F55D0, 0xFFE0AC2A))
        ColorPalette.BERRY -> if (dark) look(0xFF30052A, 0xFF8A1F6A, listOf(0xFFFF7FAE, 0xFFB99AFF)) else look(0xFFFFFFFF, 0xFFF2A0CF, listOf(0xFFA3195B, 0xFF6A35B0), listOf(0xFFE0357F, 0xFF8A4BE0))
        else -> null
    }

    private fun look(onFill: Long, glow: Long, fill: List<Long>, progress: List<Long> = fill) = AccentLook(fill.map(::c), c(onFill), progress.map(::c), c(glow))

    /** The red that the progress bar, the logo and the unread dots take in a scheme whose primary is black or white. Null: the primary. */
    fun seek(p: ColorPalette): Color? = when (p) { ColorPalette.OPEN_WATER -> OpenWaterColorSchemes.ProgressRed; ColorPalette.YOUTUBE -> YoutubeColorSchemes.BrandRed; else -> null }

    /** The progress bar's colours where it is not all [seek]. Null: it is. */
    fun seekBlend(p: ColorPalette): List<Color>? = if (p == ColorPalette.YOUTUBE) YoutubeColorSchemes.Progress else null

    /** The colour that links are mixed from ([Accent.link]). Null: YouTube's blue. */
    fun link(p: ColorPalette): Color? = if (p == ColorPalette.OPEN_WATER) OpenWaterColorSchemes.ProgressRed else null

    /** Whether buttons, chips and fields are a see-through shade of what they lie on, as on youtube.com, and not a colour of the scheme. */
    fun seeThrough(p: ColorPalette): Boolean = p == ColorPalette.YOUTUBE

    /** The colours that have no Material role, in this scheme. */
    fun extras(p: ColorPalette, base: ExtraColorTokens): ExtraColorTokens = if (p == ColorPalette.YOUTUBE) base.copy(live = YoutubeColorSchemes.Live, onLive = YoutubeColorSchemes.OnLive) else base

    /** What "on" looks like over video in such a scheme ([LocalMediaAccent]). */
    fun mediaAccent(p: ColorPalette): Color? = when (p) { ColorPalette.OPEN_WATER -> OpenWaterColorSchemes.MediaRed; ColorPalette.YOUTUBE -> YoutubeColorSchemes.MediaRed; else -> null }

    /** The palettes to offer: Material You only where the system has wallpaper colours. */
    fun offered(dynamic: Boolean): List<ColorPalette> = ColorPalette.entries.filter { dynamic || it != ColorPalette.MATERIAL_YOU }

    private fun c(v: Long) = Color(v)

    private fun spec(p: ColorPalette): Spec = when (p) {
        // Candy pastels: a raspberry-rose accent, bubblegum containers, orchid (the selected tab) and mint beside it, and a blush page whose cards are clearly pink (the
        // surfaces take 2.6 times the usual tint). The dark theme is plum rather than grey. The rose is as light as the 4.5:1 checks allow on the pinkest card.
        ColorPalette.SAKURA -> Spec(
            tint = c(0xFFFF9CC2), lightSurfaceTint = 2.6f, darkTint = c(0xFFB04A78),
            lPrimary = c(0xFFAD2C66), lPrimaryContainer = c(0xFFFFD1E3), lOnPrimaryContainer = c(0xFF5C1236),
            lSecondary = c(0xFF8A4A8E), lSecondaryContainer = c(0xFFF6DDF8), lOnSecondaryContainer = c(0xFF3A1340),
            lTertiary = c(0xFF1F7A66), lTertiaryContainer = c(0xFFC8F5E6), lOnTertiaryContainer = c(0xFF00382C),
            dPrimary = c(0xFFFFA8CB), dOnPrimary = c(0xFF5E1137), dPrimaryContainer = c(0xFF8E2D5B), dOnPrimaryContainer = c(0xFFFFD9E7),
            dSecondary = c(0xFFF0C2F2), dOnSecondary = c(0xFF4A1F50), dSecondaryContainer = c(0xFF6B3A6E), dOnSecondaryContainer = c(0xFFF6DDF8),
            dTertiary = c(0xFF8FE0C8), dOnTertiary = c(0xFF00382C), dTertiaryContainer = c(0xFF1F5A4C), dOnTertiaryContainer = c(0xFFC8F5E6),
        )
        // Most of the schemes below blend their accents too: see [blended].
        ColorPalette.VELA_RED -> keyed(0xFFFF5A5A, 1.3f, 0xFFB3182C, 1.5f, 0xFFB3121D, 0xFFFFD9D8, 0xFF410006, 0xFF8A5A00, 0xFFFF8282, 0xFF3A0006, 0xFF6B1A24, 0xFFFFDADA, 0xFFF0C060)
        ColorPalette.OCEAN -> keyed(0xFF2F8CF0, 1.4f, 0xFF0F62C4, 1.7f, 0xFF0B57C5, 0xFFCFE4FF, 0xFF001B3E, 0xFF00696B, 0xFF6FC0FF, 0xFF002C4D, 0xFF12406E, 0xFFD6E9FF, 0xFF5FE0DC)
        ColorPalette.EMERALD -> keyed(0xFF1FAE7A, 1.3f, 0xFF0B7A52, 2.1f, 0xFF00694A, 0xFFC6F0DC, 0xFF00291B, 0xFF765500, 0xFF62DCA6, 0xFF00301F, 0xFF17553F, 0xFFD2F7E6, 0xFFECCB66)
        ColorPalette.AURORA -> keyed(0xFF3CC8C0, 1.2f, 0xFF12708A, 2.2f, 0xFF0A6A72, 0xFFC9F2EC, 0xFF00302F, 0xFF6A45D1, 0xFF6DF0C2, 0xFF00382A, 0xFF1D4F6E, 0xFFD5F1FF, 0xFFC0A2FF)
        ColorPalette.TWILIGHT -> keyed(0xFF8A6CF0, 1.4f, 0xFF5A3BD0, 1.7f, 0xFF5B3BD1, 0xFFE6DCFF, 0xFF1D0066, 0xFFA32E80, 0xFFBDA8FF, 0xFF24105E, 0xFF43309A, 0xFFEBE4FF, 0xFFFF9FDC)
        ColorPalette.NEON -> keyed(0xFFB46BFF, 1.1f, 0xFF2B1AA8, 1.3f, 0xFFB80F7A, 0xFFFBDCF3, 0xFF3F0030, 0xFF006880, 0xFFFF7FD0, 0xFF45002F, 0xFF4A1A78, 0xFFFFDCF4, 0xFF5CE6FF)
        ColorPalette.SUNSET -> keyed(0xFFFF7A45, 1.4f, 0xFFB03A4A, 1.6f, 0xFFB53A00, 0xFFFFDCCB, 0xFF3A1400, 0xFFA31D5C, 0xFFFFA566, 0xFF451200, 0xFF74304A, 0xFFFFDFE6, 0xFFFF8FAE)
        ColorPalette.GOLD -> keyed(0xFFFFC61A, 1.7f, 0xFF8A6A20, 0.8f, 0xFF765500, 0xFFFFE59A, 0xFF231B00, 0xFF8F4C1E, 0xFFF2CC5C, 0xFF2E2200, 0xFF4A3C14, 0xFFFFEBB0, 0xFFFFB787)
        ColorPalette.ROYAL -> keyed(0xFF4A6FE0, 1.2f, 0xFF1B3A9C, 1.9f, 0xFF1F3F9E, 0xFFDBE4FF, 0xFF0A1A4D, 0xFF765500, 0xFFF0CF74, 0xFF2E2200, 0xFF2D4187, 0xFFE2E9FF, 0xFF9FBCFF)
        ColorPalette.BERRY -> keyed(0xFFC04A90, 1.2f, 0xFF6E1F62, 1.8f, 0xFF9A1B5E, 0xFFFADBEA, 0xFF3D0022, 0xFF5B3FA8, 0xFFFF94C4, 0xFF4D0029, 0xFF692E60, 0xFFFFE0EF, 0xFFC5B0FF)
        ColorPalette.MIDNIGHT -> keyed(0xFF5B7CFA, 1.1f, 0xFF2A3F9E, 1.7f, 0xFF3352C4, 0xFFDDE4FF, 0xFF0C1A4D, 0xFF8A4A7A, 0xFF8FB0FF, 0xFF0A1F55, 0xFF33416F, 0xFFDFE6FF, 0xFFF0A8C8)
        ColorPalette.LAVENDER -> keyed(0xFFA58BE0, 1.6f, 0xFF6D6A9C, 1.9f, 0xFF7447B8, 0xFFE9DEFA, 0xFF2B1452, 0xFFA8452F, 0xFFCDB0FA, 0xFF331A5C, 0xFF514C72, 0xFFEEE6FF, 0xFFFFB99A)
        ColorPalette.FJORD -> keyed(0xFF6F9FBD, 1.8f, 0xFF567A96, 1.9f, 0xFF27647F, 0xFFD3E6F0, 0xFF082634, 0xFF7A5480, 0xFF92D0E2, 0xFF0B3340, 0xFF40566A, 0xFFDCEBF4, 0xFFD8B0D4)
        ColorPalette.CLAY -> keyed(0xFFD08A5C, 1.8f, 0xFF8A5238, 1.5f, 0xFF96452A, 0xFFF6DCCD, 0xFF3A1508, 0xFF56652F, 0xFFEBA583, 0xFF4A1C0A, 0xFF603F31, 0xFFFFE2D4, 0xFFC3CF94)
        // Soft pastels, made for the dark theme: a pale accent on a muted page a little lighter than the others.
        ColorPalette.ROSE_MILK -> keyed(0xFFD99AB0, 1.7f, 0xFF8C6478, 1.9f, 0xFF9C3F62, 0xFFF7DDE6, 0xFF3D1024, 0xFF4A6A52, 0xFFF5B8CB, 0xFF4D1A2E, 0xFF5E4452, 0xFFFDE4EC, 0xFFB9DCC0)
        ColorPalette.PEACH -> keyed(0xFFE8AB86, 1.6f, 0xFF8A6A66, 1.9f, 0xFF96492A, 0xFFF9DFD0, 0xFF3B1608, 0xFF5F5596, 0xFFFAC3A4, 0xFF4D220E, 0xFF5F4A46, 0xFFFFE6D9, 0xFFC9C2F5)
        ColorPalette.MINT -> keyed(0xFF86C8A8, 1.6f, 0xFF5F8078, 1.9f, 0xFF23694D, 0xFFD3EFE0, 0xFF062A1B, 0xFF8A4A68, 0xFFAEE6C8, 0xFF0F3D29, 0xFF3F5850, 0xFFDCF5E8, 0xFFF2BCD2)
        ColorPalette.POWDER_BLUE -> keyed(0xFF8FBBE6, 1.6f, 0xFF64789C, 1.9f, 0xFF2F5F94, 0xFFD8E7F8, 0xFF0A2440, 0xFF8F4A3A, 0xFFB2D4F8, 0xFF143555, 0xFF445470, 0xFFE0ECFB, 0xFFFAC3B0)
        ColorPalette.BUTTER -> keyed(0xFFE0C878, 1.5f, 0xFF7A7480, 1.9f, 0xFF6D5A10, 0xFFF5E9BF, 0xFF272000, 0xFF6A4F94, 0xFFF3E0A0, 0xFF3D320A, 0xFF55505C, 0xFFFBF1CF, 0xFFD5C0F5)
        ColorPalette.OPEN_WATER, ColorPalette.MATERIAL_YOU, ColorPalette.YOUTUBE -> error("${p.name} has its own scheme object")
    }

    private val white = c(0xFFFFFFFF)
    private val errLight = c(0xFFBA1A1A); private val errDark = c(0xFFFFB4AB)

    private fun lightScheme(s: Spec): ColorScheme {
        val t = s.tint
        fun tinted(base: Color, amount: Float) = lerp(base, t, amount)
        val k = s.lightSurfaceTint
        fun surface(amount: Float) = lerp(white, t, amount * k)
        val page = surface(0.05f)
        return lightColorScheme(
            primary = s.lPrimary, onPrimary = white, primaryContainer = s.lPrimaryContainer, onPrimaryContainer = s.lOnPrimaryContainer,
            secondary = s.lSecondary, onSecondary = white, secondaryContainer = s.lSecondaryContainer, onSecondaryContainer = s.lOnSecondaryContainer,
            tertiary = s.lTertiary, onTertiary = white, tertiaryContainer = s.lTertiaryContainer, onTertiaryContainer = s.lOnTertiaryContainer,
            error = errLight, onError = white, errorContainer = c(0xFFFFDAD6), onErrorContainer = c(0xFF410002),
            background = page, onBackground = tinted(c(0xFF1C1B1F), 0.12f), surface = page, onSurface = tinted(c(0xFF1C1B1F), 0.12f),
            surfaceVariant = surface(0.16f), onSurfaceVariant = tinted(c(0xFF49454F), 0.2f),
            outline = tinted(c(0xFF79747E), 0.25f), outlineVariant = tinted(c(0xFFCAC4D0), 0.3f), scrim = Color.Black,
            inverseSurface = tinted(c(0xFF313033), 0.15f), inverseOnSurface = tinted(c(0xFFF4EFF4), 0.1f), inversePrimary = s.dPrimary,
            surfaceDim = surface(0.14f), surfaceBright = page,
            surfaceContainerLowest = surface((k - 1f) * 0.02f), surfaceContainerLow = surface(0.07f), surfaceContainer = surface(0.10f),
            surfaceContainerHigh = surface(0.13f), surfaceContainerHighest = surface(0.16f),
        )
    }

    private fun darkScheme(s: Spec): ColorScheme {
        val t = s.darkTint
        fun tinted(base: Color, amount: Float) = lerp(base, t, amount)
        fun surface(base: Color, amount: Float) = lerp(base, t, (amount * s.darkSurfaceTint).coerceAtMost(0.9f))
        val page = surface(c(0xFF0E0D10), 0.10f)
        return darkColorScheme(
            primary = s.dPrimary, onPrimary = s.dOnPrimary, primaryContainer = s.dPrimaryContainer, onPrimaryContainer = s.dOnPrimaryContainer,
            secondary = s.dSecondary, onSecondary = s.dOnSecondary, secondaryContainer = s.dSecondaryContainer, onSecondaryContainer = s.dOnSecondaryContainer,
            tertiary = s.dTertiary, onTertiary = s.dOnTertiary, tertiaryContainer = s.dTertiaryContainer, onTertiaryContainer = s.dOnTertiaryContainer,
            error = errDark, onError = c(0xFF690005), errorContainer = c(0xFF93000A), onErrorContainer = c(0xFFFFDAD6),
            background = page, onBackground = tinted(c(0xFFE6E1E5), 0.08f), surface = page, onSurface = tinted(c(0xFFE6E1E5), 0.08f),
            surfaceVariant = surface(c(0xFF2B292E), 0.2f), onSurfaceVariant = tinted(c(0xFFCAC4D0), 0.15f),
            outline = tinted(c(0xFF938F99), 0.2f), outlineVariant = surface(c(0xFF49454F), 0.25f), scrim = Color.Black,
            inverseSurface = tinted(c(0xFFE6E1E5), 0.08f), inverseOnSurface = tinted(c(0xFF313033), 0.12f), inversePrimary = s.lPrimary,
            surfaceDim = page, surfaceBright = surface(c(0xFF38363B), 0.2f),
            surfaceContainerLowest = surface(c(0xFF09080A), 0.08f), surfaceContainerLow = surface(c(0xFF151417), 0.13f), surfaceContainer = surface(c(0xFF1A191C), 0.16f),
            surfaceContainerHigh = surface(c(0xFF242327), 0.18f), surfaceContainerHighest = surface(c(0xFF2F2E32), 0.2f),
        )
    }
}
