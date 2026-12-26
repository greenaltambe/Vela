package com.greenaltambe.vela.data

import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedEntry
import com.greenaltambe.vela.library.ImportedChannel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class LibraryRepositoriesTest {
    @Test fun watchedGoesByHowFarAWatchGotNotByTheTimeSpent() {
        val db = createDatabase(JvmDatabaseDriverFactory()); val repo = SqlDelightWatchHistoryRepository(db); val t = Instant.fromEpochSeconds(1)
        repo.begin(LOCAL_ACCOUNT, "loop", "UC", "T", t, 10, 100, 1_000)
        val far = repo.begin(LOCAL_ACCOUNT, "far", "UC", "T", t, 95, 100, 95)
        repo.update(far, t, 5, 100, 100) // back to the start after nearly all of it
        assertEquals(mapOf("loop" to 10, "far" to 95), HistoryLibrary(db).watchedPercents())
        assertEquals(5L, repo.lastForVideo(LOCAL_ACCOUNT, "far")!!.positionMs, "and it resumes where it stopped")
    }

    @Test fun aCopiedHistoryIsWholeAndNeverMixedIntoOneThatExists() {
        val db = createDatabase(JvmDatabaseDriverFactory()); val here = HistoryLibrary(db); val t = Instant.fromEpochSeconds(1)
        SqlDelightWatchHistoryRepository(db).begin(LOCAL_ACCOUNT, "v", "UC", "T", t, 600_000, 1_200_000, 5); here.dismissContinue("v")
        here.copyTo("g1"); here.copyTo("g1")
        val there = HistoryLibrary(db, "g1")
        assertEquals(1L, there.count()); assertEquals(1L, here.count()); assertEquals(600_000L, there.recent().single().positionMs)
        assertTrue(there.continueWatching().isEmpty()); there.restoreContinue("v"); assertEquals(1, there.continueWatching().size)
    }

    private val db = createDatabase(JvmDatabaseDriverFactory())
    private fun at(s: Long) = Instant.fromEpochSeconds(s)
    private fun v(id: String) = VideoSummary(id, "title $id", "UC1", "Chan", durationSeconds = 100)

    @Test fun subscribeUnsubscribeAndImportDeduplicate() {
        val subs = SubscriptionRepository(db)
        subs.subscribe("a", "Alpha", null, at(1))
        assertTrue(subs.isSubscribed("a"))
        assertEquals(2, subs.import(listOf(ImportedChannel("a", "Alpha 2"), ImportedChannel("b", "Beta"), ImportedChannel("c", "Gamma")), at(2)))
        assertEquals(listOf("Alpha", "Beta", "Gamma"), subs.all().map { it.name }, "existing rows keep their name")
        subs.unsubscribe("b")
        assertFalse(subs.isSubscribed("b"))
    }

    @Test fun theCoverIsTheFirstVideoThatIsStillInThePlaylist() {
        val lists = PlaylistRepository(db)
        val id = lists.create("Mine", at(1))
        assertNull(lists.firstVideoId(id))
        lists.add(id, listOf(v("a"), v("b")), at(2))
        assertEquals("a", lists.firstVideoId(id))
        lists.setRowState(id, "a", RowState.PENDING_REMOVE)
        assertEquals("b", lists.firstVideoId(id)); assertEquals(lists.items(id).first().videoId, lists.firstVideoId(id))
    }

    @Test fun subscriptionsArePerAccount() {
        SubscriptionRepository(db, "one").subscribe("a", "A", null, at(1))
        assertTrue(SubscriptionRepository(db, "two").all().isEmpty())
    }

    @Test fun searchHistoryMovesRepeatsToTheTopAndClears() {
        val h = SearchHistoryRepository(db)
        h.add("cats", at(1)); h.add("dogs", at(2)); h.add("  ", at(3)); h.add("cats", at(4))
        assertEquals(listOf("cats", "dogs"), h.recent())
        h.remove("dogs")
        assertEquals(listOf("cats"), h.recent())
        h.clear()
        assertTrue(h.recent().isEmpty())
    }

    @Test fun historyListsDeletesOneVideoAndClears() {
        val repo = SqlDelightWatchHistoryRepository(db)
        repo.begin("local", "a", "UC", "A", at(1), 0, 10, 0)
        repo.begin("local", "a", "UC", "A", at(2), 0, 10, 0)
        repo.begin("local", "b", "UC", "B", at(3), 0, 10, 0)
        val lib = HistoryLibrary(db)
        assertEquals(listOf("b", "a", "a"), lib.recent().map { it.videoId })
        assertEquals(setOf("a", "b"), lib.watchedVideoIds())
        lib.deleteVideo("a")
        assertEquals(listOf("b"), lib.recent().map { it.videoId })
        lib.clear()
        assertTrue(lib.recent().isEmpty())
    }

    @Test fun continueWatchingFiltersStartedAndUnfinishedVideos() {
        val repo = SqlDelightWatchHistoryRepository(db)
        repo.begin("local", "not_started", "UC", "Not Started", at(1), 0, 600_000, 0)
        repo.begin("local", "half_watched", "UC", "Half Watched", at(2), 300_000, 600_000, 1)
        repo.begin("local", "completed", "UC", "Completed", at(3), 570_000, 600_000, 1)
        repo.begin("local", "started_recent", "UC", "Started Recent", at(4), 60_000, 600_000, 1)
        repo.begin("local", "barely", "UC", "Barely", at(5), 4_000, 600_000, 1)
        repo.begin("local", "short", "UC", "Short", at(6), 20_000, 180_000, 1)
        repo.begin("local", "long_near_end", "UC", "Long", at(7), 10_260_000, 10_800_000, 1)
        repo.begin("local", "unknown_length", "UC", "Unknown", at(8), 6_000, 0, 1)

        val lib = HistoryLibrary(db)
        assertEquals(listOf("unknown_length", "long_near_end", "started_recent", "half_watched"), lib.continueWatching().map { it.videoId })
        assertEquals(listOf("long_near_end", "started_recent"), lib.continueWatching(limit = 2) { it.videoId == "unknown_length" }.map { it.videoId }, "the limit counts after what is hidden")
    }

    @Test fun anUnfinishedVideoStaysHoweverMuchWasWatchedSince() {
        val repo = SqlDelightWatchHistoryRepository(db)
        repo.begin("local", "movie", "UC", "Movie", at(1), 1_800_000, 7_200_000, 1)
        repeat(300) { repo.begin("local", "s$it", "UC", "S", at(10L + it), 30_000, 30_000, 1) }
        assertEquals(listOf("movie"), HistoryLibrary(db).continueWatching().map { it.videoId })
    }

    @Test fun onlyTheLatestWatchOfAVideoDecides() {
        val repo = SqlDelightWatchHistoryRepository(db)
        // Finished later than it was left half way, whatever order the rows were written in (as after a sync).
        repo.begin("local", "a", "UC", "A", at(5), 600_000, 600_000, 1)
        repo.begin("local", "a", "UC", "A", at(2), 300_000, 600_000, 1)
        assertTrue(HistoryLibrary(db).continueWatching().isEmpty())
    }

    @Test fun removedFromContinueWatchingStaysOffUntilWatchedAgain() {
        val repo = SqlDelightWatchHistoryRepository(db)
        repo.begin("local", "a", "UC", "A", at(1), 60_000, 600_000, 10_000)
        repo.begin("local", "b", "UC", "B", at(2), 60_000, 600_000, 10_000)
        val lib = HistoryLibrary(db)
        assertTrue(lib.dismissContinue("a"))
        assertEquals(listOf("b"), lib.continueWatching().map { it.videoId })
        assertEquals(setOf("a", "b"), lib.watchedVideoIds(), "history is untouched")
        // Watched again and left unfinished: back on the shelf.
        repo.begin("local", "a", "UC", "A", at(5), 120_000, 600_000, 10_000)
        assertEquals(listOf("a", "b"), lib.continueWatching().map { it.videoId })
        // Removed again, and undo brings it back at once.
        lib.dismissContinue("a")
        assertEquals(listOf("b"), lib.continueWatching().map { it.videoId })
        lib.restoreContinue("a")
        assertEquals(listOf("a", "b"), lib.continueWatching().map { it.videoId })
        // Deleting the video from history forgets the removal: a later watch is simply new.
        lib.dismissContinue("a"); lib.deleteVideo("a")
        repo.begin("local", "a", "UC", "A", at(3), 120_000, 600_000, 10_000)
        assertTrue("a" in lib.continueWatching().map { it.videoId })
        assertFalse(lib.dismissContinue("never-watched"))
    }

    @Test fun removingAVideoFromHistoryCanBeUndone() {
        val repo = SqlDelightWatchHistoryRepository(db)
        repo.begin("local", "a", "UC", "A", at(1), 60_000, 600_000, 10_000)
        val latest = repo.begin("local", "a", "UC", "A", at(2), 120_000, 600_000, 10_000)
        repo.begin("local", "b", "UC", "B", at(3), 60_000, 600_000, 10_000)
        repo.begin("someone", "a", "UC", "A", at(4), 60_000, 600_000, 10_000)
        val lib = HistoryLibrary(db)
        val before = lib.recent().map { Triple(it.id, it.videoId, it.positionMs) }

        val undo = lib.removeVideo("a")
        assertEquals(listOf("b"), lib.recent().map { it.videoId }, "every watch of the video is gone")
        assertEquals(listOf("b"), lib.continueWatching().map { it.videoId })
        assertEquals(1, HistoryLibrary(db, "someone").recent().size, "other accounts keep theirs")
        undo()
        assertEquals(before, lib.recent().map { Triple(it.id, it.videoId, it.positionMs) })
        // A session that was writing to a restored row still reaches it.
        repo.update(latest, at(5), 30_000, 600_000, 20_000)
        assertEquals(30_000, repo.lastForVideo("local", "a")?.positionMs)

        // A removal from Continue watching comes back with the history.
        lib.dismissContinue("a")
        lib.removeVideo("a")()
        assertEquals(listOf("b"), lib.continueWatching().map { it.videoId })
    }

    @Test fun watchLaterExistsFromTheStartAndCannotBeRenamedOrDeleted() {
        val p = PlaylistRepository(db)
        val watchLater = p.all().single()
        assertTrue(watchLater.isWatchLater)
        p.rename(watchLater.id, "Hacked", at(1))
        p.delete(watchLater.id)
        assertEquals("Watch later", p.all().single().name)
    }

    @Test fun playlistCreateRenameDeleteAndOrdering() {
        val p = PlaylistRepository(db)
        val id = p.create("Mine", at(10))
        p.rename(id, "Renamed", at(11))
        assertEquals(listOf("Watch later", "Renamed"), p.all().map { it.name })

        assertEquals(3, p.add(id, listOf(v("a"), v("b"), v("c"), v("a")), at(12)), "a duplicate in one call is ignored")
        assertEquals(0, p.add(id, listOf(v("b")), at(13)), "already present")
        assertEquals(listOf("a", "b", "c"), p.items(id).map { it.videoId })

        p.move(id, 2, 0)
        assertEquals(listOf("c", "a", "b"), p.items(id).map { it.videoId })
        p.move(id, 0, 5) // out of range: ignored
        assertEquals(listOf("c", "a", "b"), p.items(id).map { it.videoId })

        p.remove(id, "a")
        assertEquals(listOf("c", "b"), p.items(id).map { it.videoId })
        p.add(id, listOf(v("d")), at(14))
        assertEquals(listOf("c", "b", "d"), p.items(id).map { it.videoId }, "positions stay dense after a removal")
        assertEquals(3, p.all().first { it.id == id }.itemCount)

        p.delete(id)
        assertEquals(1, p.all().size)
        assertTrue(p.items(id).isEmpty(), "items go with the playlist")
    }

    @Test fun feedCacheRoundTripsAndTrims() {
        val repo = FeedRepository(db)
        val entries = (1..5).map { FeedEntry(v("v$it").copy(isShort = it == 1, viewCount = 10L * it), at(100L * it), at(1000)) }
        repo.replaceAll(entries, keep = 3)
        val back = repo.entries()
        assertEquals(listOf("v5", "v4", "v3"), back.map { it.video.id })
        assertEquals(50L, back.first().video.viewCount)
        repo.replaceAll(listOf(FeedEntry(v("v1").copy(isShort = true), at(50), at(1000))), keep = 10)
        assertTrue(repo.entries().first { it.video.id == "v1" }.video.isShort)
        repo.removeChannel("UC1")
        assertTrue(repo.entries().isEmpty())
    }

    @Test fun markWatchedCountsAsWatchedLeavesContinueWatchingAndUndoTakesOnlyThatWatchAway() {
        val repo = SqlDelightWatchHistoryRepository(db)
        val lib = HistoryLibrary(db)
        repo.begin(LOCAL_ACCOUNT, "half", "UC1", "Half", at(10), positionMs = 300_000, durationMs = 1_000_000, watchedMs = 300_000) // 5 of 16 minutes
        assertEquals(listOf("half"), lib.continueWatching().map { it.videoId })
        // The caller does not know the length: the earlier watch's is used, so the video reaches 100 %.
        val undo = lib.markWatched("half", "UC1", "Half", durationMs = 0, at = at(20))
        assertEquals(100, lib.watchedPercents()["half"])
        assertTrue(lib.continueWatching().isEmpty(), "watched to the end: off Continue watching")
        undo()
        assertEquals(30, lib.watchedPercents()["half"], "Undo removes only the mark; the earlier watch stays")
        assertEquals(listOf("half"), lib.continueWatching().map { it.videoId })
        // Never watched and no length known: it still counts as watched.
        lib.markWatched("new", "UC2", "New", durationMs = 0, at = at(30))
        assertEquals(100, lib.watchedPercents()["new"])
        assertTrue("new" in lib.watchedVideoIds())
    }

    @Test fun aPlaylistsSortIsKeptWithoutChangingItOrSendingAnything() {
        val p = PlaylistRepository(db)
        val id = p.create("Mix", at(1))
        p.add(id, listOf(VideoSummary("x", "X", "UC1", "C"), VideoSummary("y", "Y", "UC1", "C")), at(5))
        p.add(id, listOf(VideoSummary("z", "Z", "UC1", "C")), at(9))
        val before = db.playlistQueries.selectById(id).executeAsOne().updatedAt
        assertEquals(PlaylistVideoSort.PLAYLIST, p.get(id)!!.sort)
        p.setSort(id, PlaylistVideoSort.ADDED_NEWEST)
        assertEquals(PlaylistVideoSort.ADDED_NEWEST, p.get(id)!!.sort)
        assertEquals(before, db.playlistQueries.selectById(id).executeAsOne().updatedAt, "sorting is not a change to the playlist")
        assertTrue(PlaylistOpRepository(db).forPlaylist(id).isEmpty(), "nothing waits to reach YouTube")
        assertEquals(listOf("x", "y", "z"), p.items(id).map { it.videoId }, "stored order unchanged")
        assertEquals(listOf(5_000L, 5_000L, 9_000L), p.items(id).map { it.addedAt })
        assertEquals(9_000L, p.get(id)!!.lastAddedAt); assertEquals(1_000L, p.get(id)!!.createdAt)
        p.setSort(id, PlaylistVideoSort.PLAYLIST)
        assertNull(db.playlistQueries.selectById(id).executeAsOne().sortOrder, "playlist order is stored as nothing")
        db.playlistQueries.setSortOrder("SOMETHING_NEWER", id)
        assertEquals(PlaylistVideoSort.PLAYLIST, p.get(id)!!.sort, "a sort this version does not know reads as playlist order")
    }

    @Test fun viewCountsAreKeptWhenAddedAndRefreshedFromYoutube() {
        val p = PlaylistRepository(db)
        val id = p.create("Mix", at(1))
        p.add(id, listOf(VideoSummary("x", "X", "UC1", "C", viewCount = 10), VideoSummary("y", "Y", "UC1", "C")), at(5))
        assertEquals(listOf(10L, null), p.items(id).map { it.viewCount })
        // A sync gives newer counts; one YouTube did not give keeps the stored count.
        p.refreshViews(id, listOf(VideoSummary("x", "X", "UC1", "C"), VideoSummary("y", "Y", "UC1", "C", viewCount = 7)))
        assertEquals(listOf(10L, 7L), p.items(id).map { it.viewCount })
        // A saved copy read again with the same videos still takes the new counts.
        p.replaceItems(id, listOf(VideoSummary("x", "X", "UC1", "C", viewCount = 99), VideoSummary("y", "Y", "UC1", "C", viewCount = 7)), at(9))
        assertEquals(listOf(99L, 7L), p.items(id).map { it.viewCount })
        assertEquals(listOf("x", "y"), sortVideos(p.items(id), PlaylistVideoSort.POPULAR) { false }.map { it.videoId })
    }
}
