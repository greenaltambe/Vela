@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.CardExtras
import com.greenaltambe.vela.ui.components.CardMenuRequest
import com.greenaltambe.vela.ui.components.HScrollRow
import com.greenaltambe.vela.ui.components.LocalCardMenuRequest
import com.greenaltambe.vela.ui.components.opensMenu
import com.greenaltambe.vela.ui.components.bleed
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.formatAge
import com.greenaltambe.vela.ui.components.formatDuration
import com.greenaltambe.vela.ui.components.formatViews
import com.greenaltambe.vela.ui.layout.LocalCardSizing
import com.greenaltambe.vela.ui.layout.LocalWindowSize
import com.greenaltambe.vela.ui.layout.WindowSizeClass
import com.greenaltambe.vela.ui.look.ComponentIds
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.look.shimmer
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.time.Clock

/** From here on text takes the room of the picture: a smaller picture beside it, and more lines before a title is cut. */
private const val LARGE_TEXT = 1.5f

internal val largeText: Boolean @Composable @ReadOnlyComposable get() = LocalDensity.current.fontScale >= LARGE_TEXT

/** The columns of a grid of [VelaVideoCard]s in [width], with the gap between them. A [VelaShelf] over the grid takes the same, so its cards stand in line with it. */
class VideoColumns(val count: Int, val gap: Dp, val card: Dp)

@Composable
fun videoColumns(width: Dp): VideoColumns {
    val gap = VelaTheme.spacing.md
    val sizing = LocalCardSizing.current
    val count = ((width + gap) / (sizing.videoMin + gap)).toInt().coerceAtLeast(1)
    return VideoColumns(count, gap, (width - gap * (count - 1)) / count)
}

/** A video with its picture on top: in a grid, and in a [VelaShelf]. It lies flat on the page. */
@Composable
fun VelaVideoCard(
    video: VideoSummary, onClick: () -> Unit, modifier: Modifier = Modifier, extras: CardExtras = CardExtras(),
    /** With a mouse the channel's name is a link; with touch it is too small to hit, and the [menu] has "Go to channel". */
    onChannelClick: (() -> Unit)? = null,
    /** For a started video: what is left of it, such as "12 min left". It takes the place of the numbers. */
    left: String? = null,
    menu: (@Composable () -> Unit)? = null,
) = Pressable(video, onClick, modifier) { shown, inner ->
    val s = VelaTheme.styles.video
    Column(inner, verticalArrangement = Arrangement.spacedBy(s.textGap)) {
        VelaThumbnail(shown.video, shown.thumbnail, extras, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            VideoText(shown, extras, left, onChannelClick, numberLines = if (largeText) 2 else 1, Modifier.weight(1f))
            if (menu != null) MenuSlot(menu)
        }
    }
}

/**
 * A video as a row, its picture at the start: how a phone lists them, so several fit on the screen. A title of two lines with the channel and the numbers is as
 * tall as the picture; where the text is taller (large text) the picture stands in its middle, so the highlight of a press is even around the row.
 */
@Composable
fun VelaVideoRow(
    video: VideoSummary, onClick: () -> Unit, modifier: Modifier = Modifier, extras: CardExtras = CardExtras(),
    onChannelClick: (() -> Unit)? = null, left: String? = null, menu: (@Composable () -> Unit)? = null,
) = Pressable(video, onClick, modifier) { shown, inner ->
    val s = VelaTheme.styles.video
    Row(inner, verticalAlignment = Alignment.Top) {
        VelaThumbnail(shown.video, shown.thumbnail, extras, Modifier.align(Alignment.CenterVertically).rowPicture())
        VideoText(shown, extras, left, onChannelClick, numberLines = 2, Modifier.weight(1f).padding(start = VelaTheme.spacing.smd), lineGap = 0.dp, numbersReach = if (menu != null) menuWidth else 0.dp)
        if (menu != null) MenuSlot(menu)
    }
}

/**
 * One video of a list that is one column wide: a [VelaVideoRow], or a [VelaVideoCard] when Customize asks for large pictures. Every such list uses it, except
 * where a large picture would be in the way: the queue, whose rows are dragged, and a video attached to a post.
 */
