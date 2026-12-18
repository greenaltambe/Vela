package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * "Open water", the app's own look (docs/DESIGN_BRIEF.md): a plain page, near-black buttons and selection, and the sail red of the logo kept for
 * progress, live and small highlights. Seed colour: [SailRed]. Hand-authored so every role is visible in one place.
 */
object OpenWaterColorSchemes {
    /** The seed: the sail of the logo. */
    val SailRed = Color(0xFFB3261E)

    /** The played part of a progress bar, the mark and the unread dots: the seed a little lighter, so it reads on white, on near black and over pictures. */
    val ProgressRed = Color(0xFFD93A30)

    /** A control that is switched on over video: the primary is near black or near white, which is invisible there or no different from "off". */
    val MediaRed = Color(0xFFFF8A80)

    val Light: ColorScheme = lightColorScheme(
        primary = Color(0xFF1B1716), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE9E0DC), onPrimaryContainer = Color(0xFF1B1716),
        secondary = Color(0xFF5F5552), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE9E0DC), onSecondaryContainer = Color(0xFF1B1716),
        tertiary = SailRed, onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDAD6), onTertiaryContainer = Color(0xFF410002),
        error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        background = Color(0xFFFFFFFF), onBackground = Color(0xFF1B1716),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1B1716),
        surfaceVariant = Color(0xFFF3EEEC), onSurfaceVariant = Color(0xFF625956),
        outline = Color(0xFF857A76), outlineVariant = Color(0xFFE2D9D6),
        scrim = Color(0xFF000000),
        inverseSurface = Color(0xFF2E2826), inverseOnSurface = Color(0xFFF7F1EF), inversePrimary = Color(0xFFF3EEEC),
        surfaceDim = Color(0xFFE5DBD7), surfaceBright = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBF9F8), surfaceContainer = Color(0xFFF6F2F0),
        surfaceContainerHigh = Color(0xFFF1EAE7), surfaceContainerHighest = Color(0xFFE9E0DC),
    )

    val Dark: ColorScheme = darkColorScheme(
        primary = Color(0xFFF3EEEC), onPrimary = Color(0xFF1B1716),
        primaryContainer = Color(0xFF3D3431), onPrimaryContainer = Color(0xFFF3EEEC),
        secondary = Color(0xFFCFC4C0), onSecondary = Color(0xFF2B2422),
        secondaryContainer = Color(0xFF3D3431), onSecondaryContainer = Color(0xFFF3EEEC),
        tertiary = Color(0xFFFF8A80), onTertiary = Color(0xFF4A0004),
        tertiaryContainer = Color(0xFF8C1D18), onTertiaryContainer = Color(0xFFFFDAD6),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF151110), onBackground = Color(0xFFF3EEEC),
        surface = Color(0xFF151110), onSurface = Color(0xFFF3EEEC),
        surfaceVariant = Color(0xFF302927), onSurfaceVariant = Color(0xFFB9AFAB),
        outline = Color(0xFF8C807C), outlineVariant = Color(0xFF3B322F),
        scrim = Color(0xFF000000),
        inverseSurface = Color(0xFFF3EEEC), inverseOnSurface = Color(0xFF2E2826), inversePrimary = Color(0xFF1B1716),
        surfaceDim = Color(0xFF151110), surfaceBright = Color(0xFF453B38),
        surfaceContainerLowest = Color(0xFF0F0C0B), surfaceContainerLow = Color(0xFF1D1816), surfaceContainer = Color(0xFF231D1B),
        surfaceContainerHigh = Color(0xFF2A2321), surfaceContainerHighest = Color(0xFF3D3431),
    )
}

/** The colours Android makes from the wallpaper (Material You, Android 12 and later), for both themes. The Android app provides them; null anywhere else. */
class DynamicColors(val light: ColorScheme, val dark: ColorScheme)

val LocalDynamicColors = androidx.compose.runtime.staticCompositionLocalOf<DynamicColors?> { null }
