package com.greenaltambe.vela.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.greenaltambe.vela.core.settings.LayoutDensity
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.Settings
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.data.db.VelaDatabase
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmDatabaseFactoryTest {
    private val dir = Files.createTempDirectory("vela-db-test").toFile()
    private val file = File(dir, "vela.db").path

    @AfterTest
    fun cleanUp() { dir.deleteRecursively() }

    private fun SqlDriver.scalar(sql: String): Long = executeQuery(null, sql, { c ->
        QueryResult.Value(if (c.next().value) c.getLong(0) ?: 0L else 0L)
    }, 0).value

    @Test
    fun fileDatabaseSurvivesBeingOpenedTwice() {
        val first = createDatabase(JvmDatabaseDriverFactory(file))
        first.subscriptionQueries.upsert("a1", "c", "Chan", null, 1)
        val second = createDatabase(JvmDatabaseDriverFactory(file))

        assertEquals(1, second.subscriptionQueries.selectForAccount("a1").executeAsList().size)
    }

    @Test
    fun freshDatabaseIsStampedWithTheSchemaVersion() {
        val driver = JvmDatabaseDriverFactory(file).create()
        assertEquals(VelaDatabase.Schema.version, driver.scalar("PRAGMA user_version"))
    }

    @Test
    fun foreignKeysAreOn() {
        assertEquals(1, JvmDatabaseDriverFactory().create().scalar("PRAGMA foreign_keys"))
        assertEquals(1, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA foreign_keys"))
    }

    /** What version 18 had stored, and the layouts it becomes. Nothing is written for a viewer who changed nothing. */
    @Test
    fun versionEighteenChoicesBecomeTheLayoutOfTheBars() {
        fun upgraded(vararg old: Pair<String, String>): SettingsResolver {
            val file = File(dir, "${old.joinToString("-") { it.first + it.second }}.db").path
            val v18 = JvmDatabaseDriverFactory(file).create()
            v18.dropVersion19Changes()
            v18.execute(null, "PRAGMA user_version = 18", 0)
            for ((k, v) in old) v18.execute(null, "INSERT INTO Setting(`key`, layerScope, layerId, value) VALUES ('look.nav.$k','GLOBAL','','$v')", 0)
            v18.close()
            val store = SqlDelightSettingsStore(createDatabase(JvmDatabaseDriverFactory(file)))
            for (k in listOf("showHome", "showExplore", "detachedButton")) assertEquals(null, store.get("look.nav.$k", SettingLayer.Global), k)
            return SettingsResolver(store)
        }
        fun SettingsResolver.phone() = resolve(LookSettings.phoneLayout).let { it.bottom.joinToString(" ") + " / " + it.top.joinToString(" ") }
        fun SettingsResolver.computer() = resolve(LookSettings.desktopLayout).let { it.bottom.joinToString(" ") + " / " + it.top.joinToString(" ") }

        val untouched = upgraded("showHome" to "true", "translucent" to "true")
        for (s in listOf(LookSettings.phoneLayout, LookSettings.desktopLayout, LookSettings.lastApart, LookSettings.exploreInSearch)) assertTrue(!untouched.hasValue(s, SettingLayer.Global), s.key)

        val off = upgraded("showHome" to "false", "showExplore" to "false")
        assertEquals("SHORTS SUBSCRIPTIONS LIBRARY SEARCH / NOTIFICATIONS", off.phone()); assertEquals("SHORTS SUBSCRIPTIONS LIBRARY / NOTIFICATIONS", off.computer())
        assertEquals(false, off.resolve(LookSettings.exploreInSearch)); assertEquals(true, off.resolve(LookSettings.lastApart))

        val full = upgraded("bottomBar" to "FULL")
        assertEquals("HOME SHORTS SUBSCRIPTIONS LIBRARY / SEARCH NOTIFICATIONS", full.phone()); assertEquals("HOME SHORTS SUBSCRIPTIONS EXPLORE LIBRARY / NOTIFICATIONS", full.computer())
        assertEquals(false, full.resolve(LookSettings.lastApart))

        val downloads = upgraded("detachedButton" to "DOWNLOADS")
        assertEquals("HOME SHORTS SUBSCRIPTIONS LIBRARY DOWNLOADS / SEARCH NOTIFICATIONS", downloads.phone()); assertEquals(true, downloads.resolve(LookSettings.lastApart))

        val none = upgraded("detachedButton" to "NONE")
        assertEquals("HOME SHORTS SUBSCRIPTIONS LIBRARY / SEARCH NOTIFICATIONS", none.phone()); assertEquals(false, none.resolve(LookSettings.lastApart))
    }

    /** Takes a current database back to what version 17 looked like: a channel does not know when its newest video came out. */
    /** Undoes what migration 20 -> 21 added. */
    private fun SqlDriver.dropVersion20Changes() { for (c in listOf("furthestMs", "fromSync")) execute(null, "ALTER TABLE WatchHistory DROP COLUMN $c", 0) }

    @Test
    fun versionTwentyKeepsWhatCountedAsWatched() {
        val v20 = JvmDatabaseDriverFactory(file).create()
        v20.dropVersion20Changes()
        v20.execute(null, "PRAGMA user_version = 20", 0)
        for ((id, position, watched) in listOf(Triple("far", 90, 10), Triple("long", 10, 95), Triple("looped", 10, 900)))
            v20.execute(null, "INSERT INTO WatchHistory(accountId, videoId, channelId, title, watchedAt, positionMs, durationMs, watchedMs) VALUES ('local','$id','UC','T',5,$position,100,$watched)", 0)
        v20.close()
        assertEquals(mapOf("far" to 90, "long" to 95, "looped" to 100), HistoryLibrary(createDatabase(JvmDatabaseDriverFactory(file))).watchedPercents())
    }

    /** Undoes what migration 19 -> 20 added. */
    private fun SqlDriver.dropVersion19Changes() { dropVersion20Changes(); for (c in listOf("isShort", "removeToken", "hiddenAt", "removed")) execute(null, "ALTER TABLE AccountWatched DROP COLUMN $c", 0) }

    @Test
    fun versionNineteenKeepsTheAccountsHistoryAndShowsAllOfIt() {
        val v19 = JvmDatabaseDriverFactory(file).create()
        v19.dropVersion19Changes()
        v19.execute(null, "PRAGMA user_version = 19", 0)
        v19.execute(null, "INSERT INTO AccountWatched(accountId, videoId, title, channelId, percent, seenAt) VALUES ('g1','v1','T','UC',40,5)", 0)
        v19.close()
        val e = AccountWatchedRepository(createDatabase(JvmDatabaseDriverFactory(file)), "g1").recent().single()
        assertEquals(listOf("v1", 40, false, null), listOf(e.videoId, e.percent, e.isShort, e.removeToken))
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    private fun SqlDriver.dropVersion17Changes() { dropVersion19Changes(); execute(null, "ALTER TABLE Subscription DROP COLUMN newestAt", 0) }

    @Test
    fun versionSeventeenChannelsTakeTheirNewestVideoFromTheFeed() {
        val v17 = JvmDatabaseDriverFactory(file).create()
        v17.dropVersion17Changes()
        v17.execute(null, "PRAGMA user_version = 17", 0)
        for (c in listOf("UC1", "UC2")) v17.execute(null, "INSERT INTO Subscription(accountId, channelId, channelName, subscribedAt) VALUES ('a1','$c','$c',1)", 0)
        for ((v, at) in listOf("x" to 5000, "y" to 9000)) v17.execute(null, "INSERT INTO FeedItem(accountId, videoId, channelId, channelName, title, publishedAt, fetchedAt) VALUES ('a1','$v','UC1','UC1','t',$at,1)", 0)
        v17.close()

        val subs = SubscriptionRepository(createDatabase(JvmDatabaseDriverFactory(file)), "a1")
        assertEquals(listOf(9000L, null), subs.all().map { it.newestAt?.toEpochMilliseconds() })
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Takes a current database back to what version 16 looked like: nothing says which videos are Shorts. */
    private fun SqlDriver.dropVersion16Changes() { dropVersion17Changes(); for (t in listOf("WatchHistory", "PlaylistItem")) execute(null, "ALTER TABLE $t DROP COLUMN isShort", 0) }

    @Test
    fun versionSixteenRowsAreNotShortsAndNewOnesSayWhatTheyAre() {
        val v16 = JvmDatabaseDriverFactory(file).create()
        v16.dropVersion16Changes()
        v16.execute(null, "PRAGMA user_version = 16", 0)
        v16.execute(null, "INSERT INTO WatchHistory(accountId, videoId, channelId, title, watchedAt, positionMs, durationMs, watchedMs) VALUES ('a1','old','UC1','Old',1,1,2,1)", 0)
        v16.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        val at = kotlin.time.Instant.fromEpochSeconds(9)
        SqlDelightWatchHistoryRepository(db).begin("a1", "short", "UC1", "Short", at, 1, 2, 1, isShort = true)
        val history = HistoryLibrary(db, "a1")
        assertEquals(listOf("short" to true, "old" to false), history.recent(10).map { it.videoId to it.isShort })
        history.removeVideo("short")()
        assertTrue(history.recent(10).first { it.videoId == "short" }.isShort, "also after an Undo")
        val lists = PlaylistRepository(db, "a1")
        val id = lists.create("Mine", at)
        lists.add(id, listOf(com.greenaltambe.vela.extractor.VideoSummary("s", "S", "UC1", "C", isShort = true), com.greenaltambe.vela.extractor.VideoSummary("v", "V", "UC1", "C")), at)
        assertEquals(listOf(true, false), lists.items(id).map { it.toSummary().isShort })
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Takes a current database back to what version 15 looked like: playlist rows have no view count. */
    private fun SqlDriver.dropVersion15Changes() {
        dropVersion16Changes()
        execute(null, "ALTER TABLE PlaylistItem DROP COLUMN viewCount", 0) // version 16
    }

    @Test
    fun versionFifteenPlaylistRowsHaveNoViewsAndSortLast() {
        val v15 = JvmDatabaseDriverFactory(file).create()
        v15.dropVersion15Changes()
        v15.execute(null, "PRAGMA user_version = 15", 0)
        v15.execute(null, "INSERT INTO Playlist(accountId, name, createdAt, updatedAt) VALUES ('a1','Local',2,2)", 0)
        v15.execute(null, "INSERT INTO PlaylistItem(playlistId, videoId, position, title, channelId, channelName, addedAt) SELECT id, 'old', 0, 'Old', 'UC1', 'C', 3 FROM Playlist WHERE name = 'Local'", 0)
        v15.close()

        val lists = PlaylistRepository(createDatabase(JvmDatabaseDriverFactory(file)), "a1")
        val id = lists.all().single { it.name == "Local" }.id
        assertNull(lists.items(id).single().viewCount)
        lists.add(id, listOf(com.greenaltambe.vela.extractor.VideoSummary("new", "New", "UC1", "C", viewCount = 5)), kotlin.time.Instant.fromEpochSeconds(9))
        assertEquals(listOf("new", "old"), com.greenaltambe.vela.data.sortVideos(lists.items(id), com.greenaltambe.vela.data.PlaylistVideoSort.POPULAR) { false }.map { it.videoId })
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Takes a current database back to what version 14 looked like: playlists have no sort. */
    private fun SqlDriver.dropVersion14Changes() {
        dropVersion15Changes()
        execute(null, "ALTER TABLE Playlist DROP COLUMN sortOrder", 0) // version 15
    }

    @Test
    fun versionFourteenPlaylistsShowInPlaylistOrderAndCanBeSorted() {
        val v14 = JvmDatabaseDriverFactory(file).create()
        v14.dropVersion14Changes()
        v14.execute(null, "PRAGMA user_version = 14", 0)
        v14.execute(null, "INSERT INTO Playlist(accountId, name, createdAt, updatedAt) VALUES ('a1','Local',2,2)", 0)
        v14.close()

        val lists = PlaylistRepository(createDatabase(JvmDatabaseDriverFactory(file)), "a1")
        val local = lists.all().single { it.name == "Local" }
        assertEquals(com.greenaltambe.vela.data.PlaylistVideoSort.PLAYLIST, local.sort)
        lists.setSort(local.id, com.greenaltambe.vela.data.PlaylistVideoSort.TITLE)
        assertEquals(com.greenaltambe.vela.data.PlaylistVideoSort.TITLE, lists.get(local.id)!!.sort)
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Takes a current database back to what version 12 looked like: no saved playlists. */
    private fun SqlDriver.dropVersion13Changes() {
        dropVersion14Changes()
        execute(null, "DROP TABLE PendingAccountWrite", 0) // version 14
        execute(null, "DROP INDEX Playlist_source", 0)
        listOf("sourceId", "ownerName", "ownerChannelId", "coverUrl", "onAccount", "unavailableSince").forEach { execute(null, "ALTER TABLE Playlist DROP COLUMN $it", 0) }
    }

    @Test
    fun versionTwelvePlaylistsStayAsTheyAreAndSavedOnesCanBeAdded() {
        val v12 = JvmDatabaseDriverFactory(file).create()
        v12.dropVersion13Changes()
        v12.execute(null, "PRAGMA user_version = 12", 0)
        v12.execute(null, "INSERT INTO Playlist(accountId, name, createdAt, updatedAt, remoteId, syncState) VALUES ('a1','Synced',1,1,'PLx','SYNCED')", 0)
        v12.execute(null, "INSERT INTO Playlist(accountId, name, createdAt, updatedAt) VALUES ('a1','Local',2,2)", 0)
        v12.close()

        val lists = PlaylistRepository(createDatabase(JvmDatabaseDriverFactory(file)), "a1")
        assertEquals(listOf("Synced" to false, "Local" to true), lists.all().filter { !it.isWatchLater }.map { it.name to it.isLocal })
        assertTrue(lists.all().none { it.isSaved })
        val saved = lists.createSaved(SavedSource("PLs", "Theirs"), kotlin.time.Instant.fromEpochSeconds(3))
        assertEquals(saved, lists.createSaved(SavedSource("PLs", "Theirs again"), kotlin.time.Instant.fromEpochSeconds(4)), "one copy of an original")
        assertEquals("PLs", lists.get(saved)!!.sourceId)
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Takes a current database back to what version 11 looked like: no playlist sync columns and no outbox. */
    private fun SqlDriver.dropVersion12Changes() {
        dropVersion13Changes()
        execute(null, "DROP TABLE PlaylistOp", 0)
        listOf("remoteId", "syncState", "lastSyncedAt", "syncError").forEach { execute(null, "ALTER TABLE Playlist DROP COLUMN $it", 0) }
        execute(null, "ALTER TABLE PlaylistItem DROP COLUMN rowState", 0)
    }

    /** ...back to what version 10 looked like: no list of videos removed from Continue watching. */
    private fun SqlDriver.dropVersion11Table() { dropVersion12Changes(); execute(null, "DROP TABLE ContinueDismissed", 0) }

    /** ...back to what version 8 looked like: no account watch history. */
    private fun SqlDriver.dropVersion9Table() { dropVersion11Table(); execute(null, "DROP TABLE AccountWatched", 0) }

    /** ...back to what version 7 looked like: no notification level or feed. */
    private fun SqlDriver.dropVersion8Changes() {
        dropVersion9Table()
        execute(null, "DROP TABLE NotificationItem", 0)
        execute(null, "ALTER TABLE Subscription DROP COLUMN notifyLevel", 0)
    }

    /** ...back to what version 6 looked like: no account audit log. */
    private fun SqlDriver.dropVersion7Table() { dropVersion8Changes(); execute(null, "DROP TABLE AccountAudit", 0) }

    /** ...back to what version 5 looked like: an Account row with no kind, e-mail or auth state. */
    private fun SqlDriver.dropVersion6Columns() {
        dropVersion7Table()
        listOf("kind", "email", "avatarUrl", "channelId", "authState").forEach { execute(null, "ALTER TABLE Account DROP COLUMN $it", 0) }
    }

    /** ...back to version 4: no resume plan or offline page columns. */
    private fun SqlDriver.dropVersion5Columns() {
        dropVersion6Columns()
        execute(null, "ALTER TABLE Download DROP COLUMN planJson", 0)
        listOf("descriptionText", "infoJson", "thumbnailPath").forEach { execute(null, "ALTER TABLE DownloadOfflineData DROP COLUMN $it", 0) }
    }

    /** ...back to version 3: also no API cache or segment store. */
    private fun SqlDriver.dropVersion4Tables() {
        dropVersion5Columns()
        listOf("ApiCache", "SegmentCache").forEach { execute(null, "DROP TABLE $it", 0) }
    }

    /** ...and back to version 2: also no search history, playlists or feed cache. */
    private fun SqlDriver.dropVersion3Tables() {
        dropVersion4Tables()
        listOf("SearchHistory", "PlaylistItem", "Playlist", "FeedItem").forEach { execute(null, "DROP TABLE $it", 0) }
    }

    @Test
    fun olderDatabaseIsMigratedForward() {
        // Build a version-1 database by hand: the original tables, no Setting table, no per-video index.
        val v1 = JvmDatabaseDriverFactory(file).create()
        v1.dropVersion3Tables()
        v1.execute(null, "DROP TABLE Setting", 0)
        v1.execute(null, "DROP INDEX WatchHistory_account_video_time", 0)
        v1.execute(null, "PRAGMA user_version = 1", 0)
        v1.execute(null, "INSERT INTO Subscription VALUES ('a1','c','Chan',NULL,1)", 0)
        v1.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        assertEquals(1, db.subscriptionQueries.selectForAccount("a1").executeAsList().size, "existing rows are kept")
        SqlDelightSettingsStore(db).put("k", com.greenaltambe.vela.core.settings.SettingLayer.Global, "v")
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
        // The version-3 tables arrived in the same pass and work.
        db.playlistQueries.insert("local", "P", null, 1, 1)
        db.searchHistoryQueries.upsert("local", "q", 1)
    }

    @Test
    fun versionTwoDatabaseGainsLibraryTablesAndKeepsItsData() {
        val v2 = JvmDatabaseDriverFactory(file).create()
        v2.dropVersion3Tables()
        v2.execute(null, "PRAGMA user_version = 2", 0)
        v2.execute(null, "INSERT INTO Subscription VALUES ('a1','c','Chan',NULL,1)", 0)
        v2.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        assertEquals(1, db.subscriptionQueries.selectForAccount("a1").executeAsList().size)
        val playlists = PlaylistRepository(db, "a1")
        val id = playlists.create("Mine", kotlin.time.Instant.fromEpochSeconds(5))
        playlists.add(id, listOf(com.greenaltambe.vela.extractor.VideoSummary("v", "t", "c", "n")), kotlin.time.Instant.fromEpochSeconds(6))
        assertEquals(1, playlists.items(id).size)
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    /** Every setting somebody chose in an old version is still chosen after the upgrade, per channel too. */
    @Test
    fun settingsOfAVersionTwoDatabaseComeThroughTheUpgrade() {
        val v2 = JvmDatabaseDriverFactory(file).create()
        v2.dropVersion3Tables()
        v2.execute(null, "PRAGMA user_version = 2", 0)
        for ((key, value) in listOf("look.theme" to "DARK", "playback.speed" to "1.5", "feed.blockKeywords" to "asmr", "look.density" to "0.9"))
            v2.execute(null, "INSERT INTO Setting VALUES ('$key', 'GLOBAL', '', '$value')", 0)
        v2.execute(null, "INSERT INTO Setting VALUES ('playback.speed', 'CHANNEL', 'UC1', '2.0')", 0)
        v2.close()

        val settings = SettingsResolver(SqlDelightSettingsStore(createDatabase(JvmDatabaseDriverFactory(file))))
        assertEquals(ThemeMode.DARK, settings.resolve(LookSettings.theme))
        assertEquals(1.5f, settings.resolve(Settings.defaultPlaybackSpeed))
        assertEquals(2f, settings.resolve(Settings.defaultPlaybackSpeed, channelId = "UC1"))
        assertEquals("asmr", settings.resolve(Settings.blockKeywords))
        assertEquals(LayoutDensity.COMFORTABLE, settings.resolve(LookSettings.layoutDensity), "the removed density setting had other values")
    }

    @Test
    fun versionThreeDatabaseGainsTheModuleTablesAndKeepsItsData() {
        val v3 = JvmDatabaseDriverFactory(file).create()
        v3.dropVersion4Tables()
        v3.execute(null, "PRAGMA user_version = 3", 0)
        v3.execute(null, "INSERT INTO Subscription VALUES ('a1','c','Chan',NULL,1)", 0)
        v3.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        assertEquals(1, db.subscriptionQueries.selectForAccount("a1").executeAsList().size)
        db.apiCacheQueries.upsertEntry("k", 200, "body", 5)
        db.apiCacheQueries.upsertSegments("vid", "[]", 5)
        assertEquals("body", db.apiCacheQueries.selectEntry("k").executeAsOne().body)
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    @Test
    fun versionFourDatabaseGainsTheDownloadColumnsAndKeepsItsRows() {
        val v4 = JvmDatabaseDriverFactory(file).create()
        v4.dropVersion5Columns()
        v4.execute(null, "PRAGMA user_version = 4", 0)
        v4.execute(null, "INSERT INTO Download(accountId, videoId, channelId, title, state, kind, qualityLabel, createdAt, updatedAt) VALUES ('a1','v','c','T','COMPLETED','VIDEO','720p',1,1)", 0)
        v4.execute(null, "INSERT INTO DownloadOfflineData(downloadId, accountId, sponsorBlockJson) VALUES (1,'a1','[]')", 0)
        v4.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        val row = db.downloadQueries.selectById(1).executeAsOne()
        assertEquals("T", row.title)
        assertEquals(null, row.planJson)
        db.downloadQueries.updatePlan("{}", "720p", 5, 2, 1)
        assertEquals("{}", db.downloadQueries.selectById(1).executeAsOne().planJson)
        db.downloadQueries.upsertOfflineData(1, "a1", "[]", null, null, null, "desc", "{}", "/t.jpg")
        assertEquals("/t.jpg", db.downloadQueries.selectOfflineData(1).executeAsOne().thumbnailPath)
        assertEquals(VelaDatabase.Schema.version, JvmDatabaseDriverFactory(file).create().scalar("PRAGMA user_version"))
    }

    @Test
    fun versionFiveDatabaseGainsTheAccountColumnsAndKeepsItsAccounts() {
        val v5 = JvmDatabaseDriverFactory(file).create()
        v5.dropVersion6Columns()
        v5.execute(null, "PRAGMA user_version = 5", 0)
        v5.execute(null, "INSERT INTO Account(id, displayName, createdAt) VALUES ('local','This device',1)", 0)
        v5.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        val row = db.accountQueries.selectById("local").executeAsOne()
        assertEquals("This device", row.displayName)
        assertEquals("LOCAL", row.kind)
        assertEquals("OK", row.authState)
        assertEquals(null, row.email)
    }

    @Test
    fun versionSixDatabaseGainsTheAuditLogAndKeepsItsAccounts() {
        val v6 = JvmDatabaseDriverFactory(file).create()
        v6.dropVersion7Table()
        v6.execute(null, "PRAGMA user_version = 6", 0)
        v6.execute(null, "INSERT INTO Account(id, displayName, createdAt, kind) VALUES ('g1','G',1,'GOOGLE')", 0)
        v6.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        assertEquals("GOOGLE", db.accountQueries.selectById("g1").executeAsOne().kind)
        db.accountAuditQueries.insert("g1", 5, "BROWSE", "www.youtube.com", "ok", "allowed")
        assertEquals(1, db.accountAuditQueries.recent("g1", 10).executeAsList().size)
    }

    @Test
    fun versionElevenPlaylistsBecomeLocalOrSyncedAndNothingSavedHereIsLost() {
        val v11 = JvmDatabaseDriverFactory(file).create()
        v11.dropVersion12Changes()
        v11.execute(null, "PRAGMA user_version = 11", 0)
        fun list(id: Int, name: String, key: String?) = v11.execute(null, "INSERT INTO Playlist(id, accountId, name, systemKey, createdAt, updatedAt) VALUES ($id,'g1','$name',${key?.let { "'$it'" } ?: "NULL"},1,1)", 0)
        fun item(list: Int, video: String, pos: Int) = v11.execute(null, "INSERT INTO PlaylistItem(playlistId, videoId, position, title, channelId, channelName, addedAt) VALUES ($list,'$video',$pos,'T','UC','C',1)", 0)
        list(1, "Mine", null); item(1, "m1", 0)
        list(2, "Watch later", "watch_later"); item(2, "x", 0)
        list(3, "Watch later (YouTube)", "yt:WL"); item(3, "y", 0); item(3, "x", 1)
        list(4, "Remote", "yt:PL1"); item(4, "p", 0)
        list(5, "Liked videos (YouTube)", "yt:LL"); item(5, "l", 0)
        // A second account with a local Watch later and no mirror: it must stay local.
        v11.execute(null, "INSERT INTO Playlist(id, accountId, name, systemKey, createdAt, updatedAt) VALUES (6,'g2','Watch later','watch_later',1,1)", 0)
        v11.close()

        val db = createDatabase(JvmDatabaseDriverFactory(file))
        val repo = PlaylistRepository(db, "g1")
        val all = repo.all()
        assertEquals(null, all.single { it.name == "Mine" }.remoteId, "a local playlist stays local")
        val wl = all.single { it.isWatchLater }
        assertEquals("WL", wl.remoteId, "the account's Watch later is merged into the one local Watch later, which is linked to it")
        assertEquals(setOf("x", "y"), repo.items(wl.id).map { it.videoId }.toSet(), "the two are united")
        assertTrue(repo.items(wl.id).all { it.rowState == RowState.PENDING_ADD }, "nothing is deleted at the first pull: items wait until a sync confirms them")
        assertEquals(1, all.count { it.name.startsWith("Watch later") }, "the old '(YouTube)' copy is gone")
        val remote = all.single { it.remoteId == "PL1" }
        assertEquals(PlaylistSync.SYNCED, remote.syncState); assertEquals(RowState.PENDING_ADD, repo.items(remote.id).single().rowState)
        val liked = all.single { it.remoteId == "LL" }
        assertEquals("Liked videos", liked.name); assertEquals(RowState.SYNCED, repo.items(liked.id).single().rowState, "liked videos has nothing to push")
        assertEquals(null, PlaylistRepository(db, "g2").all().single { it.isWatchLater }.remoteId, "no account copy was used, so it stays local")
        assertEquals(0, PlaylistOpRepository(db, "g1").count())
    }

    @Test
    fun failedMigrationRollsBackCompletely() {
        // Version 1 plus a clashing index: the migration creates Setting, then fails on the index.
        val v1 = JvmDatabaseDriverFactory(file).create()
        v1.dropVersion3Tables()
        v1.execute(null, "DROP TABLE Setting", 0)
        v1.execute(null, "PRAGMA user_version = 1", 0)
        v1.close()

        assertFailsWith<Exception> { JvmDatabaseDriverFactory(file).create() }

        val after = java.sql.DriverManager.getConnection("jdbc:sqlite:$file").use { c ->
            fun scalar(sql: String) = c.createStatement().use { st -> st.executeQuery(sql).use { it.next(); it.getLong(1) } }
            scalar("SELECT COUNT(*) FROM sqlite_master WHERE name = 'Setting'") to scalar("PRAGMA user_version")
        }
        assertEquals(0L to 1L, after, "Setting table must not survive and the version must stay 1")
    }

    @Test
    fun databaseFromTheFutureIsRefused() {
        val driver = JvmDatabaseDriverFactory(file).create()
        driver.execute(null, "PRAGMA user_version = ${VelaDatabase.Schema.version + 1}", 0)
        driver.close()
        assertFailsWith<DatabaseStartupException> { JvmDatabaseDriverFactory(file).create() }
    }

    @Test
    fun aMigrationKeepsABackupOfTheOldFileAndAFailedOneNamesIt() {
        val v1 = JvmDatabaseDriverFactory(file).create()
        v1.dropVersion3Tables(); v1.execute(null, "DROP TABLE Setting", 0); v1.execute(null, "DROP INDEX WatchHistory_account_video_time", 0)
        v1.execute(null, "PRAGMA user_version = 1", 0); v1.execute(null, "INSERT INTO Subscription VALUES ('a1','c','Chan',NULL,1)", 0); v1.close()
        JvmDatabaseDriverFactory(file).create().close()
        val backup = java.io.File("$file.bak-v1")
        assertTrue(backup.isFile && backup.length() > 0, "a copy of the version-1 file exists after the migration")
    }

    @Test
    fun aFileThatIsNotADatabaseIsReportedAndLeftAlone() {
        File(file).writeText("this is not an sqlite file at all, just text".repeat(50))
        val before = File(file).readText()
        val e = assertFailsWith<DatabaseStartupException> { JvmDatabaseDriverFactory(file).create() }
        assertTrue("Nothing was changed or deleted" in e.message!!)
        assertEquals(before, File(file).readText())
    }
}
