package com.greenaltambe.vela.sync

import com.greenaltambe.vela.core.settings.NavLayout
import com.greenaltambe.vela.core.settings.NavTab
import com.greenaltambe.vela.auth.CredentialStore
import com.greenaltambe.vela.auth.InMemorySecretStore
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.data.*
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.Blocklist
import com.greenaltambe.vela.feed.SubscriptionGroups
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

class SyncServiceTest {
    private var t = 1_800_000_000_000L
    private val clock = object : Clock { override fun now(): Instant { t += 1000; return Instant.fromEpochMilliseconds(t) } }
    private val at = Instant.fromEpochMilliseconds(1_700_000_000_000)
    private fun v(id: String) = VideoSummary(id, "T $id", "UC$id", "Chan $id", null, 61)
    private val folder: File = Files.createTempDirectory("vsync").toFile()

    private class Device(val name: String, folder: File, val clock: Clock, code: String) {
        /** How often arriving settings asked the app to read them again. */
        var settingsChanged = 0
        val db = createDatabase(JvmDatabaseDriverFactory())
        val store = SqlDelightSettingsStore(db)
        val blocklist = Blocklist(store)
        val service = SyncService(db, store, CredentialStore(InMemorySecretStore()), null, null, null, blocklist, null, name, clock, backendOverride = { FolderSyncBackend(File(it)) }, onSettingsChanged = { settingsChanged++ }).also {
            it.setFolder(folder.path); it.setCode(code)
        }
    }