@Composable
fun VelaVideoListItem(
    video: VideoSummary, onClick: () -> Unit, modifier: Modifier = Modifier, extras: CardExtras = CardExtras(),
    onChannelClick: (() -> Unit)? = null, menu: (@Composable () -> Unit)? = null,
) = if (VelaTheme.styles.video.large) VelaVideoCard(video, onClick, modifier, extras, onChannelClick, menu = menu) else VelaVideoRow(video, onClick, modifier, extras, onChannelClick, menu = menu)

/** As wide as the card size says, less on a narrow screen and with large text, so the title keeps its room. */
@Composable
private fun Modifier.rowPicture(): Modifier {
    val wanted = LocalCardSizing.current.rowPicture * if (largeText) 0.8f else 1f
    return layout { measurable, constraints ->
        val width = minOf(wanted.roundToPx(), (constraints.maxWidth * ROW_PICTURE_SHARE).toInt())
        val p = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(p.width, p.height) { p.place(0, 0) }
    }
}

private const val ROW_PICTURE_SHARE = 0.38f

/** The share of the icon's box that the three dots themselves are wide. */
private const val DOTS_SHARE = 4f / 24f

/** How far the round highlight of the three dots reaches past the content, so that the dots themselves, not their box, end in line with the picture. */
private val menuOverhang: Dp @Composable @ReadOnlyComposable get() = VelaTheme.styles.video.let { (it.menu - it.menuDots * DOTS_SHARE) / 2 }

/**
 * [menuOverhang] on a card. A mouse shows the highlight of the card and that of its dots at once, so there the round one stays inside the card's: it reaches as
 * far past the content's end as past its top. With touch only one of them shows, and the dots end in line with the picture.
 */
private val cardMenuOverhang: Dp @Composable @ReadOnlyComposable get() = if (LocalVelaPlatform.current.pointer) (VelaTheme.styles.video.menu / 2 - TITLE_MIDDLE).coerceIn(0.dp, VelaTheme.styles.video.pressPadding) else menuOverhang

/** What [MenuSlot] takes from a row. */
private val menuWidth: Dp @Composable @ReadOnlyComposable get() = VelaTheme.styles.target - cardMenuOverhang

/** The place of a card's [VelaMoreButton]: level with the title's first line, at the picture's end, the room to press reaching a little past both ([cardMenuOverhang]). */
@Composable
internal fun MenuSlot(menu: @Composable () -> Unit) {
    val over = cardMenuOverhang
    Box(Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        val up = (p.height / 2 - TITLE_MIDDLE.roundToPx()).coerceAtLeast(0)
        layout(p.width - over.roundToPx(), (p.height - up).coerceAtLeast(0)) { p.place(0, -up) }
    }) { menu() }
}

/**
 * The end of a row of a list. Whatever stands last in a row, the three dots or a round button, goes through this, so that its edge, and not the room around it,
 * ends where the page's margin does and the row's two sides are the same. Rows that use [com.greenaltambe.vela.ui.components.MediaRow] get it from the row.
 */
@Composable
fun VelaRowEnd(modifier: Modifier = Modifier, content: @Composable () -> Unit) { Box(modifier.dotsInLine(), contentAlignment = Alignment.CenterEnd) { content() } }

/** For a [VelaMoreButton] at the end of a line: the dots themselves, not the room around them, end in line with the page, as pictures and text begin in line with it. */
@Composable
internal fun Modifier.dotsInLine(): Modifier {
    val over = menuOverhang
    return layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        layout((p.width - over.roundToPx()).coerceAtLeast(0), p.height) { p.place(0, 0) }
    }
}

/** For a round button that stands where a card's three dots would: its edge, not only its icon, ends in line with the picture. */
@Composable
internal fun Modifier.roundInLine(): Modifier = padding(end = cardMenuOverhang)

private val TITLE_MIDDLE = 12.dp

