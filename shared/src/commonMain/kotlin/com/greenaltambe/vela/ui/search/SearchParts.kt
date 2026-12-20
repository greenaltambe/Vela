@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.search

import com.greenaltambe.vela.ui.components.colorEmoji
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.extractor.DurationFilter
import com.greenaltambe.vela.extractor.SearchFilters
import com.greenaltambe.vela.extractor.SearchSort
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.ChipRow
import com.greenaltambe.vela.ui.components.formatViews
import com.greenaltambe.vela.ui.settings.segmentedShape
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing

/** What the result chips choose between. All is the mixed page, the others are views of one kind. */
enum class SearchType(val label: String, val tag: String) {
    ALL("All", "all"), VIDEOS("Videos", "videos"), SHORTS("Shorts", "shorts"), LIVE("Live", "live"), CHANNELS("Channels", "channels"), PLAYLISTS("Playlists", "playlists"),
}

/** One row of expressive toggle buttons, a check on the chosen one. */
@Composable
fun SearchTypeChips(type: SearchType, types: List<SearchType>, onType: (SearchType) -> Unit, modifier: Modifier = Modifier) {
    ChipRow(modifier.testTag("search.filters"), bleed = false) {
        types.forEach { t ->
            item(key = t.name) { com.greenaltambe.vela.ui.designsystem.VelaChip(t.label, type == t, { onType(t) }, Modifier.testTag("search.filter.${t.tag}")) }
        }
    }
}

/** How many of the filters are on: a length and an order other than the source's. */
val SearchFilters.activeCount: Int get() = (if (duration != DurationFilter.ANY) 1 else 0) + (if (sort != SearchSort.RELEVANCE) 1 else 0)

/** The filter button of the results page: an icon with the count of what is on at the end of the search bar, and on a wide window a button with its name. */
@Composable
fun FilterTuneButton(count: Int, onClick: () -> Unit) {
    if (com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT) {
        com.greenaltambe.vela.ui.designsystem.VelaButton(if (count > 0) "Filters $count" else "Filters", onClick, Modifier.testTag("search.filter.tune"), com.greenaltambe.vela.ui.designsystem.ButtonKind.SECONDARY, AppIcons.tune)
        return
    }
    Box {
        com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.tune, if (count > 0) "Filters, $count on" else "Filters", onClick, Modifier.testTag("search.filter.tune"))
        if (count > 0) Text(
            "$count", Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 5.dp).testTag("search.filter.active"),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** Length and order, on the app's own controls: the chips for the length, radio rows for the order, and one button that says how many results are left. */
@Composable
fun SearchFilterSheet(filters: SearchFilters, onChange: (SearchFilters) -> Unit, onDismiss: () -> Unit, shown: Int = 0, loaded: Int = 0) {
    com.greenaltambe.vela.ui.components.VelaSheet(onDismiss, Modifier.testTag("search.filter.sheet"), title = "Filters") {
        Column(Modifier.padding(horizontal = Spacing.gutter).padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Filters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                com.greenaltambe.vela.ui.designsystem.VelaButton("Reset", { onChange(SearchFilters(shortsOnly = filters.shortsOnly)) }, Modifier.testTag("search.filter.reset"), com.greenaltambe.vela.ui.designsystem.ButtonKind.TEXT, enabled = !filters.isDefault)
            }
            Text("Length", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.sm))
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DurationFilter.entries.forEach { d ->
                    com.greenaltambe.vela.ui.designsystem.VelaChip(
                        when (d) { DurationFilter.ANY -> "Any"; DurationFilter.SHORT -> "Under 4 min"; DurationFilter.MEDIUM -> "4 to 20 min"; DurationFilter.LONG -> "Over 20 min" },
                        filters.duration == d, { onChange(filters.copy(duration = d)) }, Modifier.testTag("search.filter.duration.${d.name}"),
                    )
                }
            }
            Text("Order", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.sm))
            SearchSort.entries.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clip(com.greenaltambe.vela.ui.theme.VelaTheme.styles.video.pressShape)
                        .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { onChange(filters.copy(sort = s)) }.heightIn(min = 48.dp).testTag("search.filter.sort.${s.name}"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.smd),
                ) {
                    androidx.compose.material3.RadioButton(selected = filters.sort == s, onClick = null)
                    Text(s.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
            com.greenaltambe.vela.ui.designsystem.VelaButton(
                if (loaded == 0) "Show results" else "Show $shown result${if (shown == 1) "" else "s"}", onDismiss,
                Modifier.fillMaxWidth().padding(top = Spacing.md).testTag("search.filter.done"),
            )
            if (loaded > 0) Text("Applies to the $loaded results loaded so far.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.xs))
        }
    }
}

