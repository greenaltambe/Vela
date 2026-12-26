package com.greenaltambe.vela.data

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistSortTest {
    private fun v(id: String, title: String = id, channel: String = "C", seconds: Long? = 60, added: Long = 0) =
        PlaylistVideo(id, title, "UC$channel", channel, null, seconds, addedAt = added)

    // In playlist order.
    private val items = listOf(
        v("a", "banana", "Zed", 300, added = 20),
        v("b", "Apple", "alpha", null, added = 10),
        v("c", "cherry", "Beta", 60, added = 30),
        v("d", "apple", "alpha", 300, added = 10),
    )
    private fun ids(sort: PlaylistVideoSort, watched: Map<String, Int> = emptyMap()) = sortVideos(items, sort) { (watched[it] ?: 0) >= 90 }.map { it.videoId }

    @Test fun playlistOrderIsUntouched() = assertEquals(listOf("a", "b", "c", "d"), ids(PlaylistVideoSort.PLAYLIST))

    @Test fun addedSortsBothWaysAndTiesKeepPlaylistOrder() {
        assertEquals(listOf("c", "a", "b", "d"), ids(PlaylistVideoSort.ADDED_NEWEST))
        assertEquals(listOf("b", "d", "a", "c"), ids(PlaylistVideoSort.ADDED_OLDEST))
    }

    @Test fun titleAndChannelIgnoreCaseAndKeepTiesInPlaylistOrder() {
        assertEquals(listOf("b", "d", "a", "c"), ids(PlaylistVideoSort.TITLE))
        assertEquals(listOf("b", "d", "c", "a"), ids(PlaylistVideoSort.CHANNEL))
    }

    @Test fun anUnknownLengthGoesLastBothWays() {
        assertEquals(listOf("c", "a", "d", "b"), ids(PlaylistVideoSort.SHORTEST))
        assertEquals(listOf("a", "d", "c", "b"), ids(PlaylistVideoSort.LONGEST))
    }

    @Test fun mostPopularPutsTheMostViewedFirstAndUnknownCountsLast() {
        val views = mapOf("a" to 500L, "c" to 9_000L, "d" to 500L)
        val withViews = items.map { it.copy(viewCount = views[it.videoId]) }
        assertEquals(listOf("c", "a", "d", "b"), sortVideos(withViews, PlaylistVideoSort.POPULAR) { false }.map { it.videoId })
    }

    @Test fun finishedVideosGoLastAndTheRestKeepPlaylistOrder() {
        // a finished (95), c started (40), d exactly at the line (90 counts as finished), b never watched.
        assertEquals(listOf("b", "c", "a", "d"), ids(PlaylistVideoSort.UNWATCHED, mapOf("a" to 95, "c" to 40, "d" to 90)))
    }

    @Test fun anUnknownOrMissingStoredSortIsPlaylistOrder() {
        assertEquals(PlaylistVideoSort.PLAYLIST, PlaylistVideoSort.parse(null))
        assertEquals(PlaylistVideoSort.PLAYLIST, PlaylistVideoSort.parse("MOST_POPULAR"))
        assertEquals(PlaylistVideoSort.TITLE, PlaylistVideoSort.parse("TITLE"))
    }

    private fun p(id: Long, name: String, created: Long, count: Int = 0, lastAdded: Long? = null, wl: Boolean = false, remote: String? = null) =
        PlaylistSummary(id, name, wl, count, remoteId = remote, createdAt = created, lastAddedAt = lastAdded)

    // As the database lists them: built-in first, then by creation.
    private val lists = listOf(
        p(1, "Watch later", 0, 5, 500, wl = true),
        p(2, "Liked videos", 1, 9, 900, remote = "LL"),
        p(3, "road trip", 10, 3, 300),
        p(4, "Amber", 20, 7, null),
        p(5, "cooking", 30, 3, 100),
    )
    private fun names(sort: PlaylistListSort) = sortPlaylists(lists, sort).map { it.name }

    @Test fun watchLaterAndLikedStayFirstWhateverTheOrder() {
        PlaylistListSort.entries.forEach { assertEquals(listOf("Watch later", "Liked videos"), names(it).take(2), it.name) }
    }

    @Test fun eachLibraryOrder() {
        assertEquals(listOf("road trip", "Amber", "cooking"), names(PlaylistListSort.CREATED_OLDEST).drop(2))
        assertEquals(listOf("cooking", "Amber", "road trip"), names(PlaylistListSort.CREATED_NEWEST).drop(2))
        assertEquals(listOf("Amber", "cooking", "road trip"), names(PlaylistListSort.NAME).drop(2))
        assertEquals(listOf("Amber", "road trip", "cooking"), names(PlaylistListSort.MOST_VIDEOS).drop(2), "ties keep their order")
        // Amber is empty: it counts from when it was made (20), after road trip's last video (300) and cooking's (100).
        assertEquals(listOf("road trip", "cooking", "Amber"), names(PlaylistListSort.LAST_ADDED).drop(2))
    }
}