/** The three dots of a video card. All of the target can be pressed; the highlight is a smaller circle around the dots, at the target's end. */
@Composable
fun VelaMoreButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.video
    val source = remember { MutableInteractionSource() }
    Box(modifier.size(VelaTheme.styles.target).clickable(source, indication = null, role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.size(s.menu).clip(VelaTheme.styles.button.shape).indication(source, LocalIndication.current), contentAlignment = Alignment.Center) {
            Icon(AppIcons.more, label, Modifier.size(s.menuDots), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** What a card shows of a video: DeArrow's title and picture, or the original ones after a long press. */
private class ShownVideo(val video: VideoSummary, val title: String, val thumbnail: String?, val original: Boolean)

/**
 * What every video card shares: pressing anywhere opens it, a long press shows the original title and picture where DeArrow replaced them, and with a mouse a
 * tooltip has the whole title. The highlight reaches a little past the content, which stays in line with the page's margin.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Pressable(video: VideoSummary, onClick: () -> Unit, modifier: Modifier, card: @Composable (ShownVideo, Modifier) -> Unit) {
    var original by remember(video.id) { mutableStateOf(false) }
    val replaced = video.originalTitle != null || video.originalThumbnailUrl != null
    val shown = if (original) ShownVideo(video, video.originalTitle ?: video.title, video.originalThumbnailUrl ?: video.thumbnailUrl, true) else ShownVideo(video, video.title, video.thumbnailUrl, false)
    val s = VelaTheme.styles.video
    val source = remember { MutableInteractionSource() }
    val request = remember { CardMenuRequest() }
    // The card itself does not clip: with touch the three dots' highlight reaches past it. Only the card's own highlight is cut to shape, over the content.
    val pressable = @Composable { m: Modifier ->
        Box(m.bleed(s.pressPadding).fillMaxWidth().testTag(ComponentIds.VIDEO_CARD).combinedClickable(
            source, indication = null, role = Role.Button, onClick = onClick, onLongClickLabel = if (replaced) "Show the original title" else null, onLongClick = if (replaced) ({ original = !original }) else null,
        ).opensMenu(request)) {
            card(shown, Modifier.padding(s.pressPadding))
            Box(Modifier.matchParentSize().clip(s.pressShape).indication(source, LocalIndication.current))
        }
    }
    CompositionLocalProvider(LocalCardMenuRequest provides request) {
        if (LocalVelaPlatform.current.pointer) VelaTooltip(shown.title, modifier) { pressable(Modifier) } else pressable(modifier)
    }
}

@Composable
private fun VideoText(shown: ShownVideo, extras: CardExtras, left: String?, onChannelClick: (() -> Unit)?, numberLines: Int, modifier: Modifier, lineGap: Dp = 2.dp, /** How far the numbers may go on under the three dots, which end above them. */ numbersReach: Dp = 0.dp) {
    val video = shown.video
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodySmall
    Column(modifier, verticalArrangement = Arrangement.spacedBy(lineGap)) {
        Text(shown.title.colorEmoji(), Modifier.testTag("card.title"), style = MaterialTheme.typography.titleSmall, maxLines = if (largeText) 3 else 2, overflow = TextOverflow.Ellipsis)
        // "Field Notes, 12 min left" on one line, where a long name gives way and what is left does not.
        val together = left != null && video.channelName.isNotBlank() && !largeText
        if (together) Row {
            Text(video.channelName.colorEmoji(), Modifier.weight(1f, fill = false).testTag("card.channel"), style = style, color = quiet, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(", $left", Modifier.testTag("card.meta"), style = style, color = quiet, maxLines = 1, softWrap = false)
        }
        else if (video.channelName.isNotBlank()) {
            val link = if (onChannelClick != null && LocalVelaPlatform.current.pointer) Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClickLabel = "Open the channel", role = Role.Button, onClick = onChannelClick) else Modifier
            Text(video.channelName.colorEmoji(), link.testTag("card.channel"), style = style, color = quiet, maxLines = if (largeText) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
        val numbers = remember(video.viewCount, video.uploadedAt, video.publishedText, extras.badge, left, shown.original) {
            listOfNotNull(
                left ?: formatViews(video.viewCount), (formatAge(video.uploadedAt, Clock.System.now()) ?: video.publishedText).takeIf { left == null }, extras.badge, "original".takeIf { shown.original },
            ).joinToString(" • ")
        }
        if (!together && numbers.isNotEmpty()) Text(numbers, Modifier.reachPastEnd(numbersReach).testTag("card.meta"), style = style, color = quiet, maxLines = numberLines, overflow = TextOverflow.Ellipsis)
    }
}

/** Lets a line be [extra] wider than its column gives it, without taking the room. */
private fun Modifier.reachPastEnd(extra: Dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra.roundToPx()))
    layout(minOf(p.width, constraints.maxWidth), p.height) { p.place(0, 0) }
}

/** A video's picture with everything drawn on it: the length, LIVE and the like, downloaded, and how much of it was watched. */
@Composable
fun VelaThumbnail(video: VideoSummary, url: String?, extras: CardExtras, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.video
    val c = MaterialTheme.colorScheme
    Box(modifier.aspectRatio(16f / 9f).clip(s.shape).background(VelaTheme.surfaces.field).testTag("card.thumbnail")) {
        // Some feeds arrive without a picture; YouTube serves one for every video id.
        (url ?: video.id.takeIf { it.isNotBlank() }?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" })?.let { AsyncImage(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        val corner = Modifier.align(Alignment.TopStart).padding(s.badgeMargin)
        when {
            video.isLive -> PictureBadge("LIVE", com.greenaltambe.vela.ui.theme.ExtraColors.live, com.greenaltambe.vela.ui.theme.ExtraColors.onLive, corner)
            video.isShort -> PictureBadge("SHORT", c.primary, c.onPrimary, corner)
            video.isMembersOnly -> PictureBadge("MEMBERS ONLY", c.tertiary, c.onTertiary, corner.testTag("card.membersOnly"))
        }
        if (extras.downloaded) Box(Modifier.align(Alignment.TopEnd).padding(s.badgeMargin).clip(VelaTheme.styles.button.shape).background(ExtraColors.mediaScrim.copy(alpha = SCRIM)).padding(VelaTheme.spacing.xs).testTag("card.downloaded")) {
            Icon(AppIcons.downloaded, "Downloaded", Modifier.size(s.badgeIcon), tint = ExtraColors.onMedia)
        }
        val watched = extras.watched?.takeIf { it > 0f }?.coerceIn(0f, 1f)
        if (!video.isLive) formatDuration(video.durationSeconds)?.let {
            PictureBadge(it, ExtraColors.mediaScrim.copy(alpha = SCRIM), ExtraColors.onMedia, Modifier.align(Alignment.BottomEnd).padding(s.badgeMargin).padding(bottom = if (watched != null) s.progress else 0.dp))
        }
        if (watched != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(s.progress).background(ExtraColors.mediaScrim.copy(alpha = SCRIM))) {
            Box(Modifier.fillMaxWidth(watched).fillMaxHeight().background(Accent.seekBrush).testTag("card.watched").semantics { contentDescription = "${(watched * 100).toInt()}% watched" })
        }
    }
}

/** The video an item's menu is about: its picture, the whole title (this is where a long one is read in full) and the channel. With large text the words take the picture's room. */
@Composable
fun VelaVideoSubject(video: VideoSummary) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd), verticalAlignment = Alignment.CenterVertically) {
    if (!largeText) VelaThumbnail(video.copy(durationSeconds = null), video.thumbnailUrl, CardExtras(), Modifier.width(VelaTheme.styles.sheet.picture))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(video.title.colorEmoji(), style = MaterialTheme.typography.titleSmall)
        if (video.channelName.isNotBlank()) Text(video.channelName.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How dark the patch behind white text on a picture is: enough to read it on a white picture. */
internal const val SCRIM = 0.8f

@Composable
internal fun PictureBadge(text: String, color: Color, textColor: Color, modifier: Modifier) {
    // Grows with the text size only so far: at twice the size it would cover the picture it belongs to.
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, BADGE_SCALE))) {
        Text(
            text, modifier.clip(MaterialTheme.shapes.extraSmall).background(color).padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall, color = textColor, maxLines = 1, softWrap = false,
        )
    }
}