/**
 * A row of the search lists: an icon at the page's margin, a line of text, and up to one trailing button. The button goes through `VelaRowEnd`, so that its icon
 * ends as far from the right edge as the first icon begins from the left. [index] and [count] are kept for callers that still pass them.
 */
@Composable
fun SearchTextRow(
    text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, index: Int, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).heightIn(min = if (com.greenaltambe.vela.ui.platform.LocalVelaPlatform.current.pointer) 48.dp else 56.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        com.greenaltambe.vela.ui.designsystem.VelaRowEnd { trailing() }
    }
}

/** Shorts as a two-column grid of tall rounded cards; asks for the next page 4 cards before the end. */
@Composable
fun ShortsGrid(videos: List<VideoSummary>, onOpen: (VideoSummary) -> Unit, onEndReached: () -> Unit, footer: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier) {
    val state = rememberLazyGridState()
    val nearEnd by remember(state, videos.size) { derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= videos.size - 4 } }
    LaunchedEffect(nearEnd, videos.size) { if (nearEnd) onEndReached() }
    LazyVerticalGrid(
        GridCells.Adaptive(com.greenaltambe.vela.ui.layout.LocalCardSizing.current.shortCard), modifier.fillMaxSize().testTag("search.shorts.grid"), state = state, contentPadding = com.greenaltambe.vela.ui.nav.barPadding(Spacing.contentPadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        items(videos, key = { it.id }, contentType = { "short" }) { v ->
            Column(Modifier.clip(MaterialTheme.shapes.large).clickable { onOpen(v) }.testTag("search.short"), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    AsyncImage(v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/hq720.jpg", null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.padding(horizontal = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(v.title.colorEmoji(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    formatViews(v.viewCount)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                }
            }
        }
        if (footer != null) item(span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}

/** The channel the search is about: a tonal card with its picture, name, subscribers and the two things you do next. */
@Composable
fun TopChannelCard(channel: com.greenaltambe.vela.extractor.ChannelRef, subscribed: Boolean, onSubscribe: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier, bell: (@Composable () -> Unit)? = null) {
    // On a wide window the card is one row, like YouTube's result: a big round picture, the name and details, and Subscribe at the end at its natural size.
    // The whole card opens the channel, so there is no separate "Go to channel" button.
    if (com.greenaltambe.vela.ui.layout.LocalWindowSize.current != com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT) {
        Row(
            modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surfaceContainerLow).clickable(onClick = onOpen).padding(horizontal = Spacing.lg, vertical = Spacing.md).testTag("search.topChannel"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            com.greenaltambe.vela.ui.components.Avatar(channel.name, size = 112.dp, url = channel.avatarUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(channel.name.colorEmoji(), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                com.greenaltambe.vela.ui.components.formatCount(channel.subscriberCount)?.let { Text("$it subscribers", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (channel.description.isNotBlank()) Text(channel.description.colorEmoji(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                com.greenaltambe.vela.ui.screens.ChannelSubscribeButton(subscribed, onSubscribe, Modifier.testTag("search.topChannel.subscribe"))
                if (subscribed) bell?.invoke()
            }
        }
        return
    }
    // On a phone the channel stands on the page itself, as a row of Library does: no card around it.
    Column(modifier.fillMaxWidth().clip(com.greenaltambe.vela.ui.theme.VelaTheme.styles.video.pressShape).clickable(onClick = onOpen).padding(vertical = Spacing.sm).testTag("search.topChannel"), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            com.greenaltambe.vela.ui.components.Avatar(channel.name, size = 64.dp, url = channel.avatarUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(channel.name.colorEmoji(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                com.greenaltambe.vela.ui.components.formatCount(channel.subscriberCount)?.let { Text("$it subscribers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (channel.description.isNotBlank()) Text(channel.description.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            com.greenaltambe.vela.ui.screens.ChannelSubscribeButton(subscribed, onSubscribe, Modifier.testTag("search.topChannel.subscribe"))
            if (subscribed) bell?.invoke()
        }
    }
}
