package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.extractor.VideoChannel
import com.greenaltambe.vela.extractor.plainDescription
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.designsystem.MenuSlot
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaActionBar
import com.greenaltambe.vela.ui.designsystem.VelaActionTiles
import com.greenaltambe.vela.ui.designsystem.VelaAvatars
import com.greenaltambe.vela.ui.designsystem.VelaLink
import com.greenaltambe.vela.ui.designsystem.VelaLinkCard
import com.greenaltambe.vela.ui.designsystem.VelaSmallSwitch
import com.greenaltambe.vela.ui.designsystem.largeText
import com.greenaltambe.vela.ui.look.shimmer
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme

/** The title of the video with its numbers under it. All of it opens the description; [menu] is at its end. With [oneLine] a long title is cut, where height is dear. */
@Composable
fun VideoTitle(title: String, meta: String, loading: Boolean, onAbout: () -> Unit, modifier: Modifier = Modifier, oneLine: Boolean = false, menu: @Composable () -> Unit) {
    val s = VelaTheme.styles.video
    Row(modifier.fillMaxWidth()) {
        // The highlight reaches a little past the words, which stay in line with the page.
        Column(
            Modifier.weight(1f).bleedClick(s.pressPadding, onAbout).testTag("video.titleBlock"), verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs),
        ) {
            val type = MaterialTheme.typography
            if (title.isBlank() && loading) ShapeLine(0.9f, TITLE_LINE) else Text(
                title.colorEmoji(), Modifier.testTag("video.title").semantics { heading() }, style = if (oneLine) type.titleMediumEmphasized else type.titleLargeEmphasized,
                maxLines = if (oneLine) 1 else if (largeText) 3 else 2, overflow = TextOverflow.Ellipsis,
            )
            if (meta.isBlank() && loading) ShapeLine(0.45f, TEXT_LINE)
            else Text(withMore(meta), Modifier.testTag("video.descriptionMore"), style = type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        MenuSlot(menu)
    }
}

/** [text] with "... more" after it, in the text's full colour. */
@Composable
private fun withMore(text: String) = buildAnnotatedString {
    append(text)
    withStyle(SpanStyle(MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)) { append(if (text.isEmpty()) "... more" else " ...\u00A0more") }
}

/** A grey shape where a line of text will be. */
@Composable
private fun ShapeLine(share: Float, height: Dp) = Box(Modifier.fillMaxWidth(share).height(height).clip(MaterialTheme.shapes.extraSmall).shimmer())

private val TITLE_LINE = 20.dp
private val TEXT_LINE = 12.dp

/**
 * Who the video is by, with the control that stands at the end of the line. [tight] is its narrower form, for a long name; with large text the control has a line of its
 * own. A collaboration names its first two channels, or the first and how many more, and shows two pictures.
 */
@Composable
fun VideoChannel(channels: List<VideoChannel>, onOpen: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = true, control: @Composable (Modifier, Boolean) -> Unit) {
    val large = largeText && wide
    val row = @Composable { m: Modifier, end: Boolean ->
        ChannelRow(
            channelNames(channels), if (channels.size > 1) "${channels.size} channels" else channels.firstOrNull()?.subscribersText,
            avatar = { VelaAvatars(channels.map { it.name to it.avatarUrl }, VelaTheme.styles.videoPage.avatar) },
            actions = { tight -> if (end) control(Modifier, tight) }, probe = { if (end) SubscribePill(true, {}, bell = AppIcons.notifications) }, onOpen = onOpen, modifier = m, wide = wide,
        )
    }
    if (!large) { row(modifier.then(if (wide) Modifier.fillMaxWidth() else Modifier), true); return }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
        row(Modifier.fillMaxWidth(), false)
        control(Modifier.fillMaxWidth(), false)
    }
}

internal fun channelNames(channels: List<VideoChannel>): String = when (channels.size) {
    0 -> ""
    1 -> channels[0].name
    2 -> "${channels[0].name} and ${channels[1].name}"
    else -> "${channels[0].name} and ${channels.size - 1} more"
}

/** What the viewer can do with the video. The counts of likes and dislikes are Return YouTube Dislike's; without them the words stand there. */
class VideoActions(val like: VelaAction, val dislike: VelaAction, val save: VelaAction, val share: VelaAction, val download: VelaAction?) {
    val all get() = listOfNotNull(like, dislike, save, share, download)
}

@Composable
fun VideoTiles(actions: VideoActions, modifier: Modifier = Modifier) = VelaActionTiles(actions.all, modifier.fillMaxWidth().testTag("video.actions"))

