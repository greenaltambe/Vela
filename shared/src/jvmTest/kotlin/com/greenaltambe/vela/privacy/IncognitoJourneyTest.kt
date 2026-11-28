package com.greenaltambe.vela.privacy

import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.auth.AccountActions
import com.greenaltambe.vela.auth.AccountReads
import com.greenaltambe.vela.auth.PlaylistService
import com.greenaltambe.vela.core.http.FakeTransport
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.PlaylistRepository
import com.greenaltambe.vela.data.PlaylistSync
import com.greenaltambe.vela.data.SqlDelightSettingsStore
import com.greenaltambe.vela.data.SqlDelightWatchHistoryRepository
import com.greenaltambe.vela.data.createDatabase
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.extractor.chain.DiagnosticsLog
import com.greenaltambe.vela.extractor.chain.ExtractorTier
import com.greenaltambe.vela.extractor.chain.FallbackChain
import com.greenaltambe.vela.extractor.chain.TierId
import com.greenaltambe.vela.core.settings.AccountFallbackMode
import com.greenaltambe.vela.modules.Fixtures
import com.greenaltambe.vela.modules.createModules
import com.greenaltambe.vela.player.PlaybackMetadata
import com.greenaltambe.vela.player.PlaybackPlan
import com.greenaltambe.vela.player.PlaybackSession
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerController
import com.greenaltambe.vela.player.PlayerEvent
import com.greenaltambe.vela.player.PlayerState
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/**
 * The guard for incognito as a whole: watching, searching, the modules and the diagnostics log, run against a real database file, must leave every table
 * and every log line as they were. A new thing that writes while watching shows up here.
 */
class IncognitoJourneyTest {
    private val file = File(Files.createTempDirectory("vela-incognito").toFile(), "vela.db")
    private val db = createDatabase(JvmDatabaseDriverFactory(file.path))
    private val settings = SettingsResolver(SqlDelightSettingsStore(db))
    private val switch = IncognitoSwitch(SqlDelightSettingsStore(db))
    private val lines = mutableListOf<String>()
    private val log = DiagnosticsLog(sink = { lines += it })

    private val source = object : Extractor by StubExtractor() {
        override suspend fun search(query: String, continuation: String?) = ExtractorResult.Success(Page(listOf(VideoSummary(Fixtures.SPONSORED_VIDEO, "T", "UC", "C")), null))
        override suspend fun videoInfo(videoId: String) = ExtractorResult.Success(VideoInfo(videoId, "Looked up", "", "UC", "C", 200))
        override suspend fun streams(videoId: String) = ExtractorResult.Success(
            StreamSet(videoStreams = listOf(VideoStream("https://v/1", "video/webm", "vp9", 1_000_000, 1280, 720, 30, itag = 247)), audioStreams = listOf(AudioStream("https://a/1", "audio/webm", "opus", 128_000, itag = 251))),
        )
    }
    private val chain = FallbackChain(listOf(ExtractorTier(TierId.ANONYMOUS, source)), { AccountFallbackMode.NEVER }, log)
    private val modules = createModules(FakeTransport { Fixtures.server(it) }, db, settings, isPrivate = { switch.on })

