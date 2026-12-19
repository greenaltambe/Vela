@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.designsystem.VelaAvatar
import com.greenaltambe.vela.extractor.VideoChannel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.extractor.CaptionTrack
import com.greenaltambe.vela.library.Cue
import com.greenaltambe.vela.library.Vtt
import com.greenaltambe.vela.library.formatTimestamp
import com.greenaltambe.vela.ui.components.LoadingSpinner
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.formatCount
import com.greenaltambe.vela.ui.designsystem.PanelPage
import com.greenaltambe.vela.ui.designsystem.PanelPart
import com.greenaltambe.vela.ui.designsystem.VelaChip
import com.greenaltambe.vela.ui.designsystem.VelaLink
import com.greenaltambe.vela.ui.designsystem.VelaLinkCard
import com.greenaltambe.vela.ui.designsystem.VelaPanel
import com.greenaltambe.vela.ui.platform.LocalTextFetcher
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.time.Instant

/**
 * Everything about a video: its title, its numbers, the description with links and times that work, then what opens from here (the transcript, the channel) and the
 * uploader's tags. [extra] stands above it all, for buttons that the page around it has no room for.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutPart(about: VideoAbout, actions: AboutActions, padding: PaddingValues, modifier: Modifier = Modifier, extra: (@Composable () -> Unit)? = null) {
    val space = VelaTheme.spacing
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).testTag("video.descriptionSheet"), verticalArrangement = Arrangement.spacedBy(space.smd)) {
        extra?.invoke()
        Text(about.title.colorEmoji(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLargeEmphasized)
        VideoNumbers(about)
        DescriptionText(about, actions)
        VelaLinkCard(listOfNotNull(
            actions.onTranscript?.let { VelaLink("Transcript", AppIcons.captions, supporting = "Read along, or tap a line to go there", tag = "video.transcriptCard", onClick = it) },
        ) + about.channels.map { c -> VelaLink(c.name, supporting = c.subscribersText ?: "Open the channel", avatar = VelaAvatar(c.avatarUrl), tag = "video.channelCard") { actions.onChannel(c) } })
        VideoTags(about.tags, actions.onTag)
    }
}

/** What [AboutPart] shows. The description is the raw one, which keeps the address behind each link. */
@Immutable
class VideoAbout(
    val id: String, val title: String, val description: String, /** Who it is by: several for a collaboration. */ val channels: List<VideoChannel>, val views: Long? = null, val likes: Long? = null, val uploadedAt: Instant? = null,
    val tags: List<String> = emptyList(),
)

/** [onLink] opens an address inside the app and says whether it could; the system gets the others. [onTranscript] is null without captions. */
@Stable
class AboutActions(val onSeek: (Long) -> Unit, val onLink: (String) -> Boolean, val onChannel: (VideoChannel) -> Unit, val onTag: (String) -> Unit, val onTranscript: (() -> Unit)? = null)

@Composable
private fun VideoNumbers(about: VideoAbout) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val numbers = listOfNotNull(
        about.views?.let { Triple(formatCount(it).orEmpty(), if (it == 1L) "view" else "views", "${groupedCount(it)} views") },
        about.likes?.let { Triple(formatCount(it).orEmpty(), if (it == 1L) "like" else "likes", "${groupedCount(it)} likes") },
        about.uploadedAt?.let { at -> publishedParts(at).let { (day, year) -> Triple(day, year, "Published $day $year") } },
    )
    if (numbers.isEmpty()) return
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
        numbers.forEach { (value, name, spoken) ->
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(VelaTheme.styles.card.shape).background(VelaTheme.surfaces.sheetGroup).clearAndSetSemantics { contentDescription = spoken }.padding(vertical = VelaTheme.spacing.sm, horizontal = VelaTheme.spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(value, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                Text(name, style = MaterialTheme.typography.bodySmall, color = quiet)
            }
        }
    }
}