/** On a wide window the channel and the buttons share a line, or take two where the picture's column is narrow. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoActionLine(actions: VideoActions, channels: List<VideoChannel>, onOpen: () -> Unit, modifier: Modifier = Modifier, menu: @Composable () -> Unit, control: @Composable (Modifier, Boolean) -> Unit) {
    val gap = VelaTheme.spacing.sm
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(gap), itemVerticalAlignment = Alignment.CenterVertically) {
        VideoChannel(channels, onOpen, Modifier.padding(end = gap), wide = false, control = control)
        VelaActionBar(listOf(actions.like, actions.dislike), listOfNotNull(actions.download), listOf(actions.save, actions.share), Modifier.testTag("video.actions"), last = menu)
    }
}

/** The title on a wide window, which opens the description under it. */
@Composable
fun WideTitle(title: String, onAbout: () -> Unit, modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().bleedClick(VelaTheme.styles.video.pressPadding, onAbout).testTag("video.titleBlock")) {
    Text(
        title.colorEmoji(), Modifier.testTag("video.title").semantics { heading() },
        style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

/** A highlight that reaches [by] past the content on every side without taking the room. */
@Composable
private fun Modifier.bleedClick(by: Dp, onClick: () -> Unit): Modifier = layout { measurable, constraints ->
    val e = by.roundToPx()
    val width = constraints.maxWidth + 2 * e
    val p = measurable.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = 0))
    layout(constraints.maxWidth, (p.height - 2 * e).coerceAtLeast(0)) { p.place(-e, -e) }
}.clip(VelaTheme.styles.video.pressShape).clickable(role = Role.Button, onClickLabel = "Show the description", onClick = onClick).padding(by)

/** The description on a wide window: its beginning on a card that opens where it stands, with the tags and the transcript under it. */
@Composable
fun VideoDescriptionCard(about: VideoAbout, actions: AboutActions, meta: String, loading: Boolean, open: Boolean, onOpen: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val space = VelaTheme.spacing
    val toggle = Modifier.clickable(role = Role.Button, onClickLabel = if (open) "Show less" else "Show more") { onOpen(!open) }
    Column(
        modifier.fillMaxWidth().clip(VelaTheme.styles.card.shape).background(VelaTheme.surfaces.sheetGroup).then(if (open) Modifier else toggle).padding(horizontal = space.md, vertical = space.smd).testTag("video.descriptionCard"),
        verticalArrangement = Arrangement.spacedBy(space.xs),
    ) {
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.titleSmall)
        if (!open) {
            val start = remember(about.description) { beginning(plainDescription(about.description)).replace(Regex("\\s*\\n\\s*"), " ") }
            if (start.isEmpty() && loading) { ShapeLine(0.9f, TEXT_LINE); ShapeLine(0.6f, TEXT_LINE) }
            else Text(withMore(cut(start, BEGINNING)), Modifier.testTag("video.descriptionMore"), style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(space.smd)) {
            DescriptionText(about, actions)
            CopyDescription(about.description)
            VideoTags(about.tags, actions.onTag)
            actions.onTranscript?.let { VelaLinkCard(listOf(VelaLink("Transcript", AppIcons.captions, supporting = "Read along, or click a line to go there", tag = "video.transcriptCard", onClick = it)), outlined = true) }
            Text("Show less", Modifier.clip(MaterialTheme.shapes.extraSmall).then(toggle).padding(vertical = space.xs).testTag("video.descriptionLess"), style = MaterialTheme.typography.titleSmall)
        }
    }
}

private const val BEGINNING = 170

/** A description up to its list of chapters, which the page shows elsewhere; all of it when it starts with them. */
private fun beginning(text: String): String {
    val lines = text.trim().lines()
    val chapters = lines.indexOfFirst { Regex("^\\W*\\d{1,2}:\\d{2}").containsMatchIn(it) }
    return (if (chapters > 0) lines.take(chapters) else lines).joinToString("\n").trim()
}

/** At most [length] characters of [text], ending with a whole word. */
internal fun cut(text: String, length: Int): String = if (text.length <= length) text else text.take(length).let { it.substringBeforeLast(' ', it) }.trimEnd(',', '.', ';', ':', ' ')

/** The heading of the videos that come next, with the switch that plays them by themselves. [named] false leaves the heading out, where the panel's switch says it. */
@Composable
fun UpNextHeader(autoplay: Boolean, onAutoplay: (Boolean) -> Unit, modifier: Modifier = Modifier, named: Boolean = true) {
    val type = MaterialTheme.typography
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(modifier.fillMaxWidth().heightIn(min = VelaTheme.styles.target), verticalAlignment = Alignment.CenterVertically) {
        if (named) Text("Up next", Modifier.weight(1f).semantics { heading() }, style = type.titleMediumEmphasized)
        Row(
            // The words can be pressed too, and the knob alone shows it.
            (if (named) Modifier else Modifier.weight(1f)).toggleable(autoplay, source, indication = null, role = Role.Switch, onValueChange = onAutoplay).heightIn(min = VelaTheme.styles.target).testTag("video.upnext.autoplay"),
            horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (named) Text("Autoplay", style = type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Text("Play the next video by itself", Modifier.weight(1f), style = type.titleSmall)
            VelaSmallSwitch(autoplay, source = source)
        }
    }
}

/** The heading of the queue with its size, and what can be done with all of it. */
@Composable
fun QueueHeader(count: Int, onShuffle: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val kind = com.greenaltambe.vela.ui.designsystem.ButtonKind.TEXT
    Row(modifier.fillMaxWidth().heightIn(min = VelaTheme.styles.target), verticalAlignment = Alignment.CenterVertically) {
        Text("Your queue, $count", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMediumEmphasized)
        if (count > 1) com.greenaltambe.vela.ui.designsystem.VelaIconButton(AppIcons.shuffle, "Shuffle the queue", onShuffle, Modifier.testTag("queue.shuffle"))
        com.greenaltambe.vela.ui.designsystem.VelaButton("Clear", onClear, Modifier.testTag("queue.clear"), kind = kind)
    }
}
