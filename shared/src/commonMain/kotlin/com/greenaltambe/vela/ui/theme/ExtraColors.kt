package com.greenaltambe.vela.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Colours Material has no role for: the seek-bar markers (one per SponsorBlock category), and what is drawn over video (icons and text on
 * the picture, the dimming behind them, the letterbox). They do not change with light and dark: video is video. Incognito's violet is the
 * same in every theme too, so it is recognised and never glares (the scheme's inverse colours are near white in a dark theme).
 */
data class ExtraColorTokens(
    val markers: Map<String, Color>,
    val onMedia: Color = Color(0xFFFFFFFF),
    val mediaScrim: Color = Color(0x99000000),
    val mediaBackground: Color = Color(0xFF000000),
    /** The white-hot middle of the Lightning seek bar: its bolt, sparks and head burn from the accent colour towards this. */
    val lightningCore: Color = Color(0xFFFFFFFF),
    /** The LIVE badge, where the scheme has a red of its own for it. Null: the scheme's error colours. */
    val live: Color? = null,
    val onLive: Color? = null,
    /** What marks incognito: the selected tab, the bar, the ring in place of the account's picture. */
    val incognito: Color = Color(0xFF5B46A0),
    /** An incognito tab that is not the one showing. */
    val incognitoDim: Color = Color(0xFF3B3159),
    val onIncognito: Color = Color(0xFFF5F1FF),
    /** A button on [incognito] (the bar's Exit). */
    val incognitoAccent: Color = Color(0xFFE0D4FF),
) {
    companion object {
        val Default = ExtraColorTokens(
            markers = mapOf(
                "sponsor" to Color(0xFF00D400), "selfpromo" to Color(0xFFFFFF00), "interaction" to Color(0xFFCC00FF),
                "intro" to Color(0xFF00FFFF), "outro" to Color(0xFF0202ED), "preview" to Color(0xFF008FD6),
                "music_offtopic" to Color(0xFFFF9900), "filler" to Color(0xFF7300FF), "poi_highlight" to Color(0xFFFF1684),
                "exclusive_access" to Color(0xFF008A5C),
            ),
        )
    }
}

val LocalExtraColors = staticCompositionLocalOf { ExtraColorTokens.Default }

/** The accent for "on" controls drawn over video, when the palette has a fixed one (Classic: red); null means derive it from the colour scheme. */
val LocalMediaAccent = staticCompositionLocalOf<Color?> { null }

/**
 * The colour of a control that is switched on while drawn over video (captions on, casting, sleep timer set). The picture is dark whatever the theme, so
 * the scheme's own `primary` is wrong in a light theme (it is a dark tone there): the light theme uses its light tone ([ColorScheme.inversePrimary]).
 */
fun mediaAccentFor(scheme: androidx.compose.material3.ColorScheme, fixed: Color?): Color =
    fixed ?: if (scheme.background.luminance() > 0.5f) scheme.inversePrimary else scheme.primary

/** `ExtraColors.onMedia` and friends, read from the active theme. */
object ExtraColors {
    val markers: Map<String, Color> @Composable @ReadOnlyComposable get() = LocalExtraColors.current.markers
    val onMedia: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.onMedia
    val lightningCore: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.lightningCore
    val mediaScrim: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.mediaScrim
    val mediaBackground: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.mediaBackground
    val live: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.live ?: MaterialTheme.colorScheme.error
    val onLive: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.onLive ?: MaterialTheme.colorScheme.onError
    val incognito: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.incognito
    val incognitoDim: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.incognitoDim
    val onIncognito: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.onIncognito
    val incognitoAccent: Color @Composable @ReadOnlyComposable get() = LocalExtraColors.current.incognitoAccent
    val activeOnMedia: Color @Composable @ReadOnlyComposable get() = mediaAccentFor(MaterialTheme.colorScheme, LocalMediaAccent.current)
    /** The tick of a chapter on the seek bar: the page's text colour, so it shows on either theme. */
    val chapterMarker: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onBackground
}