/** The description in full. Links to this video's own times seek it; other videos, channels and social profiles are YouTube's chips. A part of it can be selected to copy. */
@Composable
internal fun DescriptionText(about: VideoAbout, actions: AboutActions, modifier: Modifier = Modifier) {
    if (about.description.isBlank()) return
    val outside = androidx.compose.ui.platform.LocalUriHandler.current
    val links = remember(actions, outside) { object : androidx.compose.ui.platform.UriHandler { override fun openUri(uri: String) { if (!actions.onLink(uri)) runCatching { outside.openUri(uri) } } } }
    val look = rememberLinkLook()
    val content = remember(about.description, look, about.id) { richText(about.description, look, about.id, onSeek = { actions.onSeek(it * 1000) }) }
    androidx.compose.foundation.text.selection.SelectionContainer(modifier) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides links) {
            LinkedText(content, look, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("video.description"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VideoTags(tags: List<String>, onTag: (String) -> Unit, modifier: Modifier = Modifier) {
    if (tags.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.sm)) {
        tags.forEach { tag -> VelaChip("#${tag.removePrefix("#")}", false, { onTag(tag) }, Modifier.testTag("video.tag")) }
    }
}

/** The description on its own, as a panel under the picture (the Shorts player). */
@Composable
fun DescriptionPanel(about: VideoAbout, actions: AboutActions, captions: List<CaptionTrack>, positionMs: Long, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var transcript by remember(about.id) { mutableStateOf(false) }
    val here = remember(actions, captions) { AboutActions(actions.onSeek, { l -> actions.onLink(l).also { if (it) onDismiss() } }, { actions.onChannel(it); onDismiss() }, { actions.onTag(it); onDismiss() }, if (captions.isEmpty()) null else ({ transcript = true })) }
    com.greenaltambe.vela.ui.platform.PlatformBackHandler(transcript) { transcript = false }
    VelaPanel(listOf(PanelPart("about", "About")), "about", {}, modifier, onClose = onDismiss, page = if (transcript) PanelPage("Transcript") { transcript = false } else null, tag = "about") { _, page, padding ->
        if (page != null) TranscriptPart(captions, positionMs, actions.onSeek, padding) else AboutPart(about, here, padding)
    }
}

/** The captions as a list of lines with their times: the line being spoken is marked and followed, a tap jumps there. */
@Composable
fun TranscriptPart(captions: List<CaptionTrack>, positionMs: Long, onSeek: (Long) -> Unit, padding: PaddingValues, modifier: Modifier = Modifier) {
    val fetch = LocalTextFetcher.current
    // English first (hand-made before auto-generated), then any hand-made track, then whatever there is.
    var chosen by remember(captions) {
        mutableStateOf(
            captions.firstOrNull { it.languageCode.startsWith("en") && !it.autoGenerated } ?: captions.firstOrNull { it.languageCode.startsWith("en") }
                ?: captions.firstOrNull { !it.autoGenerated } ?: captions.firstOrNull(),
        )
    }
    // null while loading; empty when the track could not be read.
    val cues by produceState<List<Cue>?>(null, chosen, fetch) {
        value = null
        // Auto-generated captions repeat each line as the next one scrolls in: keep the first of any run of identical lines.
        value = chosen?.let { c -> fetch?.invoke(c.url) }?.let { Vtt.parse(it) }.orEmpty().let(::dedupeCues)
    }
    val lines = cues
    val listState = rememberLazyListState()
    val current = lines?.indexOfLast { it.startMs <= positionMs }?.takeIf { it >= 0 }
    LaunchedEffect(current) { if (current != null) runCatching { listState.animateScrollToItem((current - 2).coerceAtLeast(0)) } }
    val space = VelaTheme.spacing
    val side = padding.calculateStartPadding(androidx.compose.ui.platform.LocalLayoutDirection.current)
    Column(modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (captions.size > 1) com.greenaltambe.vela.ui.components.HScrollableRow(Modifier.padding(horizontal = side), horizontalArrangement = Arrangement.spacedBy(space.sm)) {
            captions.forEach { c -> VelaChip(c.label, c == chosen, { chosen = c }) }
        }
        when {
            lines == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingSpinner(color = MaterialTheme.colorScheme.primary) }
            lines.isEmpty() -> Text("This transcript could not be loaded.", Modifier.padding(horizontal = side, vertical = space.sm), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = (side - space.sm).coerceAtLeast(0.dp), end = (side - space.sm).coerceAtLeast(0.dp), top = space.xs, bottom = padding.calculateBottomPadding())) {
                itemsIndexed(lines, key = { i, c -> "${c.startMs}-$i" }) { i, cue ->
                    val now = i == current
                    Row(
                        Modifier.fillMaxWidth().clip(VelaTheme.styles.video.shape).background(if (now) VelaTheme.surfaces.sheetGroup else androidx.compose.ui.graphics.Color.Transparent).semantics { selected = now }
                            .clickable { onSeek(cue.startMs) }.heightIn(min = VelaTheme.styles.target).padding(horizontal = space.sm, vertical = space.sm).testTag("video.transcriptLine"),
                        horizontalArrangement = Arrangement.spacedBy(space.smd),
                    ) {
                        Text(formatTimestamp(cue.startMs / 1000), style = MaterialTheme.typography.bodyMedium, color = com.greenaltambe.vela.ui.theme.Accent.link)
                        Text(cue.text, style = if (now) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "Oct 30" over "2026": the two lines of the published card (UTC date). */
fun publishedParts(at: Instant): Pair<String, String> {
    // Days since 1970-01-01 to a civil date (Howard Hinnant's algorithm), so no date library is needed.
    val z = at.epochSeconds.floorDiv(86_400L) + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    val year = yoe + era * 400 + if (month <= 2) 1 else 0
    return "${MONTHS[(month - 1).toInt()]} $day" to year.toString()
}

/** 340925 -> "340,925". */
fun groupedCount(n: Long): String = n.toString().reversed().chunked(3).joinToString(",").reversed()

/** Auto-generated captions repeat each line as the next one scrolls in: keeps the first of any run of identical lines. */
fun dedupeCues(cues: List<Cue>): List<Cue> = cues.filterIndexed { i, c -> i == 0 || c.text.trim() != cues[i - 1].text.trim() }
