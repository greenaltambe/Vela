package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.VideoChannel
import kotlinx.serialization.json.JsonElement

/**
 * The channels a video is by. A collaboration names them together ("A and B") and carries the list that YouTube opens on a click: one row for each channel,
 * the uploader first (checked against the uploader of seven collaborations, 2026-12-19).
 */
internal object VideoChannels {
    /** The fields of the watch page that are used: about 2 thousand characters for an ordinary video, instead of over 500 thousand (measured). */
    const val OWNER_MASK = "contents.twoColumnWatchNextResults.results.results.contents.videoSecondaryInfoRenderer.owner"

    /** The channels of a collaboration named anywhere under [node]; empty when there are not at least two. */
    fun collaboration(node: JsonElement?): List<VideoChannel> =
        node.findAll("showDialogCommand").asSequence().map { d -> d.findAll("listItemViewModel").mapNotNull(::row).distinctBy { it.id } }.firstOrNull { it.size > 1 }.orEmpty()

    /** What a listing said: the [collaboration], else the one channel it links to. Empty when it links to none, so that the menu knows to look it up. */
    fun listed(collaboration: List<VideoChannel>, id: String, name: String, avatarUrl: String? = null): List<VideoChannel> =
        collaboration.ifEmpty { if (id.startsWith("UC") && name.isNotBlank()) listOf(VideoChannel(id, name, avatarUrl)) else emptyList() }

    /** The channels on a watch page ([next]); empty when it names none. */
    fun ofWatchPage(next: JsonElement?): List<VideoChannel> {
        val owner = next.findAll("videoOwnerRenderer").firstOrNull() ?: return emptyList()
        collaboration(owner).takeIf { it.isNotEmpty() }?.let { return it }
        val title = owner["title"]
        val id = channelId(title) ?: return emptyList()
        return listOf(VideoChannel(id, title.text() ?: return emptyList(), owner["thumbnail"]["thumbnails"].array.lastOrNull()["url"].string.https(), owner["subscriberCountText"].text()))
    }

    private fun row(item: JsonElement): VideoChannel? {
        val name = item["title"]["content"].string?.takeIf { it.isNotBlank() } ?: return null
        val picture = item["leadingAccessory"].findAll("sources").firstOrNull().array.lastOrNull()["url"].string
        // "@handle • 10.4K subscribers", each part wrapped in marks for right-to-left text.
        val about = item["subtitle"]["content"].string?.filterNot { it in DIRECTION_MARKS }?.split('•')?.map { it.trim() }
        return VideoChannel(channelId(item) ?: return null, name, picture.https(), about?.firstOrNull { it.isNotEmpty() && !it.startsWith("@") })
    }

    private fun channelId(node: JsonElement?): String? = node.findAll("browseEndpoint").firstNotNullOfOrNull { e -> e["browseId"].string?.takeIf { it.startsWith("UC") } }
    private fun String?.https(): String? = this?.let { if (it.startsWith("//")) "https:$it" else it }

    private val DIRECTION_MARKS = setOf('\u200E', '\u200F', '\u2066', '\u2067', '\u2068', '\u2069')
}
