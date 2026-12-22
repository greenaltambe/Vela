package com.greenaltambe.vela.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.LayoutDensity
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.gutterFor

/** The numbers the window classes and the page margins come from (dp). Material has no spacing tokens, so this is the one place they live. */
data class SpacingTokens(
    val xsDp: Float = 4f,
    val smDp: Float = 8f,
    val smdDp: Float = 12f,
    val mdDp: Float = 16f,
    val lgDp: Float = 24f,
    val xlDp: Float = 32f,
    /** Window width where COMPACT ends (phones) and MEDIUM (small tablets, phones in landscape) begins. */
    val mediumMinWidthDp: Float = 600f,
    /** Window width where EXPANDED (large tablets, desktop) begins. */
    val wideLayoutMinWidthDp: Float = 840f,
    /** The standard content margin per window class: one gutter for every screen, so left edges line up. */
    val gutterCompactDp: Float = 16f,
    val gutterMediumDp: Float = 24f,
    val gutterExpandedDp: Float = 32f,
    /** Nothing tappable is smaller than this in either direction. */
    val minTouchDp: Float = 48f,
    /** Nothing readable is smaller than this. */
    val minTextSp: Float = 12f,
    /** Where the grid layouts start a new column: cards are never narrower than this. */
    val gridMinCardDp: Float = 280f,
) {
    val xs: Dp get() = xsDp.dp
    val sm: Dp get() = smDp.dp
    val smd: Dp get() = smdDp.dp
    val md: Dp get() = mdDp.dp
    val lg: Dp get() = lgDp.dp
    val xl: Dp get() = xlDp.dp

    companion object {
        /** The scale for a density: compact takes a step off the page margins and the larger gaps, and leaves touch and text sizes alone. */
        fun of(density: LayoutDensity) = when (density) {
            LayoutDensity.COMFORTABLE -> SpacingTokens()
            LayoutDensity.COMPACT -> SpacingTokens(smDp = 6f, smdDp = 8f, mdDp = 12f, lgDp = 16f, xlDp = 24f, gutterCompactDp = 12f, gutterMediumDp = 16f, gutterExpandedDp = 24f)
        }
    }
}

/** The scale as [AppTheme] provides it: what `VelaTheme.spacing` reads, so the shared components follow a theme that sets other numbers. */
val LocalSpacing = staticCompositionLocalOf { SpacingTokens() }

/**
 * `Spacing.sm`, `Spacing.gutter`: the one spacing scale of the app (4, 8, 12, 16, 24, 32 dp when comfortable). All of it follows the density setting, the same
 * numbers as `VelaTheme.spacing`; only [minTouch] never changes.
 */
object Spacing {
    val xs: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.xs
    val sm: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.sm
    val smd: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.smd
    val md: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.md
    val lg: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.lg
    val xl: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.xl

    /** Minimum size of anything tappable. */
    val minTouch: Dp = SpacingTokens().minTouchDp.dp

    /** The content margin for the current window class: use this for every screen's horizontal edge. */
    val gutter: Dp @Composable @ReadOnlyComposable get() = LocalSpacing.current.gutterFor(LocalWindowSize.current).dp

    /** Padding for every scrolling screen: the window class's gutter at the sides, a little air above and below . */
    val contentPadding: PaddingValues
        @Composable @ReadOnlyComposable get() = PaddingValues(start = gutter, end = gutter, top = sm, bottom = sm)
}
