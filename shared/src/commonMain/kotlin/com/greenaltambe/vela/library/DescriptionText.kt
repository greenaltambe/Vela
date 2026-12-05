package com.greenaltambe.vela.library

/**
 * One run of a description, comment or post, as YouTube shows it (report 239 lists what YouTube's descriptions hold, measured on real videos).
 * Text may be bold, italic or struck through. A link is classified by where it goes: a moment of the video being watched ([Time]), another video,
 * a channel, a playlist, a hashtag, a social network's profile, or any other site ([Link]).
 */
sealed interface DescriptionPart {
    data class Text(val text: String, val bold: Boolean = false, val italic: Boolean = false, val strike: Boolean = false) : DescriptionPart
    /** A moment of the video being watched: seeks it. */
    data class Time(val text: String, val seconds: Long) : DescriptionPart
    /** Any other site: opens outside the app. */
    data class Link(val text: String, val url: String) : DescriptionPart
    /** A profile on a social network: YouTube's chip with the network's icon and the account. */
    data class SocialProfile(val network: Social, val handle: String, val url: String) : DescriptionPart
    /** A YouTube channel ("@handle" or its name). */
    data class Channel(val text: String, val url: String) : DescriptionPart
    /** Another video (its title when YouTube gave one), perhaps at a moment ([startSeconds]). */
    data class Video(val text: String, val url: String, val id: String, val startSeconds: Long?) : DescriptionPart
    data class Playlist(val text: String, val url: String) : DescriptionPart
    /** "#tag": [tag] without the "#". */
    data class Hashtag(val tag: String, val url: String) : DescriptionPart

    /** What the part shows, as plain text. */
    val shown: String get() = when (this) {
        is Text -> text; is Time -> text; is Link -> text; is SocialProfile -> handle; is Channel -> text; is Video -> text; is Playlist -> text; is Hashtag -> "#$tag"
    }
}