    @Test fun theLayoutsAndTheIconChoiceReachTheOtherDeviceAndAreReadAgainAtOnce() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        val onA = com.greenaltambe.vela.core.settings.SettingsResolver(a.store); val onB = com.greenaltambe.vela.core.settings.SettingsResolver(b.store)
        val look = com.greenaltambe.vela.core.settings.LookSettings
        val phone = NavLayout(listOf(NavTab.LIBRARY, NavTab.HOME), listOf(NavTab.SEARCH)); val computer = NavLayout(listOf(NavTab.HOME, NavTab.LIBRARY), emptyList())
        onA.set(look.phoneLayout, phone); onB.set(look.desktopLayout, computer); onA.set(look.railCollapsed, true); onA.set(look.iconTheme, com.greenaltambe.vela.core.settings.IconTheme.PHOSPHOR); onA.set(look.phosphorWeight, com.greenaltambe.vela.core.settings.PhosphorWeight.THIN)
        a.service.syncNow(); b.service.syncNow(); a.service.syncNow()
        // Both travel, so a second phone gets the phone's; neither changes the other.
        for (d in listOf(onA, onB)) { assertEquals(phone, d.resolve(look.phoneLayout)); assertEquals(computer, d.resolve(look.desktopLayout)) }
        assertEquals(false, onB.resolve(look.railCollapsed), "the folded side bar stays on its device")
        assertEquals(com.greenaltambe.vela.core.settings.IconTheme.PHOSPHOR, onB.resolve(look.iconTheme)); assertEquals(com.greenaltambe.vela.core.settings.PhosphorWeight.THIN, onB.resolve(look.phosphorWeight))
        assertTrue(b.settingsChanged > 0, "the app is told to read its settings again")
        val told = b.settingsChanged
        b.service.syncNow()
        assertEquals(told, b.settingsChanged, "and not when nothing arrived")
    }

    @Test fun aRemovalFromContinueWatchingReachesTheOtherDeviceAndSoDoesItsUndo() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        SqlDelightWatchHistoryRepository(a.db).begin(LOCAL_ACCOUNT, "v", "UC", "T", at, 60_000, 600_000, 1)
        a.service.syncNow(); b.service.syncNow()
        fun shelf(d: Device) = HistoryLibrary(d.db).continueWatching().map { it.videoId }
        assertEquals(listOf("v"), shelf(b))

        HistoryLibrary(a.db).dismissContinue("v"); a.service.syncNow(); b.service.syncNow()
        assertEquals(emptyList(), shelf(b))
        assertEquals(1, HistoryLibrary(b.db).recent().size, "the history itself stays")

        HistoryLibrary(b.db).restoreContinue("v"); b.service.syncNow(); a.service.syncNow()
        assertEquals(listOf("v"), shelf(a)); assertEquals(listOf("v"), shelf(b))
    }

    @Test fun ownHomeFeedsTravelWithTheirChangesAndDeletion() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        fun feeds(d: Device) = com.greenaltambe.vela.feed.LocalFeeds(d.store, LOCAL_ACCOUNT)
        feeds(b).save(com.greenaltambe.vela.feed.LocalFeed(name = "Mine on the PC"))
        feeds(a).save(com.greenaltambe.vela.feed.LocalFeed(name = "Chess / endgames", words = listOf("chess", "end game"), include = setOf("UCb", "UCa"), minMinutes = 10))
        a.service.syncNow(); b.service.syncNow(); a.service.syncNow()
        for (d in listOf(a, b)) assertEquals(setOf("Chess / endgames", "Mine on the PC"), feeds(d).all().map { it.name }.toSet())
        val onB = feeds(b).all().single { it.name == "Chess / endgames" }
        assertEquals(listOf("chess", "end game"), onB.words); assertEquals(setOf("UCa", "UCb"), onB.include); assertEquals(10, onB.minMinutes)
        assertEquals(2, feeds(b).all().map { it.id }.toSet().size, "ids stay each device's own")

        feeds(b).save(onB.copy(hideWatched = true)); b.service.syncNow(); a.service.syncNow()
        assertTrue(feeds(a).all().single { it.name == "Chess / endgames" }.hideWatched)
        feeds(a).delete(feeds(a).all().single { it.name == "Chess / endgames" }.id); a.service.syncNow(); b.service.syncNow(); a.service.syncNow()
        for (d in listOf(a, b)) assertEquals(listOf("Mine on the PC"), feeds(d).all().map { it.name })
    }

    @Test fun twoRealDevicesConvergeThroughAnEncryptedFolder() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "aaaa bbbb cccc dddd")
        SubscriptionRepository(a.db).subscribe("UC1", "One", null, at)
        PlaylistRepository(a.db).apply { add(create("Road trip", at), listOf(v("a"), v("b")), at); add(watchLaterId(), listOf(v("w")), at) }
        SubscriptionGroups(a.store, LOCAL_ACCOUNT).create("Music", setOf("UC1"))
        a.blocklist.addKeyword("spoiler")
        SqlDelightWatchHistoryRepository(a.db).also { val id = it.begin(LOCAL_ACCOUNT, "a", "UCa", "T a", at, 42_000, 100_000, 40_000); it.update(id, at, 42_000, 100_000, 40_000) }
        a.store.put("playback.speed", SettingLayer.Global, "1.5")
        a.store.put("downloads.folder", SettingLayer.Global, "/phone/only")
        SubscriptionRepository(b.db).subscribe("UC2", "Two", null, at)

        a.service.syncNow(); b.service.syncNow(); a.service.syncNow()

        assertEquals(setOf("UC1", "UC2"), SubscriptionRepository(b.db).all().map { it.channelId }.toSet())
        assertEquals(setOf("UC1", "UC2"), SubscriptionRepository(a.db).all().map { it.channelId }.toSet())
        val lists = PlaylistRepository(b.db)
        assertEquals(listOf("a", "b"), lists.items(lists.all().single { it.name == "Road trip" }.id).map { it.videoId })
        assertEquals(listOf("w"), lists.items(lists.watchLaterId()).map { it.videoId })
        assertEquals(setOf("UC1"), SubscriptionGroups(b.store, LOCAL_ACCOUNT).groups().single().channelIds)
        assertEquals(listOf("spoiler"), b.blocklist.keywords())
        assertEquals(42_000, HistoryLibrary(b.db).recent().single().positionMs)
        assertEquals("1.5", b.store.get("playback.speed", SettingLayer.Global))
        assertNull(b.store.get("downloads.folder", SettingLayer.Global), "device-specific settings stay home")
        assertTrue(folder.listFiles()!!.none { "UC1" in it.readText(Charsets.ISO_8859_1) }, "the folder holds only ciphertext")

        // a deletion on one device reaches the other, and a stable state stays stable
        SubscriptionRepository(b.db).unsubscribe("UC1"); b.blocklist.removeKeyword("spoiler")
        b.service.syncNow(); a.service.syncNow()
        assertEquals(setOf("UC2"), SubscriptionRepository(a.db).all().map { it.channelId }.toSet())
        assertTrue(a.blocklist.keywords().isEmpty())
        assertTrue(a.service.syncNow() is SyncStatus.Idle)
    }

    private class AccDevice(val name: String, folder: File, clock: Clock, code: String) {
        val db = createDatabase(JvmDatabaseDriverFactory())
        val store = SqlDelightSettingsStore(db)
        val blocklist = Blocklist(store)
        val credentials = CredentialStore(InMemorySecretStore())
        val accounts = com.greenaltambe.vela.auth.AccountManager(db, credentials)
        val service = SyncService(db, store, credentials, null, null, null, blocklist, accounts, name, clock, backendOverride = { FolderSyncBackend(File(it)) }).also {
            it.setFolder(folder.path); it.setCode(code); it.setKind(SyncKind.ACCOUNTS, true)
        }
    }

    @Test fun aSignedInAccountMovesToTheOtherDeviceWithItsOwnData() = runTest {
        val pc = AccDevice("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val phone = AccDevice("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        val acct = pc.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("Test Person", "t@gmail.com", null, "UCtest"), com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SAPISID", "secret-value", ".youtube.com"))))
        SubscriptionRepository(pc.db, acct.id).subscribe("UC1", "One", null, at)
        SubscriptionRepository(pc.db).subscribe("UCLOCAL", "Local one", null, at)     // the local profile stays separate
        pc.service.syncNow(); phone.service.syncNow()
        val got = phone.accounts.get(acct.id)
        assertNotNull(got, "the phone now has the same account id")
        assertTrue(got.isSignedIn)
        assertNotNull(phone.accounts.cookies(acct.id), "the phone received the sign-in")
        assertEquals(acct.id, phone.accounts.active.value.id, "the first Google account on a device becomes the active one")
        assertEquals(listOf("UC1"), SubscriptionRepository(phone.db, acct.id).all().map { it.channelId }, "the account's data followed the account")
        assertEquals(listOf("UCLOCAL"), SubscriptionRepository(phone.db).all().map { it.channelId })
        assertTrue(!folder.listFiles()!!.any { "secret-value" in it.readText(Charsets.ISO_8859_1) }, "the sign-in is only in the encrypted file")
        // nothing is deleted by the account appearing, and it settles
        pc.service.syncNow(); phone.service.syncNow(); pc.service.syncNow()
        assertEquals(listOf("UC1"), SubscriptionRepository(pc.db, acct.id).all().map { it.channelId })
    }

    @Test fun signInIsNotSharedUnlessSwitchedOn() = runTest {
        val pc = AccDevice("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD"); pc.service.setKind(SyncKind.ACCOUNTS, false)
        val phone = AccDevice("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        val acct = pc.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("Test Person", "t@gmail.com", null, "UCtest"), com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SAPISID", "v", ".youtube.com"))))
        pc.service.syncNow(); phone.service.syncNow()
        assertNull(phone.accounts.get(acct.id))
    }

    @Test fun aLocalChangeIsNoticedAndPublishedWithoutAManualSync() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        a.service.syncNow(); b.service.syncNow()
        a.service.checkForChanges()                                   // nothing changed: first call only records the state
        SubscriptionRepository(a.db).subscribe("UC3", "Three", null, at)
        a.service.checkForChanges()                                   // noticed, and published
        b.service.syncNow()
        assertEquals(setOf("UC3"), SubscriptionRepository(b.db).all().map { it.channelId }.toSet())
    }

    @Test fun twoDevicesSyncThroughWebDavAndAFailedTestSaysWhy() = runTest {
        val shared = File(Files.createTempDirectory("dav").toFile().path)
        fun dev(name: String): Pair<SyncService, SqlDelightSettingsStore> {
            val db = createDatabase(JvmDatabaseDriverFactory()); val st = SqlDelightSettingsStore(db)
            val factory = WebDavFactory { url, user, pass -> check(user == "me" && pass == "pw") { "The server rejected the username or password." }; FolderSyncBackend(shared) }
            val svc = SyncService(db, st, CredentialStore(InMemorySecretStore()), null, null, factory, Blocklist(st), null, name, clock)
            return svc to st
        }
        val (a, sa) = dev("Phone"); val (b, sb) = dev("PC")
        assertEquals("The server rejected the username or password.", a.testWebDav("https://x/dav", "me", "bad"))
        assertNull(a.testWebDav("https://x/dav", "me", "pw"))
        for (s in listOf(a, b)) { s.setMode(SyncMode.WEBDAV); s.setWebDav("https://x/dav", "me", "pw"); s.setCode("AAAA-BBBB-CCCC-DDDD") }
        assertTrue(a.config.value.isSetUp)
        sa.put("playback.speed", SettingLayer.Global, "1.5")
        a.syncNow(); b.syncNow()
        assertEquals("1.5", sb.get("playback.speed", SettingLayer.Global))
        a.turnOff()
        assertFalse(a.config.value.isSetUp); assertNull(a.config.value.webDavUrl)
    }

    private fun svc(network: () -> com.greenaltambe.vela.core.network.NetworkType, failing: Boolean = false): SyncService {
        val db = createDatabase(JvmDatabaseDriverFactory()); val st = SqlDelightSettingsStore(db)
        return SyncService(db, st, CredentialStore(InMemorySecretStore()), null, null, null, Blocklist(st), null, "X", clock,
            backendOverride = { if (failing) throw java.io.IOException("server down") else FolderSyncBackend(folder) }, network = network).also { it.setFolder(folder.path); it.setCode("AAAA-BBBB-CCCC-DDDD") }
    }

    @Test fun failuresRetryWithGrowingPausesAndManualDoesNotRetry() = runTest {
        val s = svc({ com.greenaltambe.vela.core.network.NetworkType.UNMETERED }, failing = true)
        assertEquals(30, (s.syncNow() as SyncStatus.Failed).retryInSeconds)
        assertEquals(60, (s.syncNow() as SyncStatus.Failed).retryInSeconds)
        assertEquals(120, (s.syncNow() as SyncStatus.Failed).retryInSeconds)
        s.setFrequency(SyncFrequency.MANUAL)
        assertNull((s.syncNow() as SyncStatus.Failed).retryInSeconds)
    }

    @Test fun offlineAndMobileDataWaitInsteadOfFailingAndTheButtonOverrides() = runTest {
        var net = com.greenaltambe.vela.core.network.NetworkType.OFFLINE
        val s = svc({ net })
        assertTrue(s.syncNow() is SyncStatus.Waiting)
        net = com.greenaltambe.vela.core.network.NetworkType.METERED
        assertTrue(s.syncNow() is SyncStatus.Idle, "mobile data is fine unless Only on Wi-Fi is on")
        s.setWifiOnly(true)
        s.setMode(SyncMode.FOLDER)
        assertTrue(s.syncNow() is SyncStatus.Waiting)
        assertTrue(s.syncNow(manual = true) is SyncStatus.Idle)
    }

    @Test fun oldAutoOffSettingBecomesManual() = runTest {
        val s = svc({ com.greenaltambe.vela.core.network.NetworkType.UNMETERED })
        s.setAuto(false); assertEquals(SyncFrequency.MANUAL, s.config.value.frequency)
        s.setFrequency(SyncFrequency.HOURLY); assertTrue(s.config.value.auto)
    }

    @Test fun aSafetyBackupIsMadeBeforeTheFirstSyncAndFailureStopsTheSync() = runTest {
        val made = mutableListOf<String>()
        val db = createDatabase(JvmDatabaseDriverFactory()); val st = SqlDelightSettingsStore(db)
        val svc = SyncService(db, st, CredentialStore(InMemorySecretStore()), null, null, null, Blocklist(st), null, "X", clock,
            backendOverride = { FolderSyncBackend(folder) }, safetyBackup = { made += it }).also { it.setFolder(folder.path); it.setCode("AAAA-BBBB-CCCC-DDDD") }
        assertTrue(svc.syncNow() is SyncStatus.Idle)
        assertEquals(listOf("first"), made)
        svc.syncNow(); assertEquals(listOf("first"), made, "only the first sync")

        val db2 = createDatabase(JvmDatabaseDriverFactory()); val st2 = SqlDelightSettingsStore(db2)
        val failing = SyncService(db2, st2, CredentialStore(InMemorySecretStore()), null, null, null, Blocklist(st2), null, "Y", clock,
            backendOverride = { FolderSyncBackend(folder) }, safetyBackup = { throw java.io.IOException("disk full") }).also { it.setFolder(folder.path); it.setCode("AAAA-BBBB-CCCC-DDDD") }
        val r = failing.syncNow()
        assertTrue(r is SyncStatus.Failed && "safety backup" in r.message, "$r")
        assertEquals(1, folder.listFiles()!!.count { it.name.endsWith(".vsync") }, "the failing device published nothing")
    }

    @Test fun aLargeIncomingChangeMakesABackupFirst() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        repeat(30) { SubscriptionRepository(a.db).subscribe("UC$it", "C$it", null, at) }
        a.service.syncNow()
        val made = mutableListOf<String>()
        val db = createDatabase(JvmDatabaseDriverFactory()); val st = SqlDelightSettingsStore(db)
        val b = SyncService(db, st, CredentialStore(InMemorySecretStore()), null, null, null, Blocklist(st), null, "PC", clock,
            backendOverride = { FolderSyncBackend(folder) }, safetyBackup = { made += it }).also { it.setFolder(folder.path); it.setCode("AAAA-BBBB-CCCC-DDDD") }
        b.syncNow()
        assertEquals(listOf("first", "large"), made)
        assertEquals(30, SubscriptionRepository(db).all().size)
    }

    @Test fun searchHistorySyncsAndDeletesAndLaterSearchesWin() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        SearchHistoryRepository(a.db).apply { add("lofi", at); add("Kotlin", at) }
        a.service.syncNow(); b.service.syncNow()
        assertEquals(setOf("lofi", "Kotlin"), SearchHistoryRepository(b.db).recent().toSet())
        SearchHistoryRepository(b.db).remove("lofi"); b.service.syncNow(); a.service.syncNow()
        assertEquals(listOf("Kotlin"), SearchHistoryRepository(a.db).recent(), "a delete on one device reaches the other")
        SearchHistoryRepository(a.db).add("lofi", Instant.fromEpochMilliseconds(t + 10_000_000)); a.service.syncNow(); b.service.syncNow()
        assertEquals(setOf("lofi", "Kotlin"), SearchHistoryRepository(b.db).recent().toSet(), "searching again after a delete brings it back")
    }

    @Test fun clearingEverythingOnPurposeReachesTheOtherDeviceButAnAccidentIsStopped() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        val repo = SqlDelightWatchHistoryRepository(a.db)
        repeat(40) { i -> val id = repo.begin(LOCAL_ACCOUNT, "v$i", "UC", "T$i", Instant.fromEpochMilliseconds(1_700_000_000_000 + i), 1000, 10_000, 1000); repo.update(id, Instant.fromEpochMilliseconds(1_700_000_000_000 + i), 1000, 10_000, 1000) }
        a.service.syncNow(); b.service.syncNow()
        assertEquals(40, HistoryLibrary(b.db).recent().map { it.videoId }.distinct().size)

        HistoryLibrary(a.db).clear()                          // no intent: looks like a failed read
        val stopped = a.service.syncNow()
        assertTrue(stopped is SyncStatus.Failed && "protect" in stopped.message, "$stopped")
        assertEquals(40, HistoryLibrary(b.db).recent().map { it.videoId }.distinct().size)

        a.service.markIntentionalDelete()                     // "Clear history" was confirmed
        assertTrue(a.service.syncNow() is SyncStatus.Idle)
        b.service.syncNow()
        assertTrue(HistoryLibrary(b.db).recent().isEmpty(), "the other device cleared it too")
    }

    @Test fun aWatchThatGoesOnBetweenSyncsIsCountedOnceOnTheOtherDevice() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        val repo = SqlDelightWatchHistoryRepository(a.db)
        fun min(n: Int) = n * 60_000L
        fun at(m: Int) = Instant.fromEpochMilliseconds(1_700_000_000_000 + min(m))
        suspend fun both() { a.service.syncNow(); b.service.syncNow() }
        fun onB() = HistoryLibrary(b.db).recent().map { it.watchedMs / 60_000 }.sorted()
        val first = repo.begin(LOCAL_ACCOUNT, "v", "UC", "T", at(2), min(2), min(60), min(2)); both()
        repo.update(first, at(4), min(4), min(60), min(4)); both()
        repo.update(first, at(200), min(6), min(60), min(6)); both() // after a long pause
        assertEquals(listOf(6L), onB())
        // Opened again later: a viewing of its own, on both devices.
        repo.begin(LOCAL_ACCOUNT, "v", "UC", "T", at(400), min(9), min(60), min(3)); both()
        repo.begin(LOCAL_ACCOUNT, "v", "UC", "T", at(800), min(19), min(60), min(10)); both()
        assertEquals(listOf(3L, 6L, 10L), onB())
        // Watched on B itself, then on A: B's own watch is never written over.
        SqlDelightWatchHistoryRepository(b.db).begin(LOCAL_ACCOUNT, "w", "UC", "T", at(900), min(5), min(60), min(5)); b.service.syncNow(); a.service.syncNow()
        repo.begin(LOCAL_ACCOUNT, "w", "UC", "T", at(903), min(11), min(60), min(6)); both()
        assertEquals(2, HistoryLibrary(b.db).recent().count { it.videoId == "w" })
    }

    @Test fun aVeryLongHistoryIsKeptWholeOnBothDevices() = runTest(timeout = kotlin.time.Duration.parse("2m")) {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        fun add(ids: IntRange) = a.db.transaction { for (i in ids) a.db.watchHistoryQueries.insert(LOCAL_ACCOUNT, "v$i", "UC", "T", 1_700_000_000_000 + i, 1, 10, 1, 0, 0) }
        add(1..10_000); a.service.syncNow(); b.service.syncNow()
        add(10_001..10_050); a.service.syncNow(); b.service.syncNow(); a.service.syncNow()
        for (d in listOf(a, b)) assertEquals(10_050L, HistoryLibrary(d.db).count())
    }

    @Test fun deletingTheLatestWatchOfAVideoRemovesTheWholeVideo() = runTest {
        val db = createDatabase(JvmDatabaseDriverFactory()); val repo = SqlDelightWatchHistoryRepository(db)
        for (ms in listOf(1_000L, 2_000L)) { val id = repo.begin(LOCAL_ACCOUNT, "v", "UC", "T", Instant.fromEpochMilliseconds(ms), 0, 10_000, 0); repo.update(id, Instant.fromEpochMilliseconds(ms), 0, 10_000, 0) }
        val lib = HistoryLibrary(db)
        lib.delete(lib.recent().first { it.watchedAt.toEpochMilliseconds() == 2_000L }.id)
        assertTrue(lib.recent().isEmpty())
    }

    @Test fun wrongCodeFailsClearlyAndPublishesNothing() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        SubscriptionRepository(a.db).subscribe("UC1", "One", null, at)
        a.service.syncNow()
        val b = Device("PC", folder, clock, "ZZZZ-ZZZZ-ZZZZ-ZZZZ")
        val st = b.service.syncNow()
        assertTrue(st is SyncStatus.Failed && st.wrongCode, "$st")
        assertEquals(1, folder.listFiles()!!.size)
        assertTrue(SubscriptionRepository(b.db).all().isEmpty())
    }

    @Test fun notSetUpDoesNothing() = runTest {
        val db = createDatabase(JvmDatabaseDriverFactory()); val s = SqlDelightSettingsStore(db)
        val svc = SyncService(db, s, CredentialStore(InMemorySecretStore()), null, null, null, Blocklist(s), null, "X", clock)
        assertEquals(SyncStatus.NotSetUp, svc.syncNow())
    }

    private class YouTube : com.greenaltambe.vela.auth.AccountReads {
        /** Video to the day it was watched (days since 1970), newest first. */
        var history: List<Pair<String, Long>> = emptyList()
        override suspend fun recommended() = null
        override suspend fun playlists() = null
        override suspend fun playlistVideos(playlistId: String) = null
        override suspend fun historyPage(continuation: String?): com.greenaltambe.vela.auth.HistoryPage {
            val pages = history.chunked(2); val i = continuation?.toInt() ?: 0; val page = pages.getOrElse(i) { emptyList() }
            return com.greenaltambe.vela.auth.HistoryPage(page.map { VideoSummary(it.first, "T", "UC", "C", watchedPercent = 100) }, if (i + 1 < pages.size) "${i + 1}" else null, page.associate { it.first to com.greenaltambe.vela.auth.HistoryNote(it.second, "token") })
        }
    }
    private val today get() = t / 86_400_000
    /** Two devices signed in to one account; both have read its YouTube history. */
    private suspend fun twoWithYouTube(yt: YouTube): List<Pair<AccDevice, com.greenaltambe.vela.auth.AccountHistoryService>> = listOf("Phone", "PC").map { name ->
        val d = AccDevice(name, folder, clock, "AAAA-BBBB-CCCC-DDDD")
        d.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("Test Person", "t@example.com", null, "UCtest"), com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SAPISID", "x", ".youtube.com"))))
        d to com.greenaltambe.vela.auth.AccountHistoryService(yt, d.db, d.accounts, com.greenaltambe.vela.core.settings.SettingsResolver(com.greenaltambe.vela.core.settings.InMemorySettingsStore()), clock).also { it.sync() }
    }
    private fun list(d: AccDevice) = AccountWatchedRepository(d.db, d.accounts.active.value.id).recent().map { it.videoId }

    @Test fun aVideoRemovedOnOneDeviceAlsoLeavesTheYouTubeListOfTheOther() = runTest {
        val yt = YouTube().apply { history = listOf("new" to today, "both" to today - 5, "ytOnly" to today - 6, "old" to today - 9) }
        val (pc, phone) = twoWithYouTube(yt); val a = pc.first; val b = phone.first; val acct = a.accounts.active.value.id
        SqlDelightWatchHistoryRepository(a.db).begin(acct, "both", "UC", "T", at, 60_000, 600_000, 1)
        a.service.syncNow(); b.service.syncNow()
        assertEquals(listOf("both"), HistoryLibrary(b.db, acct).recent().map { it.videoId })

        HistoryLibrary(a.db, acct).deleteVideo("both")
        AccountWatchedRepository(a.db, acct).let { it.hide("both", clock.now()); it.hide("ytOnly", clock.now()) }
        a.service.syncNow(); b.service.syncNow()
        assertTrue(HistoryLibrary(b.db, acct).recent().isEmpty())
        assertEquals(listOf("new", "old"), list(b), "neither comes back as watched on YouTube")
        assertFalse(WatchedMap(b.db, acct) { true }.now().isWatched("both", 90), "and it no longer counts as watched")

        // It settles, and reading YouTube again (which no longer has them) changes nothing.
        yt.history = listOf("new" to today, "old" to today - 9)
        for ((d, h) in listOf(pc, phone, pc)) { h.sync(); assertTrue(d.service.syncNow() is SyncStatus.Idle); assertEquals(listOf("new", "old"), list(d)) }
        // Watched again on another day, it is back on both.
        t += 2 * 86_400_000L; yt.history = listOf("both" to today) + yt.history
        for ((d, h) in listOf(pc, phone, pc, phone)) { h.sync(); d.service.syncNow() }
        assertEquals(listOf("both", "new", "old"), list(a)); assertEquals(listOf("both", "new", "old"), list(b))
    }

    @Test fun clearAllAlsoClearsTheYouTubeListOfTheOtherDevice() = runTest {
        val yt = YouTube().apply { history = (1..6).map { "v$it" to today - it } }
        val (pc, phone) = twoWithYouTube(yt); val a = pc.first; val b = phone.first
        a.service.syncNow(); b.service.syncNow()
        a.service.markIntentionalDelete(); pc.second.clearHere(); a.service.syncNow(); b.service.syncNow()
        assertTrue(list(b).isEmpty(), "${list(b)}")
        // Watched since, on the same day too: that is shown, and what was cleared stays away.
        yt.history = listOf("later" to today) + yt.history
        for ((d, h) in listOf(pc, phone)) { h.sync(); d.service.syncNow(); assertEquals(listOf("later"), list(d)) }
        // A device that reads its YouTube history for the first time only now does not bring it back either.
        val c = AccDevice("Tablet", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        c.accounts.addGoogle(com.greenaltambe.vela.auth.GoogleIdentity("Test Person", "t@example.com", null, "UCtest"), com.greenaltambe.vela.auth.CookieJar(listOf(com.greenaltambe.vela.auth.Cookie("SAPISID", "x", ".youtube.com"))))
        c.service.syncNow()
        com.greenaltambe.vela.auth.AccountHistoryService(yt, c.db, c.accounts, com.greenaltambe.vela.core.settings.SettingsResolver(com.greenaltambe.vela.core.settings.InMemorySettingsStore()), clock).sync()
        assertEquals(listOf("later"), list(c))
    }

    @Test fun clearingEverythingStillWorksWhenTheNextSyncComesHoursLater() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        fun fill() = repeat(30) { SqlDelightWatchHistoryRepository(a.db).begin(LOCAL_ACCOUNT, "v$it", "UC", "T", clock.now(), 1000, 10_000, 1000) }
        fill(); a.service.syncNow(); b.service.syncNow()
        a.service.markIntentionalDelete(); HistoryLibrary(a.db).clear(); t += 5 * 3_600_000L
        assertTrue(a.service.syncNow() is SyncStatus.Idle); b.service.syncNow()
        assertTrue(HistoryLibrary(b.db).recent().isEmpty())
        // Good for that one sync only.
        fill(); a.service.syncNow(); HistoryLibrary(a.db).clear()
        assertTrue(a.service.syncNow() is SyncStatus.Failed)
    }

    private fun watch(d: Device, id: String, now: Instant) = SqlDelightWatchHistoryRepository(d.db).begin(LOCAL_ACCOUNT, id, "UC", "T", now, 60_000, 600_000, 60_000)
    private fun history(d: Device) = HistoryLibrary(d.db).recent().map { it.videoId }

    @Test fun anOldDevicesFileDoesNotBringARemovedVideoBackAfterMonths() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val old = Device("Old phone", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        watch(old, "removed", clock.now()); watch(old, "kept", clock.now()); old.service.syncNow(); a.service.syncNow()
        HistoryLibrary(a.db).deleteVideo("removed"); a.service.syncNow()
        for (days in listOf(80, 20, 200)) { t += days * 86_400_000L; repeat(2) { a.service.syncNow() }; assertEquals(listOf("kept"), history(a)) }
        // A new device gets the same, and so does the old one when it is used again.
        val c = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD"); c.service.syncNow(); assertEquals(listOf("kept"), history(c))
        old.service.syncNow(); a.service.syncNow(); assertEquals(listOf("kept"), history(old)); assertEquals(listOf("kept"), history(a))
    }

    @Test fun undoReachesTheOtherDeviceWhenASyncRanBeforeIt() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        watch(a, "v", clock.now()); a.service.syncNow(); b.service.syncNow(); t += 3_600_000L
        val undo = HistoryLibrary(a.db).removeVideo("v"); a.service.syncNow(); b.service.syncNow()
        assertTrue(history(b).isEmpty())
        undo(); repeat(2) { a.service.syncNow(); b.service.syncNow() }
        assertEquals(listOf("v"), history(a)); assertEquals(listOf("v"), history(b))
        // And removing it for good afterwards still works.
        HistoryLibrary(b.db).deleteVideo("v"); b.service.syncNow(); a.service.syncNow(); b.service.syncNow()
        assertTrue(history(a).isEmpty() && history(b).isEmpty())
    }

    @Test fun aVideoWatchedAgainAfterARemovalStaysOnADeviceWhoseClockIsSlow() = runTest {
        val slow = object : Clock { override fun now(): Instant = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds() - 30 * 60_000L) }
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, slow, "AAAA-BBBB-CCCC-DDDD")
        watch(a, "v", clock.now()); a.service.syncNow(); b.service.syncNow(); t += 3_600_000L
        HistoryLibrary(a.db).deleteVideo("v"); a.service.syncNow(); b.service.syncNow(); t += 600_000L
        watch(b, "v", slow.now()); repeat(2) { b.service.syncNow(); a.service.syncNow() }
        assertEquals(listOf("v"), history(a)); assertEquals(listOf("v"), history(b))
    }

    @Test fun aRemovalReadWhileHistoryWasSwitchedOffIsNotTakenForAnUndo() = runTest {
        val a = Device("Phone", folder, clock, "AAAA-BBBB-CCCC-DDDD"); val b = Device("PC", folder, clock, "AAAA-BBBB-CCCC-DDDD")
        watch(a, "v", clock.now()); a.service.syncNow(); b.service.syncNow()
        b.service.setKind(SyncKind.HISTORY, false); b.service.syncNow()
        HistoryLibrary(a.db).deleteVideo("v"); a.service.syncNow(); b.service.syncNow()
        b.service.setKind(SyncKind.HISTORY, true); repeat(2) { b.service.syncNow(); a.service.syncNow() }
        assertTrue(history(a).isEmpty() && history(b).isEmpty())
    }
}
