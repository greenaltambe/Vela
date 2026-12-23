package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * YouTube's own colours, taken from the stylesheet of youtube.com on 2026-12-23 (its `--yt-sys-color-baseline--…` values, named beside the colours here).
 * Black or white buttons on a plain page, blue links, and red only for progress, live and the logo.
 */
object YoutubeColorSchemes {
    /** static-brand-red, and the pink its progress bar ends in: `linear-gradient(to right, #f03 80%, #ff2791 100%)`. */
    val BrandRed = Color(0xFFFF0033)
    private val Magenta = Color(0xFFFF2791)

    /** That gradient as evenly spaced colours: the first four fifths are the red. */
    val Progress: List<Color> = List(5) { BrandRed } + Magenta

    /** red-indicator, with white on it: the LIVE badge, the same in both themes. */
    val Live = Color(0xFFE1002D)
    val OnLive = Color(0xFFFFFFFF)

    /** brand-red-contrast of the dark theme: a control that is switched on over video. */
    val MediaRed = Color(0xFFFF5577)

    /** additive-background: what buttons, chips, fields and the chosen row of the side bar lie on. See-through, so it shows on the page and on a menu alike. */
    fun additive(light: Boolean): Color = if (light) Color(0x0D000000) else Color(0x1AFFFFFF)

    val Light: ColorScheme = lightColorScheme(
        primary = Color(0xFF0F0F0F), onPrimary = Color(0xFFFFFFFF), // inverted-background
        primaryContainer = Color(0xFFE5E5E5), onPrimaryContainer = Color(0xFF0F0F0F), // outline-opaque
        secondary = Color(0xFF606060), onSecondary = Color(0xFFFFFFFF), // text-secondary
        secondaryContainer = Color(0xFFF2F2F2), onSecondaryContainer = Color(0xFF0F0F0F), // additive-background on the page
        tertiary = Color(0xFF065FD4), onTertiary = Color(0xFFFFFFFF), // call-to-action
        tertiaryContainer = Color(0xFFDEF1FF), onTertiaryContainer = Color(0xFF065FD4), // suggested-action
        error = Color(0xFFC30027), onError = Color(0xFFFFFFFF), // error-indicator
        errorContainer = Color(0xFFFFDDE4), onErrorContainer = Color(0xFF990412), // error-background-red on the page, text-error
        background = Color(0xFFFFFFFF), onBackground = Color(0xFF0F0F0F), // base-background, text-primary
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0F0F0F),
        surfaceVariant = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF606060),
        outline = Color(0xFF909090), outlineVariant = Color(0xFFE5E5E5), // text-disabled, outline-opaque
        scrim = Color(0xFF000000),
        inverseSurface = Color(0xFF0F0F0F), inverseOnSurface = Color(0xFFFFFFFF), inversePrimary = Color(0xFF3EA6FF),
        surfaceDim = Color(0xFFF2F2F2), surfaceBright = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF9F9F9), surfaceContainer = Color(0xFFF9F9F9), // menu-background, surface-container
        surfaceContainerHigh = Color(0xFFF2F2F2), surfaceContainerHighest = Color(0xFFE5E5E5),
    )

    val Dark: ColorScheme = darkColorScheme(
        primary = Color(0xFFF1F1F1), onPrimary = Color(0xFF0F0F0F), // inverted-background
        primaryContainer = Color(0xFF3F3F3F), onPrimaryContainer = Color(0xFFF1F1F1), // outline-opaque
        secondary = Color(0xFFAAAAAA), onSecondary = Color(0xFF0F0F0F), // text-secondary
        secondaryContainer = Color(0xFF3F3F3F), onSecondaryContainer = Color(0xFFF1F1F1),
        tertiary = Color(0xFF3EA6FF), onTertiary = Color(0xFF0F0F0F), // call-to-action
        tertiaryContainer = Color(0xFF263850), onTertiaryContainer = Color(0xFF3EA6FF), // suggested-action
        error = Color(0xFFFF5577), onError = Color(0xFF0F0F0F), // error-indicator
        errorContainer = Color(0xFF3F1D24), onErrorContainer = Color(0xFFFFBFBD), // error-background-red on the page, text-error
        background = Color(0xFF0F0F0F), onBackground = Color(0xFFF1F1F1), // base-background, text-primary
        surface = Color(0xFF0F0F0F), onSurface = Color(0xFFF1F1F1),
        surfaceVariant = Color(0xFF272727), onSurfaceVariant = Color(0xFFAAAAAA), // additive-background on the page
        outline = Color(0xFF717171), outlineVariant = Color(0xFF3F3F3F), // text-disabled, outline-opaque
        scrim = Color(0xFF000000),
        inverseSurface = Color(0xFFF1F1F1), inverseOnSurface = Color(0xFF0F0F0F), inversePrimary = Color(0xFF065FD4),
        surfaceDim = Color(0xFF0F0F0F), surfaceBright = Color(0xFF3F3F3F),
        surfaceContainerLowest = Color(0xFF0F0F0F), surfaceContainerLow = Color(0xFF181818), surfaceContainer = Color(0xFF212121), // surface-container, raised-background
        surfaceContainerHigh = Color(0xFF282828), surfaceContainerHighest = Color(0xFF3F3F3F), // menu-background, additive-background on a menu
    )
}
