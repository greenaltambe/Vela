package com.greenaltambe.vela.ui.screens

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.greenaltambe.vela.library.DescriptionPart
import com.greenaltambe.vela.library.Social
import com.greenaltambe.vela.library.parseDescription
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.theme.SocialBadge

/**
 * How links look in text from YouTube, as YouTube draws them: links, timestamps and hashtags in YouTube's blue (#3EA6FF on dark, #065FD4 on light),
 * not underlined; chips (a video, a channel, a social profile) on a quiet rounded background.
 */
class LinkLook(val link: Color, val chip: Color, val chipText: Color)

@Composable
fun rememberLinkLook(): LinkLook {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    return remember(dark, scheme.onSurface) {
        LinkLook(if (dark) com.greenaltambe.vela.ui.theme.YoutubeLinkColors.onDark else com.greenaltambe.vela.ui.theme.YoutubeLinkColors.onLight, scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.05f), scheme.onSurface)
    }
}

/** Text with its links, the icons of its chips, and where the chips are (their rounded backgrounds are drawn by [LinkedText]). */
class RichText(val text: AnnotatedString, val inline: Map<String, InlineTextContent>, val chips: List<IntRange>)

/**
 * A description, comment or post as text with working parts (see [parseDescription] for [videoId] and [seekable]). A timestamp calls [onSeek];
 * every other link is opened through the `LocalUriHandler` (inside [InAppLinks] a YouTube one opens in Vela, a hashtag as a search). [chips]: draw
 * videos, channels and social profiles as YouTube's description chips (descriptions); off, they are blue links (comments and posts, as on YouTube).
 */
fun richText(raw: String, look: LinkLook, videoId: String?, onSeek: (Long) -> Unit, seekable: Boolean = true, chips: Boolean = true): RichText {
    val inline = LinkedHashMap<String, InlineTextContent>()
    val chipRanges = mutableListOf<IntRange>()
    val link = TextLinkStyles(SpanStyle(color = look.link))
    val chip = TextLinkStyles(SpanStyle(color = look.chipText))
    val text = buildAnnotatedString {
        fun chip(url: String, icon: Social, sign: String, label: String) {
            val start = length
            withLink(LinkAnnotation.Url(url, chip)) {
                val id = "icon.${icon.name}"
                inline.getOrPut(id) { InlineTextContent(Placeholder(1.15.em, 1.15.em, PlaceholderVerticalAlign.Center)) { SocialBadge(icon) } }
                // One character for the icon: Compose Desktop's layout counts a placeholder as one character whatever its alternate text, so a longer one
                // ("Instagram") shifted every chip drawn after it (measured, report 239).
                append(" "); appendInlineContent(id, "\uFFFC"); append(" $sign ${label.replace(' ', ' ')} ")
            }
            chipRanges += start until length
        }
        parseDescription(raw, videoId, seekable).forEach { part ->
            when (part) {
                is DescriptionPart.Text -> withStyle(SpanStyle(
                    fontWeight = if (part.bold) FontWeight.Bold else null, fontStyle = if (part.italic) FontStyle.Italic else null,
                    textDecoration = if (part.strike) TextDecoration.LineThrough else null,
                )) { append(part.text) }
                is DescriptionPart.Time -> withLink(LinkAnnotation.Clickable("t=${part.seconds}", link) { onSeek(part.seconds) }) { append(part.text) }
                is DescriptionPart.Link -> withLink(LinkAnnotation.Url(part.url, link)) { append(part.text) }
                is DescriptionPart.Hashtag -> withLink(LinkAnnotation.Url(part.url, link)) { append("#${part.tag}") }
                is DescriptionPart.SocialProfile ->
                    if (chips) chip(part.url, part.network, "/", part.handle) else withLink(LinkAnnotation.Url(part.url, link)) { append("${part.network.label}: ${part.handle}") }
                is DescriptionPart.Channel -> if (chips) chip(part.url, Social.YOUTUBE, "/", part.text) else withLink(LinkAnnotation.Url(part.url, link)) { append(part.text) }
                is DescriptionPart.Video -> if (chips) chip(part.url, Social.YOUTUBE, "•", part.text) else withLink(LinkAnnotation.Url(part.url, link)) { append(part.text) }
                is DescriptionPart.Playlist -> if (chips) chip(part.url, Social.YOUTUBE, "•", part.text) else withLink(LinkAnnotation.Url(part.url, link)) { append(part.text) }
            }
        }
    }
    return RichText(text.colorEmoji(), inline, chipRanges)
}

/** [content] as `Text`, with its chips' rounded backgrounds (one per line a chip spans). */
@Composable
fun LinkedText(
    content: RichText, look: LinkLook, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    var layout by remember(content) { mutableStateOf<TextLayoutResult?>(null) }
    val chipModifier = if (content.chips.isEmpty()) Modifier else Modifier.drawBehind {
        val l = layout ?: return@drawBehind
        val visible = l.lineCount
        for (range in content.chips) {
            if (range.first >= l.layoutInput.text.length) continue
            val first = l.getLineForOffset(range.first); val last = l.getLineForOffset(range.last)
            for (line in first..last) {
                if (line >= visible) break
                val left = if (line == first) l.getHorizontalPosition(range.first, true) else l.getLineLeft(line)
                val right = if (line == last) l.getHorizontalPosition(range.last + 1, true) else l.getLineRight(line)
                val top = l.getLineTop(line); val bottom = l.getLineBottom(line)
                // A gap between chips on consecutive lines.
                val pad = (bottom - top) * 0.07f
                drawRoundRect(look.chip, Offset(minOf(left, right), top + pad), Size(kotlin.math.abs(right - left), bottom - top - 2 * pad), CornerRadius((bottom - top) / 2))
            }
        }
    }
    Text(
        content.text, modifier.then(chipModifier), inlineContent = content.inline, style = style, maxLines = maxLines, overflow = overflow,
        onTextLayout = { layout = it; onTextLayout(it) },
    )
}