private const val BADGE_SCALE = 1.3f

@Composable
private fun shelfShort(): Dp = LocalCardSizing.current.shelfShort(LocalWindowSize.current == WindowSizeClass.COMPACT)

/** A Short in a shelf: a tall picture, cut a little at its top and bottom so that the shelf stays low, and its title under it. */
@Composable
fun VelaShortCard(video: VideoSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.video
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val lines = if (largeText) 2 else 1
    Column(modifier.bleed(s.pressPadding).clip(s.pressShape).clickable(role = Role.Button, onClick = onClick).padding(s.pressPadding), verticalArrangement = Arrangement.spacedBy(s.textGap)) {
        Box(Modifier.fillMaxWidth().aspectRatio(s.shortRatio).clip(s.shape).background(VelaTheme.surfaces.field)) {
            AsyncImage(video.thumbnailUrl ?: "https://i.ytimg.com/vi/${video.id}/hq720.jpg", null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(video.title.colorEmoji(), style = MaterialTheme.typography.titleSmall, maxLines = if (largeText) 3 else 2, overflow = TextOverflow.Ellipsis)
            if (video.channelName.isNotBlank()) Text(video.channelName.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = quiet, maxLines = lines, overflow = TextOverflow.Ellipsis)
            formatViews(video.viewCount)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet, maxLines = lines) }
        }
    }
}

