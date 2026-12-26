package com.greenaltambe.vela.auth

import com.greenaltambe.vela.core.settings.AccountHistorySync
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.AccountWatchedRepository
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Task 83, phase 3: the account's watch history is read into AccountWatched, incrementally, per account, and a failure keeps what is stored. */
class AccountHistoryServiceTest {
    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore()))
    private val settings = SettingsResolver(InMemorySettingsStore())
    private val jar = CookieJar(listOf(Cookie("SAPISID", "secret-value", ".youtube.com")))
    private fun google(channel: String) = accounts.addGoogle(GoogleIdentity("P", "$channel@example.com", null, channel), jar)
    private fun v(id: String, percent: Int? = null) = VideoSummary(id, "T $id", "UC", "C", watchedPercent = percent)

    private class Pages(var pages: List<List<VideoSummary>>?) : AccountReads {
        var requests = 0
        override suspend fun recommended() = null
        override suspend fun playlists() = null
        override suspend fun playlistVideos(playlistId: String) = null
        override suspend fun historyPage(continuation: String?): HistoryPage? {
            requests++
            val all = pages ?: return null
            val i = continuation?.toInt() ?: 0
            return HistoryPage(all[i], if (i + 1 < all.size) (i + 1).toString() else null)
        }
    }

    private class Ticking(var now: Instant) : Clock { override fun now() = now }

    private fun service(reads: Pages?, clock: Clock = Clock.System, max: Int = 200) = AccountHistoryService(reads, db, accounts, settings, clock, maxEntries = max)

    @Test fun readsPagesIntoTheTableWithPercentsAndKeepsTheOrder() = runBlocking {
        val g = google("UC1")
        val reads = Pages(listOf(listOf(v("a", 100), v("b", 40)), listOf(v("c"))))
        val s = service(reads).sync()
        assertEquals(HistorySyncStatus.Done(3, 3), s)
        val rows = AccountWatchedRepository(db, g.id).recent()
        assertEquals(listOf("a", "b", "c"), rows.map { it.videoId })
        assertEquals(listOf(100, 40, null), rows.map { it.percent })
    }

    @Test fun anIncrementalRunStopsAtThePageThatReachesAStoredEntry() = runBlocking {
        google("UC1")
        val first = Pages(listOf(listOf(v("a"), v("b")), listOf(v("c"), v("d"))))
        service(first).sync()
        // Later the account has one new video on top; page 1 already contains stored entries, so page 2 is never requested.
        val later = Pages(listOf(listOf(v("new"), v("a")), listOf(v("c"), v("d")), listOf(v("zzz"))))
        val s = service(later).sync()
        assertEquals(1, later.requests, "stopped after the first page")
        assertEquals(HistorySyncStatus.Done(1, 2), s)
    }

    @Test fun readsAtMostMaxEntries() = runBlocking {
        val g = google("UC1")
        val reads = Pages(listOf((1..5).map { v("p1-$it") }, (1..5).map { v("p2-$it") }, (1..5).map { v("p3-$it") }))
        service(reads, max = 7).sync()
        assertEquals(7, AccountWatchedRepository(db, g.id).recent().size)
        assertEquals(2, reads.requests)
    }

    @Test fun aSecondAccountDoesNotSeeTheFirstOnesRowsAndRemovingDeletesThem() = runBlocking {
        val g1 = google("UC1")
        service(Pages(listOf(listOf(v("a"), v("b"))))).sync()
        val g2 = google("UC2")
        assertEquals(g2.id, accounts.active.value.id)
        assertTrue(AccountWatchedRepository(db, g2.id).recent().isEmpty())
        assertEquals(2, AccountWatchedRepository(db, g1.id).recent().size)
        accounts.remove(g1.id)
        assertTrue(AccountWatchedRepository(db, g1.id).recent().isEmpty(), "deleted with the account")
    }

    @Test fun aFailedReadKeepsTheStoredDataAndSaysFailed() = runBlocking {
        val g = google("UC1")
        service(Pages(listOf(listOf(v("a"))))).sync()
        val failing = Pages(null)
        val svc = service(failing)
        assertEquals(HistorySyncStatus.Failed, svc.sync())
        assertEquals(HistorySyncStatus.Failed, svc.status.value)
        assertEquals(listOf("a"), AccountWatchedRepository(db, g.id).recent().map { it.videoId })
    }

    @Test fun settingOffMakesNoRequestAndNeitherDoesTheLocalAccount() = runBlocking {
        val reads = Pages(listOf(listOf(v("a"))))
        settings.set(Settings.historyAccountSync, AccountHistorySync.OFF)
        google("UC1")
        service(reads).sync()
        assertEquals(0, reads.requests, "setting off")
        settings.set(Settings.historyAccountSync, AccountHistorySync.MANUAL)
        accounts.switchTo(com.greenaltambe.vela.data.LOCAL_ACCOUNT)
        service(reads).sync()
        assertEquals(0, reads.requests, "nobody signed in")
    }

    @Test fun scheduledRunsFollowTheSettingAndTheTimeOfTheLastRead() = runBlocking {
        google("UC1")
        val clock = Ticking(Instant.fromEpochSeconds(1_700_000_000))
        val reads = Pages(listOf(listOf(v("a"))))
        val svc = service(reads, clock)
        // MANUAL: only an explicit read.
        settings.set(Settings.historyAccountSync, AccountHistorySync.MANUAL)
        assertNull(svc.syncIfDue(HistorySyncTrigger.START)); assertNull(svc.syncIfDue(HistorySyncTrigger.PERIODIC)); assertEquals(0, reads.requests)
        settings.set(Settings.historyAccountSync, AccountHistorySync.EVERY_6H)
        assertNotNull(svc.syncIfDue(HistorySyncTrigger.PERIODIC)); assertEquals(1, reads.requests)
        clock.now += 5.hours
        assertNull(svc.syncIfDue(HistorySyncTrigger.PERIODIC), "not yet six hours"); assertEquals(1, reads.requests)
        clock.now += 2.hours
        assertNotNull(svc.syncIfDue(HistorySyncTrigger.PERIODIC)); assertEquals(2, reads.requests)
    }

    @Test fun onStartRunsOncePerProcess() = runBlocking {
        google("UC1")
        settings.set(Settings.historyAccountSync, AccountHistorySync.ON_START)
        val reads = Pages(listOf(listOf(v("a"))))
        val svc = service(reads)
        assertNotNull(svc.syncIfDue(HistorySyncTrigger.START))
        assertNull(svc.syncIfDue(HistorySyncTrigger.START))
        assertNull(svc.syncIfDue(HistorySyncTrigger.PERIODIC), "ON_START has no timer")
        assertEquals(1, reads.requests)
    }

    @Test fun localOnlyHistoryDoesNotStopReading() = runBlocking {
        val g = google("UC1")
        settings.set(Settings.localOnlyHistory, true)
        service(Pages(listOf(listOf(v("a"))))).sync()
        assertEquals(1, AccountWatchedRepository(db, g.id).recent().size)
    }

    // ---- days, removals and clearing ----

    private val noon = Instant.parse("2026-03-10T12:00:00Z")
    private val today = noon.toEpochMilliseconds() / 86_400_000L

    /** A history as YouTube has it: day (0 = today, 1 = yesterday) to video ids, [size] to a page. */
    private class Days(val today: Long, var days: List<Pair<Int, List<String>>>, val size: Int = 100) : AccountReads {
        var requests = 0
        /** The page that cannot be read. */
        var failsAt: Int? = null
        override suspend fun recommended() = null
        override suspend fun playlists() = null
        override suspend fun playlistVideos(playlistId: String) = null
        override suspend fun historyPage(continuation: String?): HistoryPage? {
            requests++
            val pages = days.flatMap { (d, ids) -> ids.map { it to HistoryNote(today - d, "t-$it") } }.chunked(size)
            val i = continuation?.toInt() ?: 0
            if (i == failsAt) return null
            val page = pages.getOrElse(i) { emptyList() }
            return HistoryPage(page.map { VideoSummary(it.first, "T", "UC", "C") }, if (i + 1 < pages.size) "${i + 1}" else null, page.toMap())
        }
    }

    private class Writer(var answer: ActionResult = ActionResult.Ok) : AccountActions {
        val removed = mutableListOf<Pair<String, String?>>()
        var waiting = emptySet<String>()
        private fun no(): ActionResult = error("not used")
        override suspend fun subscribe(channelId: String) = no()
        override suspend fun unsubscribe(channelId: String) = no()
        override suspend fun rate(videoId: String, rating: VideoRating) = no()
        override suspend fun addToPlaylist(playlistId: String, videoId: String) = no()
        override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = no()
        override suspend fun createPlaylist(title: String) = no() to null
        override suspend fun renamePlaylist(playlistId: String, title: String) = no()
        override suspend fun deletePlaylist(playlistId: String) = no()
        override suspend fun removeFromHistory(videoId: String, token: String?): ActionResult { removed += videoId to token; return answer }
        override fun waitingHistoryRemovals() = waiting
    }

    private val ticking = Ticking(noon)
    private fun service(reads: Days, writer: Writer?, max: Int = 1_000, offset: Int = 0) = AccountHistoryService(reads, db, accounts, settings, ticking, maxEntries = max, actions = writer, utcOffsetMinutes = { offset })
    private fun shown() = AccountWatchedRepository(db, accounts.active.value.id).recent().map { it.videoId }

    @Test fun anEntryStandsOnTheDayYouTubeNamesWhereTheViewerIs() = runBlocking {
        val g = google("UC1")
        service(Days(today, listOf(0 to listOf("a", "b"), 1 to listOf("c"))), null, offset = 330).sync()
        val rows = AccountWatchedRepository(db, g.id).recent()
        assertEquals(listOf("a", "b", "c"), rows.map { it.videoId }, "YouTube's order")
        assertEquals(listOf(0L, 0L, 1L), rows.map { today - (it.seenAt.toEpochMilliseconds() + 330 * 60_000L).floorDiv(86_400_000L) })
        assertEquals("t-a", rows.first().removeToken)
    }

    @Test fun theFirstReadWithDaysGoesPastKnownPagesAndLaterOnesStop() = runBlocking {
        google("UC1")
        service(Pages(listOf(listOf(v("a"), v("b"), v("c"))))).sync()   // stored before Vela knew days
        val reads = Days(today, listOf(0 to listOf("a"), 1 to listOf("b"), 2 to listOf("c")), size = 1)
        service(reads, null).sync(); assertEquals(3, reads.requests)
        service(reads, null).sync(); assertEquals(5, reads.requests, "today again, and the page that shows today is over")
    }

    @Test fun aKnownVideoWatchedAgainDoesNotHideTheNewOnesBelowIt() = runBlocking {
        google("UC1")
        val reads = Days(today, listOf(3 to listOf("old1", "old2")), size = 2)
        service(reads, null).sync()
        reads.days = listOf(0 to listOf("old2", "n1", "n2", "n3"), 1 to listOf("n4", "n5"), 3 to listOf("old1"))
        service(reads, null).sync()
        assertEquals(listOf("old2", "n1", "n2", "n3", "n4", "n5", "old1"), shown())
    }

    @Test fun whatAFailedReadDidNotReachIsReadByTheNextOne() = runBlocking {
        google("UC1")
        val reads = Days(today, listOf(3 to listOf("old1", "old2")), size = 2)
        service(reads, null).sync()
        reads.days = listOf(0 to listOf("n1", "n2", "n3", "n4", "n5"), 3 to listOf("old1", "old2"))
        reads.failsAt = 1
        assertEquals(HistorySyncStatus.Failed, service(reads, null).sync()); assertEquals(listOf("n1", "n2", "old1", "old2"), shown())
        reads.failsAt = null
        service(reads, null).sync()
        assertEquals(listOf("n1", "n2", "n3", "n4", "n5", "old1", "old2"), shown())
    }

    @Test fun gapsLeftByAnEarlierVersionAreFilledOnce() = runBlocking {
        val g = google("UC1")
        val reads = Days(today, listOf(1 to listOf("a", "b"), 2 to listOf("c", "d"), 3 to listOf("e")), size = 2)
        service(reads, null).sync()
        AccountWatchedRepository(db, g.id).delete("d")
        com.greenaltambe.vela.data.SqlDelightSettingsStore(db).put("history.accountSync.days.${g.id}", com.greenaltambe.vela.core.settings.SettingLayer.Global, "true") // what 0.9.4 stored
        service(reads, null).sync(); assertEquals(listOf("a", "b", "c", "d", "e"), shown())
        reads.requests = 0; service(reads, null).sync(); assertEquals(2, reads.requests, "and then it stops early again")
    }

    @Test fun loadOlderReadsOnFromWhereTheLimitStoppedAndKeepsTheOrder() = runBlocking {
        google("UC1")
        val reads = Days(today, listOf(0 to listOf("a", "b"), 1 to listOf("c", "d", "e"), 2 to listOf("a", "f")), size = 2)
        val svc = service(reads, null, max = 4)
        assertFalse(svc.hasOlder(), "nothing was read yet")
        svc.sync(); assertEquals(listOf("a", "b", "c", "d"), shown()); assertTrue(svc.hasOlder())
        svc.loadOlder()
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), shown(), "a stays on the day it was watched last"); assertFalse(svc.hasOlder())
        svc.sync(); assertFalse(svc.hasOlder(), "reading the newest again changes nothing about that")
    }

    @Test fun loadOlderFindsItsPlaceAgainWhenYouTubeForgotIt() = runBlocking {
        val g = google("UC1")
        val reads = Days(today, listOf(0 to listOf("a", "b"), 1 to listOf("c", "d"), 2 to listOf("e")), size = 1)
        val svc = service(reads, null, max = 2); svc.sync()
        com.greenaltambe.vela.data.SqlDelightSettingsStore(db).put("history.accountSync.older.${g.id}", com.greenaltambe.vela.core.settings.SettingLayer.Global, "99")
        svc.loadOlder(); assertEquals(listOf("a", "b", "c", "d"), shown()); assertTrue(svc.hasOlder())
        reads.failsAt = 4
        assertEquals(HistorySyncStatus.Failed, svc.loadOlder()); assertEquals(listOf("a", "b", "c", "d"), shown())
    }

    @Test fun aRemovalTheAppDidNotLiveToCarryOutIsCarriedOutAtTheNextStart() = runBlocking {
        val g = google("UC1")
        val here = com.greenaltambe.vela.data.HistoryLibrary(db, g.id)
        here.markWatched("a", "UC", "T", 1_000, noon - 1.hours); here.markWatched("b", "UC", "T", 1_000, noon - 1.hours)
        val writer = Writer(); val reads = Days(today, listOf(0 to listOf("a", "b", "c")))
        val first = service(reads, writer); first.sync()
        first.noteRemovals(listOf("a", "b", "c")); first.forgetRemovals(listOf("c"))
        settings.set(Settings.historyAccountSync, AccountHistorySync.MANUAL)
        service(reads, writer).syncIfDue(HistorySyncTrigger.PERIODIC); assertTrue(writer.removed.isEmpty(), "it may still be undone")
        ticking.now += 1.hours
        here.markWatched("b", "UC", "T", 1_000, ticking.now) // watched again before the app got to it
        service(reads, writer).syncIfDue(HistorySyncTrigger.START)
        assertEquals(listOf("a"), writer.removed.map { it.first }); assertEquals(setOf("b"), here.watchedVideoIds()); assertEquals(listOf("b", "c"), shown())
        writer.removed.clear(); service(reads, writer).syncIfDue(HistorySyncTrigger.START); assertTrue(writer.removed.isEmpty(), "once")
    }

    @Test fun anAccountAddedAgainIsReadInFull() = runBlocking {
        val g = google("UC1")
        val reads = Days(today, listOf(0 to listOf("a"), 1 to listOf("b"), 2 to listOf("c")), size = 1)
        service(reads, null).sync()
        accounts.remove(g.id); google("UC1")
        service(reads, null).sync(); assertEquals(listOf("a", "b", "c"), shown())
    }

    @Test fun aVideoRemovedOnYouTubeLeavesTheListOnlyWhenItsDayWasReadToTheEnd() = runBlocking {
        google("UC1")
        val reads = Days(today, listOf(0 to listOf("a", "b"), 1 to listOf("c", "d"), 2 to listOf("e")), size = 3)
        service(reads, null).sync(); assertEquals(listOf("a", "b", "c", "d", "e"), shown())
        reads.days = listOf(0 to listOf("a", "x"), 1 to listOf("c"), 2 to listOf("e")) // b and d are gone; the first page ends inside yesterday
        service(reads, null).sync()
        assertEquals(listOf("a", "x", "c", "d", "e"), shown(), "yesterday was not read to its end, so nothing is said about d")
    }

    @Test fun removingTellsYouTubeAndAPageThatIsBehindDoesNotBringItBack() = runBlocking {
        google("UC1")
        val reads = Days(today, listOf(0 to listOf("a", "b")))
        val writer = Writer(); val svc = service(reads, writer)
        assertFalse(svc.removesOnYouTube(), "nothing was read yet"); assertNull(svc.remove(listOf("a"))); assertTrue(writer.removed.isEmpty())
        svc.sync(); assertTrue(svc.removesOnYouTube())
        assertNull(svc.remove(listOf("a", "elsewhere")))
        assertEquals(listOf<Pair<String, String?>>("a" to "t-a"), writer.removed, "a video YouTube never listed is not looked for")
        assertEquals(listOf("b"), shown())
        svc.sync(); assertEquals(listOf("b"), shown(), "the page still listed it")
        ticking.now += 1.hours; svc.sync()
        assertEquals(listOf("a", "b"), shown(), "still there an hour later: it was watched again")
        writer.waiting = setOf("a"); svc.remove(listOf("a")); ticking.now += 5.hours; svc.sync()
        assertEquals(listOf("b"), shown(), "a removal that still waits is not undone by a read")
    }

    @Test fun aRemovalYouTubeRefusesBringsTheVideoBackAndSaysWhy() = runBlocking {
        google("UC1")
        val svc = service(Days(today, listOf(0 to listOf("a", "b"))), Writer(ActionResult.Failed("No.")))
        svc.sync()
        assertEquals("No.", svc.remove(listOf("a"))); assertEquals(listOf("a", "b"), shown())
    }

    @Test fun aWatchVelaReportedIsLookedForOnYouTube() = runBlocking {
        google("UC1"); settings.set(Settings.accountReportActivity, true)
        val writer = Writer(); val svc = service(Days(today, listOf(0 to listOf("a"))), writer); svc.sync()
        svc.remove(listOf("watched-here"))
        assertEquals(listOf<Pair<String, String?>>("watched-here" to null), writer.removed)
    }

    @Test fun clearingEmptiesTheListHereAndOnlyNewWatchesComeBack() = runBlocking {
        val g = google("UC1")
        val writer = Writer(); val reads = Days(today, listOf(0 to listOf("a", "b"), 1 to listOf("c")))
        val svc = service(reads, writer); svc.sync(); svc.clearHere()
        assertTrue(shown().isEmpty()); assertTrue(writer.removed.isEmpty(), "YouTube keeps its history")
        assertTrue(AccountWatchedRepository(db, g.id).percents().isEmpty(), "and nothing counts as watched")
        reads.days = listOf(0 to listOf("n", "a", "b"), 1 to listOf("c")); svc.sync()
        assertEquals(listOf("n"), shown())
    }
}
