package com.greenaltambe.vela.player.mpv

import java.net.URI

/**
 * Cuts the list of qualities of an HLS stream down to the one that will play. ffmpeg opens every quality in the list and reads the start of each before
 * the first picture (measured on YouTube live streams, 2026-12-26: 4.5 to 11 s for seven qualities, against 1 to 1.6 s for one).
 */
internal object LivePlaylist {
    private const val QUALITY = "#EXT-X-STREAM-INF:"
    private const val TRACK = "#EXT-X-MEDIA:"

    private fun attribute(line: String, name: String): String? =
        Regex("""(?:^|[:,])$name=("[^"]*"|[^,]*)""").find(line)?.groupValues?.get(1)?.trim('"')

    /**
     * [master] with its best quality only (the largest picture, then the most frames, then the highest bitrate: what mpv picks from the full list) and
     * the sound that belongs to it. Addresses are made absolute against [base]. Null when [master] is not a list of qualities.
     */
    fun bestOnly(master: String, base: String): String? {
        val lines = master.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.firstOrNull() != "#EXTM3U") return null
        fun absolute(address: String) = URI(base).resolve(address).toString()
        val qualities = lines.withIndex().filter { it.value.startsWith(QUALITY) }.mapNotNull { (i, info) ->
            lines.drop(i + 1).firstOrNull { !it.startsWith("#") }?.let { info to it }
        }
        fun pixels(info: String) = attribute(info, "RESOLUTION")?.split('x')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 2 }?.let { it[0] * it[1] } ?: 0L
        val (info, address) = qualities.maxWithOrNull(
            compareBy({ pixels(it.first) }, { attribute(it.first, "FRAME-RATE")?.toDoubleOrNull() ?: 0.0 }, { attribute(it.first, "BANDWIDTH")?.toLongOrNull() ?: 0L }),
        ) ?: return null
        val sound = attribute(info, "AUDIO")
        val tracks = lines.filter { it.startsWith(TRACK) && attribute(it, "TYPE") == "AUDIO" && sound != null && attribute(it, "GROUP-ID") == sound }
            .map { line -> attribute(line, "URI")?.let { line.replace("URI=\"$it\"", "URI=\"${absolute(it)}\"") } ?: line }
        // The other groups are not in the new list, so the quality must not name them.
        val alone = info.replace(Regex(""",(SUBTITLES|CLOSED-CAPTIONS|VIDEO)=("[^"]*"|[^,]*)"""), "")
        return (listOf("#EXTM3U") + lines.filter { it.startsWith("#EXT-X-INDEPENDENT-SEGMENTS") } + tracks + alone + absolute(address)).joinToString("\n", postfix = "\n")
    }
}