private val urlRegex = Regex("""https?://[^\s<>"')\]]+""")
/** "#tag" at the start or after a space or bracket: letters (any script), digits and "_", with at least one letter. */
private val hashtagRegex = Regex("""(?<![\p{L}\p{N}_&#/])#([\p{L}\p{N}_]*\p{L}[\p{L}\p{N}_]*)""")
/** "@handle" not inside an e-mail address: YouTube's handles are 3 to 30 of letters, digits, ".", "_" and "-". */
private val handleRegex = Regex("""(?<![\p{L}\p{N}._@/-])@([\p{L}\p{N}._-]{3,30})(?<![.])""")
private val tagRegex = Regex("""<(/?)([a-zA-Z]+)([^>]*)>""")
private val hrefRegex = Regex("""href\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)

/** Decodes the handful of entities descriptions use; anything else is left alone. */
internal fun decodeEntities(s: String): String = s
    .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
    .replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")

/**
 * Splits a description, comment or post into parts. [raw] is plain text (yt-dlp) or the light HTML NewPipe makes of YouTube's own data
 * (`<a href>`, `<b>`, `<i>`, `<s>`, `<br>`).
 * - [videoId]: the video on screen. A link to it (also YouTube's "0:00", which comes without a time) seeks it; a link to any other video opens that
 *   video, even with a time (YouTube's video chips carry `t=0`).
 * - [seekable]: false where there is no player (a community post, a channel's About): a bare "1:23" stays text.
 * Plain text is searched for links, timestamps, "#hashtags" and "@handles".
 */
fun parseDescription(raw: String, videoId: String? = null, seekable: Boolean = true): List<DescriptionPart> {
    val out = mutableListOf<DescriptionPart>()
    var bold = 0; var italic = 0; var strike = 0
    val text = StringBuilder()
    fun flush() {
        if (text.isEmpty()) return
        parsePlain(decodeEntities(text.toString()), bold > 0, italic > 0, strike > 0, videoId, seekable).forEach { out += it }
        text.clear()
    }
    var i = 0
    val s = raw.replace("\r", "")
    while (i < s.length) {
        val m = tagRegex.matchAt(s, i)
        if (m == null) { text.append(s[i]); i++; continue }
        val closing = m.groupValues[1] == "/"
        when (m.groupValues[2].lowercase()) {
            "br" -> text.append('\n')
            "p" -> if (closing) text.append('\n')
            "b", "strong" -> { flush(); bold += if (closing) -1 else 1 }
            "i", "em" -> { flush(); italic += if (closing) -1 else 1 }
            "s", "strike", "del" -> { flush(); strike += if (closing) -1 else 1 }
            "a" -> if (!closing) {
                val end = s.indexOf("</a>", m.range.last + 1, ignoreCase = true)
                if (end >= 0) {
                    flush()
                    val href = resolveHref(decodeEntities(hrefRegex.find(m.groupValues[3])?.groupValues?.get(1).orEmpty()))
                    val label = decodeEntities(s.substring(m.range.last + 1, end).replace(Regex("<[^>]*>"), "")).replace(' ', ' ').trim()
                    out += if (href.isBlank()) DescriptionPart.Text(label, bold > 0, italic > 0, strike > 0) else classify(href, label, videoId, seekable)
                    i = end + 4
                    continue
                }
            }
            else -> {}
        }
        bold = bold.coerceAtLeast(0); italic = italic.coerceAtLeast(0); strike = strike.coerceAtLeast(0)
        i = m.range.last + 1
    }
    flush()
    return merge(out)
}

/** Neighbouring plain texts of the same style become one. */
private fun merge(parts: List<DescriptionPart>): List<DescriptionPart> {
    val out = mutableListOf<DescriptionPart>()
    for (p in parts) {
        val last = out.lastOrNull()
        if (p is DescriptionPart.Text && last is DescriptionPart.Text && p.copy(text = "") == last.copy(text = "")) out[out.lastIndex] = last.copy(text = last.text + p.text)
        else if (!(p is DescriptionPart.Text && p.text.isEmpty())) out += p
    }
    return out
}

/** What a link to [href] showing [label] is (see [parseDescription]). */
internal fun classify(href: String, label: String, videoId: String?, seekable: Boolean): DescriptionPart {
    when (val yt = YoutubeLinks.parse(href)) {
        is YoutubeLink.Video -> {
            val here = seekable && (yt.id == videoId || (videoId == null && yt.startSeconds != null && isTimestampLabel(label)))
            return if (here) DescriptionPart.Time(label.ifBlank { formatTimestamp(yt.startSeconds ?: 0) }, yt.startSeconds ?: 0)
            else DescriptionPart.Video(if (label.isBlank() || label == href) linkLabel("", href) else label, href, yt.id, yt.startSeconds)
        }
        is YoutubeLink.Channel, is YoutubeLink.NamedChannel -> return DescriptionPart.Channel(if (label.isBlank() || label.startsWith("http")) linkLabel("", href) else label, href)
        is YoutubeLink.Playlist -> return DescriptionPart.Playlist(if (label.isBlank() || label.startsWith("http")) "Playlist" else label, href)
        is YoutubeLink.Hashtag -> return DescriptionPart.Hashtag(yt.tag, href)
        null -> {}
    }
    socialOf(href)?.takeIf { it != Social.YOUTUBE }?.let { return DescriptionPart.SocialProfile(it, socialHandle(label, href), href) }
    return DescriptionPart.Link(linkLabel(label, href), href)
}

private fun isTimestampLabel(label: String) = findTimestamps(label).singleOrNull()?.let { it.start == 0 && it.endExclusive == label.length } == true

/** A `youtube.com/redirect?q=` address is the address in its `q`; anything else is as given. */
internal fun resolveHref(href: String): String {
    if ("youtube.com/redirect" !in href) return href
    val q = Regex("""[?&]q=([^&]+)""").find(href)?.groupValues?.get(1) ?: return href
    return percentDecode(q).takeIf { it.startsWith("http") } ?: href
}

private fun percentDecode(s: String): String {
    val out = StringBuilder(); val bytes = ArrayList<Byte>()
    fun flush() { if (bytes.isNotEmpty()) { out.append(bytes.toByteArray().decodeToString()); bytes.clear() } }
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '%' && i + 2 < s.length + 0 && s.substring(i + 1, i + 3).toIntOrNull(16) != null) { bytes += s.substring(i + 1, i + 3).toInt(16).toByte(); i += 3 }
        else { flush(); out.append(if (c == '+') ' ' else c); i++ }
    }
    flush()
    return out.toString()
}

/** What a link shows: its label as YouTube wrote it (also when cut with "..."), or for a bare address the address without "https://www.", shortened. */
internal fun linkLabel(label: String, href: String): String {
    if (label.isNotBlank() && label != href) return label
    val bare = href.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    return if (bare.length > 48) bare.take(47) + "…" else bare
}

private fun parsePlain(text: String, bold: Boolean, italic: Boolean, strike: Boolean, videoId: String?, seekable: Boolean): List<DescriptionPart> {
    val marks = mutableListOf<Triple<Int, Int, DescriptionPart>>()
    fun free(a: Int, b: Int) = marks.none { a < it.second && it.first < b }
    urlRegex.findAll(text).forEach { m ->
        val trimmed = m.value.trimEnd('.', ',', ';', ':', '!', '?')
        // A bare address shows as typed, as on YouTube.
        val part = classify(trimmed, trimmed, videoId, seekable).let { if (it is DescriptionPart.Link) it.copy(text = trimmed) else it }
        marks += Triple(m.range.first, m.range.first + trimmed.length, part)
    }
    // A timestamp, hashtag or handle inside an address (a ?t=1:23 query, say) belongs to the address.
    if (seekable) findTimestamps(text).forEach { t ->
        if (free(t.start, t.endExclusive)) marks += Triple(t.start, t.endExclusive, DescriptionPart.Time(text.substring(t.start, t.endExclusive), t.seconds))
    }
    hashtagRegex.findAll(text).forEach { m ->
        if (free(m.range.first, m.range.last + 1)) marks += Triple(m.range.first, m.range.last + 1, DescriptionPart.Hashtag(m.groupValues[1], "https://www.youtube.com/hashtag/${m.groupValues[1].lowercase()}"))
    }
    handleRegex.findAll(text).forEach { m ->
        if (free(m.range.first, m.range.last + 1)) marks += Triple(m.range.first, m.range.last + 1, DescriptionPart.Channel(m.value, "https://www.youtube.com/@${m.groupValues[1]}"))
    }
    val parts = mutableListOf<DescriptionPart>()
    var cursor = 0
    for ((start, end, part) in marks.sortedBy { it.first }) {
        if (start < cursor) continue
        if (start > cursor) parts += DescriptionPart.Text(text.substring(cursor, start), bold, italic, strike)
        parts += part
        cursor = end
    }
    if (cursor < text.length) parts += DescriptionPart.Text(text.substring(cursor), bold, italic, strike)
    return parts
}