    private class Controller : PlayerController {
        override val state = MutableStateFlow(PlayerState())
        override val events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 4)
        var title: String? = null
        override fun load(plan: PlaybackPlan, startPositionMs: Long, playWhenReady: Boolean, metadata: PlaybackMetadata) { title = metadata.title; state.value = PlayerState(status = PlaybackStatus.PLAYING, positionMs = startPositionMs, durationMs = 200_000) }
        override fun play() {}
        override fun pause() { state.value = state.value.copy(status = PlaybackStatus.PAUSED) }
        override fun seekTo(positionMs: Long) { state.value = state.value.copy(positionMs = positionMs) }
        override fun setSpeed(speed: Float) {}
        override fun setVolume(volume: Float) {}
        override fun stop() { state.value = PlayerState() }
        override fun release() {}
    }

    /** Every row of every table, as text. */
    private fun dump(): List<String> = DriverManager.getConnection("jdbc:sqlite:${file.path}").use { c ->
        val tables = c.createStatement().executeQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'").let { r -> buildList { while (r.next()) add(r.getString(1)) } }
        tables.sorted().flatMap { t ->
            val r = c.createStatement().executeQuery("SELECT * FROM \"$t\"")
            buildList { while (r.next()) add(t + ": " + (1..r.metaData.columnCount).joinToString("|") { r.getString(it).orEmpty() }) }
        }
    }

    private fun journey(services: AppServices, privacy: Privacy) = runBlocking {
        val scope = CoroutineScope(coroutineContext + Dispatchers.Unconfined + kotlinx.coroutines.Job())
        val controller = Controller()
        val session = PlaybackSession(services.extractor, controller, settings, SqlDelightWatchHistoryRepository(db), scope, addons = listOf(services.modules.newSponsorBlock()), privacy = privacy)
        services.extractor.search("private words")
        session.start(Fixtures.SPONSORED_VIDEO, null)
        kotlinx.coroutines.delay(300)
        controller.state.value = controller.state.value.copy(positionMs = 60_000); kotlinx.coroutines.delay(50)
        session.pause(); session.seekTo(90_000)
        services.modules.ryd.votes(Fixtures.SPONSORED_VIDEO)
        services.modules.dearrow.prefetch(listOf(Fixtures.SPONSORED_VIDEO))
        services.healHistoryTitles()
        kotlinx.coroutines.delay(200)
        session.release()
        scope.cancel()
        controller
    }

    private fun services() = AppServices(chain, settings, log, db, null, modules = modules, incognito = switch)

    @Test fun anIncognitoJourneyLeavesTheDatabaseAndTheLogAsTheyWere() {
        val services = services()
        switch.set(true)
        val before = dump()
        val controller = journey(services, Privacy(switch))
        assertEquals(before, dump())
        assertEquals(INCOGNITO_TITLE, controller.title)
        assertTrue(lines.isNotEmpty())
        assertTrue(lines.none { Fixtures.SPONSORED_VIDEO in it || "private words" in it }, lines.joinToString("\n"))
        assertTrue(services.modules.log.events.value.isEmpty())
    }

    @Test fun anIncognitoTabDoesTheSameWhileTheRestOfTheAppIsNot() {
        val base = services()
        val tab = base.incognitoTab()
        assertTrue(tab.isPrivate); assertFalse(base.isPrivate)
        val before = dump()
        journey(tab, Privacy(switch, always = true))
        assertEquals(before, dump())
        assertTrue(lines.none { Fixtures.SPONSORED_VIDEO in it || "private words" in it }, lines.joinToString("\n"))
    }

    /** The same journey in the open writes: the two tests above are not passing because nothing happens. */
    @Test fun theSameJourneyOutsideIncognitoIsRecorded() {
        val before = dump()
        journey(services(), Privacy(switch))
        val added = dump() - before.toSet()
        assertTrue(added.any { it.startsWith("WatchHistory:") }, added.joinToString("\n"))
        assertTrue(added.any { it.startsWith("SegmentCache:") }); assertTrue(added.any { it.startsWith("ApiCache:") })
        assertTrue(lines.any { Fixtures.SPONSORED_VIDEO in it })
    }

    // ---- the account ----

    private val account = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AccountActions::class.java, AccountReads::class.java)) { _, method, _ ->
        error("incognito called ${method.name} on the account")
    }

    @Test fun nothingThatActsAsTheAccountIsOffered() {
        val actions = account as AccountActions; val reads = account as AccountReads
        val base = AppServices(chain, settings, log, db, null, modules = modules, incognito = switch, actions = actions, reads = reads)
        val tab = base.incognitoTab()
        assertNotNull(base.actions); assertNotNull(base.reads)
        assertNull(tab.actions); assertNull(tab.reads); assertNull(tab.login); assertNull(tab.sync); assertNull(tab.profiles)
        switch.set(true)
        assertNull(base.actions); assertNull(base.reads)
        switch.set(false)
        assertNotNull(base.actions)
        assertSame(base.playlistService.revision, tab.playlistService.revision)
        assertSame(base.feed, tab.feed); assertSame(base.blocklist, tab.blocklist)
    }

    @Test fun aSyncedPlaylistCannotBeChangedAndALocalOneCan() = runBlocking<Unit> {
        val actions = account as AccountActions; val reads = account as AccountReads
        val service = PlaylistService(db, com.greenaltambe.vela.auth.AccountManager(db, com.greenaltambe.vela.auth.CredentialStore(com.greenaltambe.vela.auth.InMemorySecretStore())), actions, reads, incognito = { true })
        val repo = PlaylistRepository(db, com.greenaltambe.vela.data.LOCAL_ACCOUNT)
        val synced = repo.create("Synced", kotlin.time.Clock.System.now()); repo.setRemote(synced, "PLx", PlaylistSync.SYNCED)
        val video = VideoSummary("v1", "T", "UC", "C")
        repo.all() // the built-in Watch later row is made on first use
        val before = dump()
        for (r in listOf(service.add(synced, listOf(video)), service.remove(synced, listOf("v1")), service.rename(synced, "New"), service.delete(synced), service.create("Another", synced = true), service.syncPlaylist(synced), service.retry(synced))) {
            assertFalse(r.ok); assertEquals(PlaylistService.NOT_IN_INCOGNITO, r.message)
        }
        assertEquals(before, dump(), "nothing changed, and nothing waits in the outbox to be sent later")
        val local = service.create("Mine", synced = false).id!!
        assertTrue(service.add(local, listOf(video)).ok)
        assertEquals(listOf("v1"), repo.items(local).map { it.videoId })
        assertEquals(PlaylistService.NOT_IN_INCOGNITO, service.link(local).message)
    }
}
