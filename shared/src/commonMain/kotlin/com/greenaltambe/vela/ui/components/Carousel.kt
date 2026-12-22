package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import com.greenaltambe.vela.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass

/**
 * The one way a row of things scrolls sideways in Vela: a title (and, when the row has a reason, a line under it), "See all" at the end of the
 * title line, then a row that runs through the screen's side gutters (so it visibly goes on past the edge) and settles on a card at a time.
 * [content] draws one item at the width the row asks for: on a phone 82 % of the page, so one large picture and the start of the next.
 */
@Composable
fun <T> Carousel(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    tag: String = "carousel",
    seeAllLabel: String = "See all",
    /** The width of one card when the screen does not decide it (Shorts are narrow). */
    fixedCardWidth: Dp? = null,
    content: @Composable (item: T, cardWidth: Dp) -> Unit,
) {
    val gutter = Spacing.gutter
    val size = LocalWindowSize.current
    Column(modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Column {
            SectionHeader(title) {
                if (onSeeAll != null) TextButton(onClick = onSeeAll, modifier = Modifier.testTag("$tag.all")) { Text(seeAllLabel, maxLines = 1) }
            }
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = Spacing.xs))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = fixedCardWidth ?: when (size) { WindowSizeClass.COMPACT -> maxWidth * 0.82f; WindowSizeClass.MEDIUM -> com.greenaltambe.vela.ui.layout.LocalCardSizing.current.carouselWidth(false); WindowSizeClass.EXPANDED -> com.greenaltambe.vela.ui.layout.LocalCardSizing.current.carouselWidth(true) }
            HScrollRow(Modifier.bleed(gutter).testTag("$tag.row"), Arrangement.spacedBy(Spacing.md), PaddingValues(horizontal = gutter), snap = fixedCardWidth == null) {
                items(items, key = key) { item -> content(item, width) }
            }
        }
    }
}

/** A carousel of videos: the same card as the feed (picture, title, channel, numbers, the "..." menu), only at the carousel's width. */
@Composable
fun VideoCarousel(
    title: String,
    videos: List<VideoSummary>,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    tag: String = "carousel",
    extras: (VideoSummary) -> CardExtras = { CardExtras() },
    onOpen: (VideoSummary) -> Unit,
    onChannel: ((VideoSummary) -> Unit)? = null,
    trailing: @Composable ((VideoSummary) -> Unit)? = null,
    /** False where the videos carry no channel (the watch history lists none): an empty circle would only be a gap. */
    showChannelAvatar: Boolean = true,
) {
    Carousel(title, videos, { it.id }, modifier, subtitle, onSeeAll, tag) { v, width ->
        VideoCard(
            v, { onOpen(v) }, Modifier.width(width).testTag("$tag.item"), style = VideoCardStyle.VERTICAL, extras = extras(v),
            onChannelClick = onChannel?.let { c -> { c(v) } }, trailing = trailing?.let { t -> { t(v) } }, showChannelAvatar = showChannelAvatar,
        )
    }
}

/** A strip of chips (filters, topics, sort orders): the same scroller as the carousels, running through the gutters, no snapping. */
@Composable
fun ChipRow(modifier: Modifier = Modifier, bleed: Boolean = true, state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(), content: LazyListScope.() -> Unit) {
    val gutter = Spacing.gutter
    // [bleed]: the parent is padded by the gutter (a list's content padding), so the row reaches through it; otherwise the row sits in the full width and only pads itself.
    HScrollRow(if (bleed) modifier.bleed(gutter) else modifier, Arrangement.spacedBy(Spacing.sm), PaddingValues(horizontal = gutter), state = state, content = content)
}

/** Scrolls [state]'s row just far enough that item [index] is whole in view, with the gutter beside it; nothing happens when it already is. */
suspend fun bringIntoView(state: androidx.compose.foundation.lazy.LazyListState, index: Int) {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) { state.animateScrollToItem(index); return }
    val margin = info.beforeContentPadding.toFloat()
    val start = item.offset - margin
    val end = item.offset + item.size - (info.viewportEndOffset - info.afterContentPadding)
    when {
        start < 0 -> state.animateScrollBy(start.toFloat())
        end > 0 -> state.animateScrollBy(end.toFloat())
    }
}
