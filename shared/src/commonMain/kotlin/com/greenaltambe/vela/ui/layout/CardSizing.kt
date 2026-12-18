package com.greenaltambe.vela.ui.layout

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.CardSize

/** The card widths of every grid and row, from the Card size setting: one place, so a grid, a carousel and a channel shelf agree. */
class CardSizing(val size: CardSize = CardSize.MEDIUM) {
    private val r get() = size.ratio
    /** Smallest card of a grid (feed, search, calm Home, subscriptions). */
    val gridMin: Dp get() = (BASE_GRID * r).dp
    /** The same for the shared video cards (`ui/designsystem/Videos.kt`), which have no channel picture and so need less room. */
    val videoMin: Dp get() = (224f * r).dp
    /** The picture of a video in a phone's list. */
    val rowPicture: Dp get() = (128f * r).dp
    /** A card in a carousel: medium and expanded windows. */
    fun carouselWidth(expanded: Boolean): Dp = ((if (expanded) 340f else 320f) * r).dp
    /** A card in a channel page's shelf. */
    val shelfCard: Dp get() = (BASE_GRID * r).dp
    val shortCard: Dp get() = (150f * r).dp
    /** A Short in a shelf between videos: on a phone narrow enough that its picture is about as tall as a video's. */
    fun shelfShort(phone: Boolean): Dp = ((if (phone) 120f else 150f) * r).dp
    val libraryMin: Dp get() = (156f * r).dp
    /** The width of the horizontal card's picture. */
    val listPictureMax: Dp get() = (168f * r).dp
    /** How wide the channel page may grow: four shelf cards and the gutters, never under the old 1280. */
    fun channelMax(gutter: Dp): Dp = maxOf(1280.dp, shelfCard * 4 + (gutter + 12.dp) * 2 + 48.dp)

    private companion object { const val BASE_GRID = 280f }
}

val LocalCardSizing = staticCompositionLocalOf { CardSizing() }
