package com.greenaltambe.vela.feed

import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.SettingsStore
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * A feed the viewer made from rules, shown as a chip on Home. Empty rules leave a thing open: no [words] and no [include] means the subscribed channels.
 * Lengths are in minutes and ages in days; both ends are included.
 */
@Serializable
data class LocalFeed(
    val id: String = "",
    val name: String,
    /** Words or phrases to search for; a video has to match one of them. */
    val words: List<String> = emptyList(),
    /** When not empty, only these channels. */
    val include: Set<String> = emptySet(),
    val exclude: Set<String> = emptySet(),
    val minMinutes: Int? = null,
    val maxMinutes: Int? = null,
    val liveOnly: Boolean = false,
    val newerThanDays: Int? = null,
    val olderThanDays: Int? = null,
    val hideWatched: Boolean = false,
) {
    /** Why no video could ever pass these rules, in the viewer's words; null when they make sense. */
    fun contradiction(): String? = when {
        minMinutes != null && maxMinutes != null && minMinutes > maxMinutes -> "The shortest length is longer than the longest"
        newerThanDays != null && olderThanDays != null && newerThanDays <= olderThanDays -> "No video can be both that new and that old"
        include.isNotEmpty() && exclude.containsAll(include) -> "Every channel you chose is also left out"
        else -> null
    }

    /**
     * Whether [v] passes every rule but the words (which are matched where the video comes from). A rule that cannot be checked, because the listing does
     * not say how long or how old a video is, keeps it out. Shorts are never part of a feed.
     */
    fun allows(v: VideoSummary, now: Instant, watched: (VideoSummary) -> Boolean): Boolean {
        if (v.isShort || v.channelId in exclude || (include.isNotEmpty() && v.channelId !in include)) return false
        if (liveOnly && !v.isLive) return false
        if (minMinutes != null || maxMinutes != null) {
            val length = v.durationSeconds?.takeIf { it > 0 } ?: return false
            if (minMinutes != null && length < minMinutes * 60L) return false
            if (maxMinutes != null && length > maxMinutes * 60L) return false
        }
        if (newerThanDays != null || olderThanDays != null) {
            val age = ageOf(v, now) ?: return false
            if (newerThanDays != null && age > newerThanDays.days) return false
            if (olderThanDays != null && age < olderThanDays.days) return false
        }
        return !(hideWatched && watched(v))
    }

    /** Whether the title or the channel's name holds one of the [words], ignoring case and accents. */
    fun mentions(v: VideoSummary): Boolean {
        if (words.isEmpty()) return true
        val text = foldAccents(v.title + "\n" + v.channelName).lowercase()
        return words.any { foldAccents(it).lowercase() in text }
    }
}

private val AGO = Regex("""(\d+)\s*(second|minute|hour|day|week|month|year)s?\s+ago""", RegexOption.IGNORE_CASE)

/** How long ago [v] was published: its date, else the source's wording ("3 days ago"). A live stream is happening now. Null when nothing says. */
fun ageOf(v: VideoSummary, now: Instant): Duration? {
    if (v.isLive) return Duration.ZERO
    v.uploadedAt?.let { return now - it }
    val found = AGO.find(v.publishedText.orEmpty()) ?: return null
    val n = found.groupValues[1].toIntOrNull() ?: return null
    return when (found.groupValues[2].lowercase()) {
        "second" -> n.seconds
        "minute" -> n.minutes
        "hour" -> n.hours
        "day" -> n.days
        "week" -> (n * 7).days
        "month" -> (n * 30).days
        else -> (n * 365).days
    }
}

/**
 * The viewer's own feeds for one account, in their order, kept as one settings row (JSON) so Backup and restore carries them. [revision] is shared by
 * every instance: it changes with each edit, so screens read again.
 */
class LocalFeeds(private val store: SettingsStore, accountId: String) {
    private val key = "feeds.local.$accountId"

    fun all(): List<LocalFeed> = store.get(key, SettingLayer.Global)?.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }.orEmpty()

    /** Adds [feed] (blank id) or replaces the one with its id. Null for a blank name or one that another feed has. */
    fun save(feed: LocalFeed): LocalFeed? {
        val all = all()
        val name = feed.name.trim()
        if (name.isEmpty() || all.any { it.id != feed.id && it.name.equals(name, ignoreCase = true) }) return null
        val words = feed.words.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val known = all.any { it.id == feed.id }
        val id = if (known) feed.id else "f${(all.mapNotNull { it.id.removePrefix("f").toIntOrNull() }.maxOrNull() ?: 0) + 1}"
        val saved = feed.copy(id = id, name = name, words = words)
        write(if (known) all.map { if (it.id == id) saved else it } else all + saved)
        return saved
    }

    /** Moves a feed one place [by] (-1 earlier, 1 later); nothing happens at either end. */
    fun move(id: String, by: Int) {
        val all = all().toMutableList()
        val from = all.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in all.indices) return
        all.add(to, all.removeAt(from))
        write(all)
    }

    fun delete(id: String) = write(all().filter { it.id != id })

    /** Puts the feeds back as they were (the Undo of a delete). */
    fun restore(feeds: List<LocalFeed>) = write(feeds)

    private fun write(feeds: List<LocalFeed>) {
        store.put(key, SettingLayer.Global, json.encodeToString(serializer, feeds))
        _revision.value++
    }

    companion object {
        internal val json = Json { ignoreUnknownKeys = true }
        private val serializer = ListSerializer(LocalFeed.serializer())
        private val _revision = MutableStateFlow(0)
        val revision: StateFlow<Int> get() = _revision
    }
}
