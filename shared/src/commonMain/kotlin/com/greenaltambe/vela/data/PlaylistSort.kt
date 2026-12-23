package com.greenaltambe.vela.data

/**
 * How a playlist's videos are shown. Only the order on screen changes: positions, the sync with YouTube and the sync between devices keep the
 * playlist's own order. The choices follow YouTube's for your own playlists, without "Date published" (a playlist row stores no upload date).
 * "Most popular" uses the views stored with each row: as YouTube gave them when the video was added, refreshed at each sync of a synced or saved
 * playlist, and read for the whole list when that sort is chosen and some are missing (PlaylistService.readMissingViews).
 */
enum class PlaylistVideoSort(val label: String) {
    PLAYLIST("Playlist order"),
    ADDED_NEWEST("Recently added"),
    ADDED_OLDEST("Oldest added"),
    TITLE("Title A to Z"),
    CHANNEL("Channel"),
    SHORTEST("Shortest"),
    LONGEST("Longest"),
    POPULAR("Most popular"),
    UNWATCHED("Not watched first");

    companion object {
        /** A stored name, or playlist order for null or a name this version does not know. */
        fun parse(name: String?): PlaylistVideoSort = entries.firstOrNull { it.name == name } ?: PLAYLIST
    }
}

/** How the Library lists your playlists. Watch later and Liked videos always come first. */
enum class PlaylistListSort(val label: String) {
    CREATED_OLDEST("Oldest first"),
    CREATED_NEWEST("Newest first"),
    NAME("A to Z"),
    MOST_VIDEOS("Most videos"),
    LAST_ADDED("Last video added"),
}

/**
 * [items] (in playlist order) as [sort] shows them. The sort is stable: videos that tie keep their playlist order. Unknown durations go last
 * in both directions. [watchedPercent] is the history's figure for a video (null = never watched); "Not watched first" puts finished videos
 * (at least [finishedPercent]) last and keeps the rest in playlist order.
 */
fun sortVideos(items: List<PlaylistVideo>, sort: PlaylistVideoSort, finishedPercent: Int, watchedPercent: (String) -> Int?): List<PlaylistVideo> = when (sort) {
    PlaylistVideoSort.PLAYLIST -> items
    PlaylistVideoSort.ADDED_NEWEST -> items.sortedByDescending { it.addedAt }
    PlaylistVideoSort.ADDED_OLDEST -> items.sortedBy { it.addedAt }
    PlaylistVideoSort.TITLE -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.trim() })
    PlaylistVideoSort.CHANNEL -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.channelName.trim() })
    PlaylistVideoSort.SHORTEST -> items.sortedWith(compareBy<PlaylistVideo> { it.durationSeconds == null }.thenBy { it.durationSeconds ?: 0 })
    PlaylistVideoSort.LONGEST -> items.sortedWith(compareBy<PlaylistVideo> { it.durationSeconds == null }.thenByDescending { it.durationSeconds ?: 0 })
    // Unknown view counts go last.
    PlaylistVideoSort.POPULAR -> items.sortedWith(compareBy<PlaylistVideo> { it.viewCount == null }.thenByDescending { it.viewCount ?: 0 })
    PlaylistVideoSort.UNWATCHED -> items.sortedBy { (watchedPercent(it.videoId) ?: 0) >= finishedPercent }
}

/** [playlists] (as the database lists them) in [sort] order, with Watch later and Liked videos first as they were. */
fun sortPlaylists(playlists: List<PlaylistSummary>, sort: PlaylistListSort): List<PlaylistSummary> {
    val (pinned, rest) = playlists.partition { it.isWatchLater || it.remoteId == "LL" }
    val sorted = when (sort) {
        PlaylistListSort.CREATED_OLDEST -> rest.sortedBy { it.createdAt }
        PlaylistListSort.CREATED_NEWEST -> rest.sortedByDescending { it.createdAt }
        PlaylistListSort.NAME -> rest.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.trim() })
        PlaylistListSort.MOST_VIDEOS -> rest.sortedByDescending { it.itemCount }
        // An empty playlist counts from when it was made.
        PlaylistListSort.LAST_ADDED -> rest.sortedByDescending { it.lastAddedAt ?: it.createdAt }
    }
    return pinned + sorted
}
