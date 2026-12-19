package com.greenaltambe.vela.library

/** What a YouTube address points at, for opening it in the app (Android "open with", the desktop command line, a shared link). */
sealed interface YoutubeLink {
    data class Video(val id: String, val startSeconds: Long? = null, val isShort: Boolean = false) : YoutubeLink
    data class Playlist(val id: String) : YoutubeLink
    data class Channel(val id: String) : YoutubeLink
    /** A channel named instead of numbered (`/@handle`, `/c/name`, `/user/name`, the old `/name`): [path] is what follows youtube.com, with its slash. */
    data class NamedChannel(val path: String, val url: String) : YoutubeLink
    /** `youtube.com/hashtag/tag`: [tag] without the "#". */
    data class Hashtag(val tag: String) : YoutubeLink
}

object YoutubeLinks {
    private val hosts = setOf("youtube.com", "youtu.be", "youtube-nocookie.com")
    private val videoId = Regex("[A-Za-z0-9_-]{11}")
    private val channelId = Regex("UC[A-Za-z0-9_-]{22}")
    private val playlistId = Regex("[A-Za-z0-9_-]{10,64}")
    /** A name or handle as it stands in an address: letters of any script, digits, `. _ -`, or percent escapes. */
    private val channelName = Regex("""[\p{L}\p{N}._%-]{1,100}""")
    /** First path segments that are YouTube's own pages, so never an old-style channel name. */
    private val ownPages = setOf(
        "about", "account", "ads", "attribution_link", "channel_switcher", "clip", "creators", "feed", "gaming", "hashtag", "howyoutubeworks", "intl", "jobs", "kids",
        "logout", "music", "new", "oops", "playlist", "post", "premium", "redirect", "results", "signin", "source", "studio", "subscription_center", "supported_browsers",
        "t", "trending", "tv", "upload", "user", "c", "channel", "watch", "shorts", "live", "embed", "v", "yt", "error",
    )
    private val channelTabs = setOf("featured", "videos", "shorts", "streams", "playlists", "community", "posts", "about", "releases", "podcasts")

    /** The first YouTube address found in [text] (a shared message is often "title https://youtu.be/…"), or null. */
    fun find(text: String): YoutubeLink? =
        text.split(' ', '\n', '\t').asSequence().map { it.trim() }.filter { it.startsWith("http", ignoreCase = true) }.mapNotNull(::parse).firstOrNull()

    fun parse(raw: String): YoutubeLink? {
        val s = raw.trim()
        val afterScheme = when {
            s.startsWith("https://", true) -> s.substring(8)
            s.startsWith("http://", true) -> s.substring(7)
            else -> return null
        }.substringBefore('#')
        val hostAndPath = afterScheme.substringBefore('?')
        val host = hostAndPath.substringBefore('/').lowercase().substringBefore(':').removePrefix("www.").removePrefix("m.").removePrefix("music.")
        if (host !in hosts) return null
        val path = hostAndPath.substringAfter('/', "").trim('/').split('/').filter { it.isNotEmpty() }
        val query = afterScheme.substringAfter('?', "").split('&').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        val start = (query["t"] ?: query["start"])?.let(::seconds)
        fun video(id: String?) = id?.takeIf { videoId.matches(it) }?.let { YoutubeLink.Video(it, start) }
        if (host == "youtu.be") return video(path.firstOrNull())
        return when (path.firstOrNull()) {
            "watch" -> video(query["v"]) ?: query["list"]?.takeIf { playlistId.matches(it) }?.let { YoutubeLink.Playlist(it) }
            "shorts" -> video(path.getOrNull(1))?.copy(isShort = true)
            "live", "embed", "v" -> video(path.getOrNull(1))
            "playlist" -> query["list"]?.takeIf { playlistId.matches(it) }?.let { YoutubeLink.Playlist(it) }
            "channel" -> path.getOrNull(1)?.takeIf { channelId.matches(it) }?.let { YoutubeLink.Channel(it) }
            "hashtag" -> path.getOrNull(1)?.let(::decodePath)?.takeIf { it.isNotBlank() && path.size == 2 }?.let { YoutubeLink.Hashtag(it) }
            else -> if (host == "youtube.com") namedChannel(path, s) else null
        }
    }

    private fun namedChannel(path: List<String>, url: String): YoutubeLink.NamedChannel? {
        val first = path.firstOrNull() ?: return null
        val length = when {
            first.startsWith("@") -> if (channelName.matches(first.drop(1))) 1 else return null
            first == "c" || first == "user" -> if (path.getOrNull(1)?.let { channelName.matches(it) } == true) 2 else return null
            // The old short form: one segment, perhaps followed by a tab. A dot at the end or a file name (favicon.ico, robots.txt) is no channel.
            first !in ownPages && channelName.matches(first) && '.' !in first -> 1
            else -> return null
        }
        val rest = path.drop(length)
        if (rest.size > 1 || (rest.size == 1 && rest[0] !in channelTabs)) return null
        return YoutubeLink.NamedChannel("/" + path.take(length).joinToString("/"), url)
    }

    /** A path segment with its percent escapes (UTF-8) decoded: hashtags in other scripts arrive escaped. */
    private fun decodePath(s: String): String {
        if ('%' !in s) return s
        val bytes = ArrayList<Byte>(); var i = 0
        while (i < s.length) {
            val hex = if (s[i] == '%' && i + 2 < s.length + 0) s.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (hex != null) { bytes += hex.toByte(); i += 3 } else { s[i].toString().encodeToByteArray().forEach { bytes += it }; i++ }
        }
        return bytes.toByteArray().decodeToString()
    }

    /** "83", "83s", "1m23s", "1h2m3s" as seconds; null if it is none of those. */
    private fun seconds(t: String): Long? {
        t.toLongOrNull()?.let { return it }
        val m = Regex("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?").matchEntire(t) ?: return null
        if (t.isEmpty()) return null
        val (h, mi, se) = m.destructured
        return (h.toLongOrNull() ?: 0) * 3600 + (mi.toLongOrNull() ?: 0) * 60 + (se.toLongOrNull() ?: 0)
    }
}
