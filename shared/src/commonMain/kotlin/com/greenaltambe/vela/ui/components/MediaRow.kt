@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.greenaltambe.vela.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.ui.designsystem.MenuSlot
import com.greenaltambe.vela.ui.designsystem.PictureBadge
import com.greenaltambe.vela.ui.designsystem.SCRIM
import com.greenaltambe.vela.ui.designsystem.VelaRowEnd
import com.greenaltambe.vela.ui.designsystem.VelaVideoSkeleton
import com.greenaltambe.vela.ui.designsystem.VideoColumns
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * The one row of the library lists (History, Downloads, a playlist): a 16:9 picture with a duration pill and an optional bar along its foot, a
 * two-line title, up to two supporting lines and a trailing slot (the overflow button). It sits on the page itself; a selected row fills with the
 * secondary container and shows a check on its picture. Long press selects, a tap while anything is selected toggles. With large pictures (Customize) it is
 * a card with the picture on top.
 */
@Composable
fun MediaRow(
    title: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    duration: String? = null,
    /** 0..1 along the foot of the picture (watched so far, or download progress); null for none. */
    progress: Float? = null,
    /** The colour of that line; null: the colour of watched progress, as on the cards and the seek bar. */
    progressColor: androidx.compose.ui.graphics.Color? = null,
    supporting: List<String> = emptyList(),
    supportingColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    selected: Boolean = false,
    dimmed: Boolean = false,
    overlay: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val container by androidx.compose.animation.animateColorAsState(if (selected) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, label = "mediaRowBg")
    val video = VelaTheme.styles.video
    val picture: @Composable (Modifier) -> Unit = { MediaPicture(thumbnailUrl, duration, progress, progressColor, selected, dimmed, overlay, it) }
    // Large pictures (Customize): laid out as a VelaVideoCard, so these lists look like every other one.
    val source = remember { MutableInteractionSource() }
    if (video.large) Box(modifier.bleed(video.pressPadding).fillMaxWidth().background(container, video.pressShape).combinedClickable(source, indication = null, onClick = onClick, onLongClick = onLongClick)) {
        Column(Modifier.padding(video.pressPadding), verticalArrangement = Arrangement.spacedBy(video.textGap)) {
            picture(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                MediaText(title, MaterialTheme.typography.titleSmall, supporting, supportingColor, Modifier.weight(1f))
                MenuSlot { trailing() }
            }
        }
        Box(Modifier.matchParentSize().clip(video.pressShape).indication(source, LocalIndication.current))
    }
    // The row's own press and background are clipped to its shape; the end of the row is not, so that the press highlight of the three dots, which reaches
    // a little past the page margin as it does on the cards, is whole.
    else Row(modifier.fillMaxWidth().background(container, MaterialTheme.shapes.extraLarge), verticalAlignment = Alignment.Top) {
        Row(
            Modifier.weight(1f).clip(MaterialTheme.shapes.extraLarge).combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs, end = Spacing.md),
            // Text from the thumbnail's top edge, as on YouTube.
            verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            picture(Modifier.width(116.dp))
            MediaText(title, MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), supporting, supportingColor, Modifier.weight(1f))
        }
        Box(Modifier.padding(top = Spacing.xs, end = Spacing.xs)) { VelaRowEnd { trailing() } }
    }
}

@Composable
private fun MediaText(title: String, style: TextStyle, supporting: List<String>, color: androidx.compose.ui.graphics.Color, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(title.colorEmoji(), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("card.title"))
    supporting.forEach { Text(it.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

/** The picture of a [MediaRow] with everything on it. */
@Composable
private fun MediaPicture(
    url: String?, duration: String?, progress: Float?, progressColor: androidx.compose.ui.graphics.Color?, selected: Boolean, dimmed: Boolean,
    overlay: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)?, modifier: Modifier,
) {
    val video = VelaTheme.styles.video
    val large = video.large
    val watched = progress != null && progress > 0f
    Box(modifier.aspectRatio(16f / 9f).clip(if (large) video.shape else MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("card.thumbnail")) {
        // YouTube's medium picture is 320 pixels wide, too few for one that fills the page.
        if (url != null) AsyncImage(if (large) url.replace("/mqdefault.jpg", "/hqdefault.jpg") else url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (dimmed) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f)))
        if (duration != null && large) PictureBadge(duration, ExtraColors.mediaScrim.copy(alpha = SCRIM), ExtraColors.onMedia, Modifier.align(Alignment.BottomEnd).padding(video.badgeMargin).padding(bottom = if (watched) video.progress else 0.dp))
        else if (duration != null) Text(
            duration, style = MaterialTheme.typography.labelSmall, color = ExtraColors.onMedia,
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.xs).background(ExtraColors.mediaBackground.copy(alpha = 0.75f), CircleShape).padding(horizontal = 6.dp, vertical = 1.dp),
        )
        if (progress != null && watched) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(if (large) video.progress else 3.dp).background(ExtraColors.mediaBackground.copy(alpha = 0.5f))) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(progressColor?.let { androidx.compose.ui.graphics.SolidColor(it) } ?: com.greenaltambe.vela.ui.theme.Accent.seekBrush))
        }
        overlay?.invoke(this)
        if (selected) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(AppIcons.check, "Selected", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

/**
 * The [MediaRow]s of a list: one under the other, or side by side where [columns] says so (large pictures in a wide window, see [LibraryScaffold]). A line of
 * them has the key of its first one.
 */
fun <T> LazyListScope.mediaItems(items: List<T>, columns: VideoColumns?, key: (T) -> Any, contentType: String, row: @Composable (T) -> Unit) {
    if (columns == null) return items(items, key = key, contentType = { contentType }) { row(it) }
    items(items.chunked(columns.count), key = { key(it.first()) }, contentType = { contentType }) { line ->
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(columns.gap)) {
            line.forEach { item -> androidx.compose.runtime.key(key(item)) { Box(Modifier.weight(1f)) { row(item) } } }
            repeat(columns.count - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** A row-shaped placeholder with the same geometry as [MediaRow], for while a list loads. */
@Composable
fun MediaRowSkeleton(modifier: Modifier = Modifier) {
    if (VelaTheme.styles.video.large) return VelaVideoSkeleton(modifier)
    Row(modifier.fillMaxWidth().padding(Spacing.xs), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(Modifier.width(116.dp).aspectRatio(16f / 9f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh))
            Box(Modifier.fillMaxWidth(0.55f).height(12.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh))
        }
    }
}
