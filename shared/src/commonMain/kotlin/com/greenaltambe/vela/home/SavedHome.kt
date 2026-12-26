package com.greenaltambe.vela.home

import com.greenaltambe.vela.data.db.VelaDatabase
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.extractor.videoPagedList
import com.greenaltambe.vela.extractor.Page
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * The first videos of the account's Home as it last loaded, one list per account, so that Home has something to show at start while the new one is on
 * its way. Kept among the caches: clearing the cache or removing the account removes it. YouTube's tokens (the chips, "Not interested", the next page)
 * are left out: they belong to the answer they came in. The caller neither writes nor reads it in incognito. The list is that of one profile of the
 * account ([profile], its page id; null for the main channel): another profile has another Home.
 */
class SavedHome(private val db: VelaDatabase, private val accountId: String, private val clock: Clock = Clock.System, private val profile: String? = null) {
    private val q get() = db.apiCacheQueries

    fun save(region: String, videos: List<VideoSummary>) {
        if (videos.isEmpty()) return
        val body = json.encodeToString(Saved.serializer(), Saved(region, videos.take(MAX).map(::toRow), profile))
        q.upsertEntry(key(accountId), 200, body, clock.now().toEpochMilliseconds())
    }

    /** The saved list for [region]; empty when there is none, it is older than [MAX_AGE], or it cannot be read. */
    fun load(region: String): HomeList {
        val row = q.selectEntry(key(accountId)).executeAsOneOrNull() ?: return HomeList()
        if (clock.now() - Instant.fromEpochMilliseconds(row.fetchedAt) > MAX_AGE) return HomeList()
        val saved = runCatching { json.decodeFromString(Saved.serializer(), row.body) }.getOrNull()?.takeIf { it.region == region && it.profile == profile } ?: return HomeList()
        return HomeList(videoPagedList().append(Page(saved.videos.map { it.toVideo() }, null)))
    }

    @Serializable private class Saved(val region: String, val videos: List<Row>, val profile: String? = null)
    @Serializable private class Row(
        val id: String, val title: String, val channelId: String, val channelName: String, val thumbnail: String? = null, val seconds: Long? = null, val views: Long? = null,
        val short: Boolean = false, val live: Boolean = false, val uploadedAt: Long? = null, val avatar: String? = null, val published: String? = null, val watched: Int? = null, val members: Boolean = false,
    ) {
        fun toVideo() = VideoSummary(
            id, title, channelId, channelName, thumbnail, seconds, views, isShort = short, isLive = live, uploadedAt = uploadedAt?.let(Instant::fromEpochMilliseconds),
            channelAvatarUrl = avatar, publishedText = published, watchedPercent = watched, isMembersOnly = members,
        )
    }

    companion object {
        /** About two screens in the widest window. */
        const val MAX = 40
        /** Older than this, a placeholder says more than the list. */
        val MAX_AGE = 3.days
        private val json = Json { ignoreUnknownKeys = true }

        fun key(accountId: String) = "home:$accountId"
        private fun toRow(v: VideoSummary) = Row(
            v.id, v.title, v.channelId, v.channelName, v.thumbnailUrl, v.durationSeconds, v.viewCount, v.isShort, v.isLive, v.uploadedAt?.toEpochMilliseconds(),
            v.channelAvatarUrl, v.publishedText, v.watchedPercent, v.isMembersOnly,
        )
    }
}
