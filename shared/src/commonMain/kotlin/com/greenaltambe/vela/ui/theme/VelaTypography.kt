@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The app's type scale: Material's sizes and line heights with clear steps of weight, so a screen says what matters without a [FontWeight] of its own.
 * Page titles are bold (headline and titleLarge), and so is the title over a part of a page (titleMediumEmphasized); other titles are semibold (titleMedium, titleSmall), body and details regular, and what you
 * press medium or semibold (labels). Nothing is smaller than 12 sp.
 */
val DefaultTypography: Typography = Typography().let { m ->
    fun TextStyle.set(weight: FontWeight, spacing: TextUnit = 0.sp, size: TextUnit = fontSize) = copy(fontWeight = weight, letterSpacing = spacing, fontSize = size)
    val tight = (-0.015).em
    m.copy(
        displayLarge = m.displayLarge.set(FontWeight.Bold, tight), displayMedium = m.displayMedium.set(FontWeight.Bold, tight), displaySmall = m.displaySmall.set(FontWeight.Bold, tight),
        headlineLarge = m.headlineLarge.set(FontWeight.Bold, tight), headlineMedium = m.headlineMedium.set(FontWeight.Bold, tight), headlineSmall = m.headlineSmall.set(FontWeight.Bold, tight),
        titleLarge = m.titleLarge.set(FontWeight.Bold, tight), titleMedium = m.titleMedium.set(FontWeight.SemiBold), titleSmall = m.titleSmall.set(FontWeight.SemiBold),
        bodyLarge = m.bodyLarge.set(FontWeight.Normal), bodyMedium = m.bodyMedium.set(FontWeight.Normal), bodySmall = m.bodySmall.set(FontWeight.Normal),
        labelLarge = m.labelLarge.set(FontWeight.SemiBold), labelMedium = m.labelMedium.set(FontWeight.Medium), labelSmall = m.labelSmall.set(FontWeight.Medium, size = 12.sp),
        titleMediumEmphasized = m.titleMedium.set(FontWeight.Bold),
        // The title of the video that is playing: between a page's title and a section's.
        titleLargeEmphasized = m.titleLarge.set(FontWeight.Bold, tight, 18.sp).copy(lineHeight = 23.sp),
    )
}

/** Every style of the scale in [fonts]: display, headline and title styles in the font of the titles, body and labels in that of the text. */
fun Typography.withFonts(fonts: VelaFonts): Typography = mapStyles({ it.copy(fontFamily = fonts.titles) }) { it.copy(fontFamily = fonts.text) }

/** Every style [factor] times as big, the line height with it. Nothing goes under 12 sp, the smallest text of the app. */
fun Typography.scaled(factor: Float): Typography = if (factor == 1f) this else mapStyles { s ->
    val size = (s.fontSize.value * factor).coerceAtLeast(SpacingTokens().minTextSp)
    s.copy(fontSize = size.sp, lineHeight = s.lineHeight * (size / s.fontSize.value))
}

/** [change] applied to every style, Material's emphasized ones included; [titles] in its place to the display, headline and title styles. */
private fun Typography.mapStyles(titles: ((TextStyle) -> TextStyle)? = null, change: (TextStyle) -> TextStyle): Typography {
    fun TextStyle.f() = change(this)
    fun TextStyle.t() = (titles ?: change)(this)
    return Typography(
        displayLarge.t(), displayMedium.t(), displaySmall.t(), headlineLarge.t(), headlineMedium.t(), headlineSmall.t(),
        titleLarge.t(), titleMedium.t(), titleSmall.t(), bodyLarge.f(), bodyMedium.f(), bodySmall.f(), labelLarge.f(), labelMedium.f(), labelSmall.f(),
        displayLargeEmphasized.t(), displayMediumEmphasized.t(), displaySmallEmphasized.t(), headlineLargeEmphasized.t(), headlineMediumEmphasized.t(), headlineSmallEmphasized.t(),
        titleLargeEmphasized.t(), titleMediumEmphasized.t(), titleSmallEmphasized.t(), bodyLargeEmphasized.f(), bodyMediumEmphasized.f(), bodySmallEmphasized.f(),
        labelLargeEmphasized.f(), labelMediumEmphasized.f(), labelSmallEmphasized.f(),
    )
}
