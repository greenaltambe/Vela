package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.EmptyState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.ui.designsystem.VelaSectionHeader
import com.greenaltambe.vela.ui.designsystem.VelaVideoCard
import com.greenaltambe.vela.ui.designsystem.VelaVideoListItem
import com.greenaltambe.vela.ui.designsystem.VelaVideoShelf
import com.greenaltambe.vela.ui.designsystem.videoColumns
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.modules.dearrow.DeArrowSurface
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.Spacing

/**
 * Home without the pull (docs/GUIDE.md W4): only what the viewer chose to come back to. Continue watching, Watch later and the newest videos
 * from subscriptions; no recommendations, shelves, chips or YouTube's groups, and nothing is asked of YouTube for it.
 */
@Composable
fun CalmHome(services: AppServices, navigator: Navigator, modifier: Modifier = Modifier) {
    val private = services.isPrivate
    val playlistsRevision = playlistRevision(services)
    // What a card's menu changes: the history, and which channels are blocked.
    var continueTick by remember { mutableStateOf(0) }
    val blockedRevision by services.blocklist.revision.collectAsState()
    val continueWatching = remember(playlistsRevision, navigator.nowPlaying?.id, private, continueTick, blockedRevision) {
        if (private) return@remember emptyList()
        val rules = services.blocklist.rules()
        services.history.continueWatching(limit = 10) { rules.blocks(VideoSummary(it.videoId, it.title, it.channelId, "")) }
    }
    val watchLaterId = remember { services.playlists.watchLaterId() }
    val watchLater = remember(playlistsRevision) { services.playlists.items(watchLaterId).map { it.toSummary() } }
    val entries by services.feed.entries.collectAsState()
    LaunchedEffect(Unit) { if (!private && services.subscriptions.all().isNotEmpty()) services.feed.refreshIfStale() }
    val newest = remember(entries, private) {
        if (private) emptyList() else entries.asSequence().filter { !it.video.isShort }.map { it.video.copy(uploadedAt = it.video.uploadedAt ?: it.publishedAt) }.take(30).toList()
    }
    val shownNewest = rememberFiltered(services, newest, DeArrowSurface.FEED)
    val shownLater = rememberFiltered(services, watchLater, DeArrowSurface.FEED)
    val extras = rememberCardExtras(services, shownNewest + shownLater)
    val focus = remember(services.wellbeing.now.collectAsState().value) { services.wellbeing.focusNow() }

    // The same grid as Home's feed (cards of at least 280 dp, one column on a phone): a list row's picture grew far too large in a wide window.
    val phone = com.greenaltambe.vela.ui.layout.LocalWindowSize.current == com.greenaltambe.vela.ui.layout.WindowSizeClass.COMPACT
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
    val grid = videoColumns(maxWidth - Spacing.gutter * 2)
    LazyVerticalGrid(
        GridCells.Fixed(if (phone) 1 else grid.count), Modifier.fillMaxSize().testTag("home.calm"),
        contentPadding = com.greenaltambe.vela.ui.nav.barPadding(Spacing.contentPadding),
        horizontalArrangement = Arrangement.spacedBy(grid.gap), verticalArrangement = Arrangement.spacedBy(if (phone) VelaTheme.spacing.xs else VelaTheme.spacing.smd),
    ) {
        val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        item(key = "note", span = full) {
            Text(
                if (focus) "Focus mode: only what you chose to come back to." else "Calm Home: only what you chose to come back to.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("home.calm.note"),
            )
        }
        if (continueWatching.isNotEmpty()) item(key = "continue", span = full) {
            ContinueBlock(continueWatching, emptyMap(), navigator, services, tag = "calm.continue") { continueTick++ }
        }
        if (shownLater.isNotEmpty()) item(key = "later", span = full) {
            VelaVideoShelf("Watch later", shownLater, { navigator.openFrom(shownLater, it, com.greenaltambe.vela.ui.nav.ShortsFrom("Watch later", com.greenaltambe.vela.ui.nav.ShortsFrom.ROW)) }, tag = "calm.watchLater", extras = extras, onSeeAll = { navigator.push(Route.Playlist(watchLaterId)) }, menu = { v -> VideoMenu(services, v) })
        }
        if (shownNewest.isNotEmpty()) {
            item(key = "subsHeader", span = full) { VelaSectionHeader("New from your subscriptions") }
            items(shownNewest, key = { "calm-${it.id}" }) { v ->
                val open = { navigator.push(Route.Video(v)) }
                val channel = { navigator.push(Route.Channel(v.channelId, v.channelName)) }
                val menu: @Composable () -> Unit = { VideoMenu(services, v) }
                if (phone) VelaVideoListItem(v, open, Modifier.testTag("calm.subscription"), extras(v), channel, menu = menu)
                else VelaVideoCard(v, open, Modifier.testTag("calm.subscription"), extras(v), channel, menu = menu)
            }
        }
        if (continueWatching.isEmpty() && shownLater.isEmpty() && shownNewest.isEmpty()) item(key = "empty", span = full) {
            EmptyState(if (private) "Calm Home shows nothing in incognito: search for what you want to watch." else "Nothing to come back to yet. Subscribe to channels, or save videos to Watch later.")
        }
    }
    }
}
