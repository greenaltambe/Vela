package com.greenaltambe.vela.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor

/** The accent as a brush, for the few places a brush (not a colour) is asked for: selected marks, progress fills, outlines. One solid colour: the theme's primary. */
/** A colour the played part of the seek bar (and the watched bar on a card) takes instead of the primary, for a scheme whose primary is neutral (Classic: red). Null: the primary. */
val LocalSeekColor = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/** The progress bar's colours in a scheme whose bar is a blend though its accent is not ([Palettes.seekBlend]). */
val LocalSeekBlend = androidx.compose.runtime.staticCompositionLocalOf<List<Color>?> { null }

/** What links are mixed from ([Palettes.link]). Null: YouTube's blue. */
val LocalLinkTint = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/**
 * The accents of a scheme, as one colour or as a blend of two or three: [fill] for main buttons and the chosen tab, with [onFill] readable on all of it, [progress] for the
 * progress bars and the logo, and [glow], a wash at the top of the page (null: none). Text, links and icons keep the scheme's one primary.
 */
class AccentLook(val fill: List<Color>, val onFill: Color, val progress: List<Color>, val glow: Color?) {
    val fillBrush: Brush = Brush.linearGradient(fill)
}

/**
 * The page's own colour, with the scheme's glow at the top of the window. For the page and for whatever has to cover it, such as a top bar: the glow is measured from
 * the top of the window, so that a bar and the page under it are one surface.
 */
@Composable
fun Modifier.pageGround(): Modifier {
    val page = background(MaterialTheme.colorScheme.background)
    val glow = LocalAccentLook.current?.glow ?: return page
    val strength = glowStrength(isDarkTheme())
    var top by remember { mutableFloatStateOf(0f) }
    return page.onPlaced { top = it.positionInRoot().y }
        .drawBehind { drawRect(Brush.verticalGradient(listOf(glow.copy(alpha = strength), glow.copy(alpha = 0f)), startY = -top, endY = GLOW_HEIGHT.toPx() - top)) }
}

internal fun glowStrength(dark: Boolean) = if (dark) 0.32f else 0.26f

private val GLOW_HEIGHT = 160.dp

/** The accents of the scheme on screen; null in the quiet schemes, where the chosen tab has a neutral tint ([Palettes.accents]). */
val LocalAccentLook = androidx.compose.runtime.staticCompositionLocalOf<AccentLook?> { null }

object Accent {
    val look: AccentLook? @Composable @ReadOnlyComposable get() = LocalAccentLook.current

    /** The colour of played / watched progress. */
    val seek: Color @Composable @ReadOnlyComposable get() = look?.progress?.first() ?: LocalSeekColor.current ?: MaterialTheme.colorScheme.primary
    val seekBrush: Brush @Composable @ReadOnlyComposable get() = (look?.progress ?: LocalSeekBlend.current)?.let { Brush.horizontalGradient(it) } ?: SolidColor(seek)
    val seekColors: List<Color> @Composable @ReadOnlyComposable get() = look?.progress ?: LocalSeekBlend.current ?: seek.let { listOf(it, it) }

    /** Links and times in text, readable on the page: the palette's red where it has one, else YouTube's blue. */
    val link: Color
        @Composable @ReadOnlyComposable get() {
            val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            return LocalLinkTint.current?.let { lerp(it, if (dark) Color.White else Color.Black, if (dark) 0.35f else 0.1f) } ?: if (dark) YoutubeLinkColors.onDark else YoutubeLinkColors.onLight
        }

    val brush: Brush @Composable @ReadOnlyComposable get() = look?.fillBrush ?: SolidColor(MaterialTheme.colorScheme.primary)
    /** What is drawn on [brush]. */
    val onBrush: Color @Composable @ReadOnlyComposable get() = look?.onFill ?: MaterialTheme.colorScheme.onPrimary

    /** For the APIs that take a list of gradient stops (one colour twice where the scheme has one accent). */
    val colors: List<Color> @Composable @ReadOnlyComposable get() = look?.progress ?: MaterialTheme.colorScheme.primary.let { listOf(it, it) }
}
