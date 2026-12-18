package com.greenaltambe.vela.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.extractor.Chapter
import com.greenaltambe.vela.library.currentChapter
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.theme.VelaTheme

/** The chapters of a video: a picture, the name and where each starts. The one playing is marked, and the list opens there. A tap goes to the chapter. */
@Composable
fun ChaptersPart(chapters: List<Chapter>, positionMs: Long, onSeek: (Long) -> Unit, padding: PaddingValues, modifier: Modifier = Modifier, videoThumbnailUrl: String? = null) {
    val current = currentChapter(chapters, positionMs)
    val space = VelaTheme.spacing
    val start = chapters.indexOf(current).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (start - 1).coerceAtLeast(0))
    // The mark around the playing chapter reaches a little past the pictures, which stay in line with the rest of the panel.
    val side = (padding.calculateStartPadding(LocalLayoutDirection.current) - space.sm).coerceAtLeast(0.dp)
    LazyColumn(
        modifier.fillMaxSize().testTag("chapters.list"), state = listState,
        contentPadding = PaddingValues(start = side, end = side, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
    ) {
        itemsIndexed(chapters, key = { i, c -> "${c.startSeconds}-$i" }) { _, c ->
            val now = c == current
            Row(
                Modifier.fillMaxWidth().clip(VelaTheme.styles.card.shape).background(if (now) VelaTheme.surfaces.sheetGroup else Color.Transparent)
                    .clickable(role = Role.Button) { onSeek(c.startSeconds * 1000) }.semantics { selected = now }.heightIn(min = VelaTheme.styles.target).padding(horizontal = space.sm, vertical = VelaTheme.styles.video.pressPadding).testTag("chapters.row"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.smd),
            ) {
                AsyncImage(
                    c.thumbnailUrl ?: videoThumbnailUrl, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.width(VelaTheme.styles.panel.picture).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.extraSmall).background(VelaTheme.surfaces.field),
                )
                Column(Modifier.weight(1f)) {
                    Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(formatTimestamp(c.startSeconds) + if (now) ", playing now" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** The chapters on their own, for a player without a page around it. */
@Composable
fun ChaptersPanel(chapters: List<Chapter>, positionMs: Long, onSeek: (Long) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier, videoThumbnailUrl: String? = null) =
    VelaPanel(listOf(PanelPart("chapters", "Chapters")), "chapters", {}, modifier, onClose = onDismiss, tag = "chapters") { _, _, padding -> ChaptersPart(chapters, positionMs, onSeek, padding, videoThumbnailUrl = videoThumbnailUrl) }
