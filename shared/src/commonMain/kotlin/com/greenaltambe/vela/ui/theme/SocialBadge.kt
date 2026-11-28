package com.greenaltambe.vela.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.library.Social

/** What lies under a mark: the app icon's rounded square, or, for a mark that has its own shape, only what shows through its holes. */
private enum class Under { TILE, DISC, SCREEN }

/** A network's colours as its own app wears them. These are the brands', so no theme changes them. */
private class Brand(val logo: String, val under: Under, val back: Brush, val ink: Color = Color.White)

private fun tile(logo: String, colour: Long, ink: Long = 0xFFFFFFFF) = Brand(logo, Under.TILE, SolidColor(Color(colour)), Color(ink))

private fun brand(social: Social): Brand = when (social) {
    Social.TIKTOK -> tile(SocialLogos.TIKTOK, 0xFF000000)
    Social.INSTAGRAM -> Brand(SocialLogos.INSTAGRAM, Under.TILE, Brush.linearGradient(listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5)), Offset(0f, Float.POSITIVE_INFINITY), Offset(Float.POSITIVE_INFINITY, 0f)))
    Social.FACEBOOK -> Brand(SocialLogos.FACEBOOK, Under.DISC, SolidColor(Color.White), Color(0xFF0866FF))
    Social.X -> tile(SocialLogos.X, 0xFF000000)
    Social.YOUTUBE -> Brand(SocialLogos.YOUTUBE, Under.SCREEN, SolidColor(Color.White), Color(0xFFFF0000))
    Social.TWITCH -> tile(SocialLogos.TWITCH, 0xFF9146FF)
    Social.DISCORD -> tile(SocialLogos.DISCORD, 0xFF5865F2)
    Social.REDDIT -> Brand(SocialLogos.REDDIT, Under.DISC, SolidColor(Color.White), Color(0xFFFF4500))
    Social.GITHUB -> tile(SocialLogos.GITHUB, 0xFF181717)
    Social.LINKEDIN -> tile(SocialLogos.LINKEDIN, 0xFF0A66C2)
    Social.SPOTIFY -> Brand(SocialLogos.SPOTIFY, Under.DISC, SolidColor(Color.Black), Color(0xFF1ED760))
    Social.PATREON -> tile(SocialLogos.PATREON, 0xFF000000)
    Social.THREADS -> tile(SocialLogos.THREADS, 0xFF000000)
    Social.BLUESKY -> tile(SocialLogos.BLUESKY, 0xFF1185FE)
}

/** The network's icon, filling whatever square it is given. */
@Composable
internal fun SocialBadge(social: Social, modifier: Modifier = Modifier) {
    val brand = remember(social) { brand(social) }
    val path = remember(social) { PathParser().parsePathString(brand.logo).toPath() }
    Canvas(modifier.fillMaxSize().testTag("social.${social.name}")) {
        val side = size.minDimension
        // On a tile the mark keeps a margin; a mark with its own shape fills the square.
        val share = if (brand.under == Under.TILE) 0.68f else 1f
        when (brand.under) {
            Under.TILE -> drawRoundRect(brand.back, size = Size(side, side), cornerRadius = CornerRadius(side * 0.24f))
            // Smaller than the mark, so no rim of it shows round the edge.
            Under.DISC -> drawCircle(brand.back, radius = side * 0.44f, center = Offset(side / 2, side / 2))
            Under.SCREEN -> drawRect(brand.back, topLeft = Offset(side * 0.36f, side * 0.32f), size = Size(side * 0.34f, side * 0.36f))
        }
        val inset = side * (1 - share) / 2
        drawContext.transform.translate(inset, inset)
        scale(side * share / 24f, pivot = Offset.Zero) { drawPath(path, brand.ink) }
        drawContext.transform.translate(-inset, -inset)
    }
}