/** The title over a part of a page, such as "Continue watching": a heading for screen readers, with an optional line under it and "See all" at the end. */
@Composable
fun VelaSectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onSeeAll: (() -> Unit)? = null, seeAllTag: String? = null) {
    val space = VelaTheme.spacing
    val room = if (onSeeAll != null) Modifier.heightIn(min = VelaTheme.styles.target) else Modifier.padding(top = space.sm, bottom = space.xs)
    Row(modifier.fillMaxWidth().then(room).testTag(ComponentIds.SECTION_HEADER), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title.colorEmoji(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (largeText) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
        // The words end at the page's margin; the round highlight reaches past it.
        if (onSeeAll != null) Row(
            Modifier.offset(x = space.smd).clip(VelaTheme.styles.button.shape).clickable(onClickLabel = "See all of $title", role = Role.Button, onClick = onSeeAll)
                .heightIn(min = VelaTheme.styles.target).padding(horizontal = space.smd).then(if (seeAllTag != null) Modifier.testTag(seeAllTag) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) { Text("See all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}

/** How wide a shelf's card is: a little less than the page on a phone, so the next one shows (a lone one takes it all), and a column of the page's grid elsewhere. */
@Composable
private fun shelfCard(page: Dp, alone: Boolean): Dp = if (LocalWindowSize.current == WindowSizeClass.COMPACT) (if (alone) page else page * SHELF_SHARE) else videoColumns(page).card

private const val SHELF_SHARE = 0.88f

/** A part of a page that scrolls sideways under its [title], through the page's margins, so it visibly goes on. [cardWidth] null: as wide as a video card. */
@Composable
fun <T> VelaShelf(
    title: String, items: List<T>, key: (T) -> Any, modifier: Modifier = Modifier, subtitle: String? = null, onSeeAll: (() -> Unit)? = null, tag: String = "shelf",
    cardWidth: Dp? = null, card: @Composable (T, Dp) -> Unit,
) = ShelfFrame(modifier.testTag(tag), { VelaSectionHeader(title, subtitle = subtitle, onSeeAll = onSeeAll, seeAllTag = "$tag.all") }) {
    val gutter = Spacing.gutter
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = cardWidth ?: shelfCard(maxWidth, items.size == 1)
        HScrollRow(Modifier.bleed(gutter).testTag("$tag.row"), Arrangement.spacedBy(VelaTheme.spacing.md), PaddingValues(horizontal = gutter), snap = cardWidth == null) {
            items(items, key = key) { card(it, width) }
        }
    }
}

/** The room around a shelf: more above it than between its title and its cards, so the title belongs to what is under it. */
@Composable
private fun ShelfFrame(modifier: Modifier, header: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(bottom = VelaTheme.spacing.sm)) { header(); content() }

/** A [VelaShelf] of videos. [left] is for started videos: what is left of one. */
@Composable
fun VelaVideoShelf(
    title: String, videos: List<VideoSummary>, onOpen: (VideoSummary) -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, onSeeAll: (() -> Unit)? = null,
    tag: String = "shelf", extras: (VideoSummary) -> CardExtras = { CardExtras() }, onChannel: ((VideoSummary) -> Unit)? = null, left: (VideoSummary) -> String? = { null },
    menu: (@Composable (VideoSummary) -> Unit)? = null,
) = VelaShelf(title, videos, { it.id }, modifier, subtitle, onSeeAll, tag) { v, width ->
    VelaVideoCard(v, { onOpen(v) }, Modifier.width(width).testTag("$tag.item"), extras(v), onChannel?.let { c -> { c(v) } }, left(v), menu?.let { m -> { m(v) } })
}

/** A [VelaShelf] of Shorts. */
@Composable
fun VelaShortsShelf(title: String, videos: List<VideoSummary>, onOpen: (VideoSummary) -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, onSeeAll: (() -> Unit)? = null, tag: String = "shelf") =
    VelaShelf(title, videos, { it.id }, modifier, subtitle, onSeeAll, tag, shelfShort()) { v, width -> VelaShortCard(v, { onOpen(v) }, Modifier.width(width).testTag("$tag.item")) }

/** Stands in for a [VelaVideoCard] (or, with [row], a [VelaVideoListItem]) while a list loads: the same shape and size, so nothing jumps when the video arrives. */
@Composable
fun VelaVideoSkeleton(modifier: Modifier = Modifier, row: Boolean = false) {
    val s = VelaTheme.styles.video
    val described = modifier.fillMaxWidth().testTag("skeleton").semantics { contentDescription = "Loading" }.padding(vertical = s.pressPadding)
    if (row && !s.large) Row(described, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd)) {
        Box(Modifier.rowPicture().aspectRatio(16f / 9f).clip(s.shape).shimmer())
        SkeletonText(Modifier.weight(1f).padding(end = VelaTheme.spacing.lg))
    } else Column(described, verticalArrangement = Arrangement.spacedBy(s.textGap)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(s.shape).shimmer())
        SkeletonText(Modifier.fillMaxWidth().padding(end = VelaTheme.spacing.lg))
    }
}

@Composable
private fun SkeletonText(modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
    val shape = MaterialTheme.shapes.extraSmall
    Box(Modifier.fillMaxWidth().height(14.dp).clip(shape).shimmer())
    Box(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(shape).shimmer())
}

/** A [VelaShelf] that is still loading. */
@Composable
fun VelaShelfSkeleton(modifier: Modifier = Modifier, shorts: Boolean = false) = ShelfFrame(modifier.testTag("carousel.skeleton"), {
    Box(Modifier.heightIn(min = VelaTheme.styles.target), contentAlignment = Alignment.CenterStart) { Box(Modifier.width(160.dp).height(16.dp).clip(MaterialTheme.shapes.extraSmall).shimmer()) }
}) {
    val gutter = Spacing.gutter
    val gap = VelaTheme.spacing.md
    val s = VelaTheme.styles.video
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = if (shorts) shelfShort() else shelfCard(maxWidth, false)
        val count = ((maxWidth + gutter) / (width + gap)).toInt() + 1
        Row(Modifier.bleed(gutter).clip(androidx.compose.ui.graphics.RectangleShape).layout { m, c ->
            // The last one runs past the edge, as the cards do.
            val p = m.measure(c.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
            layout(c.maxWidth, p.height) { p.place(gutter.roundToPx(), 0) }
        }, horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(count) {
                if (shorts) Column(Modifier.width(width).padding(vertical = s.pressPadding), verticalArrangement = Arrangement.spacedBy(s.textGap)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(s.shortRatio).clip(s.shape).shimmer()); SkeletonText(Modifier.fillMaxWidth())
                } else Column(Modifier.width(width).padding(vertical = s.pressPadding), verticalArrangement = Arrangement.spacedBy(s.textGap)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(s.shape).shimmer()); SkeletonText(Modifier.fillMaxWidth().padding(end = VelaTheme.spacing.lg))
                }
            }
        }
    }
}

/**
 * Eases the height of a block of a page that fills, empties or changes in place. At once when motion is reduced. The animation clips what it holds, so the
 * block is made as wide as the screen: a [VelaShelf] in it still runs to the edge.
 */
@Composable
fun Modifier.easeSize(): Modifier {
    val motion = LocalMotion.current
    val gutter = Spacing.gutter
    return if (motion.reduced) this else bleed(gutter).animateContentSize(VelaMotion.tween(motion)).padding(horizontal = gutter)
}
