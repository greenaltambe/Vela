@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import vela.shared.generated.resources.Res
import vela.shared.generated.resources.figtree_bold
import vela.shared.generated.resources.figtree_medium
import vela.shared.generated.resources.figtree_regular
import vela.shared.generated.resources.figtree_semibold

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

/** Figtree (SIL Open Font License), in the four weights the scale uses. A letter it does not have comes from the system's font. */
@Composable
fun velaFontFamily(): FontFamily {
    val regular = Font(Res.font.figtree_regular, FontWeight.Normal)
    val medium = Font(Res.font.figtree_medium, FontWeight.Medium)
    val semibold = Font(Res.font.figtree_semibold, FontWeight.SemiBold)
    val bold = Font(Res.font.figtree_bold, FontWeight.Bold)
    return remember(regular, medium, semibold, bold) { FontFamily(regular, medium, semibold, bold) }
}

/** Every style of the scale in [family]. */
fun Typography.withFamily(family: FontFamily): Typography = mapStyles { it.copy(fontFamily = family) }

/** Every style [factor] times as big, the line height with it. Nothing goes under 12 sp, the smallest text of the app. */
fun Typography.scaled(factor: Float): Typography = if (factor == 1f) this else mapStyles { s ->
    val size = (s.fontSize.value * factor).coerceAtLeast(SpacingTokens().minTextSp)
    s.copy(fontSize = size.sp, lineHeight = s.lineHeight * (size / s.fontSize.value))
}

/** [change] applied to every style, Material's emphasized ones included. */
private fun Typography.mapStyles(change: (TextStyle) -> TextStyle): Typography {
    fun TextStyle.f() = change(this)
    return Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(), headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(), bodyLarge.f(), bodyMedium.f(), bodySmall.f(), labelLarge.f(), labelMedium.f(), labelSmall.f(),
        displayLargeEmphasized.f(), displayMediumEmphasized.f(), displaySmallEmphasized.f(), headlineLargeEmphasized.f(), headlineMediumEmphasized.f(), headlineSmallEmphasized.f(),
        titleLargeEmphasized.f(), titleMediumEmphasized.f(), titleSmallEmphasized.f(), bodyLargeEmphasized.f(), bodyMediumEmphasized.f(), bodySmallEmphasized.f(),
        labelLargeEmphasized.f(), labelMediumEmphasized.f(), labelSmallEmphasized.f(),
    )
}
