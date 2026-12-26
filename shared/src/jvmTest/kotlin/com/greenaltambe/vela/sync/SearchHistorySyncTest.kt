package com.greenaltambe.vela.sync

import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.SearchHistoryRepository
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class SearchHistorySyncTest {
    private class MemBackend : SyncBackend {
        val files = HashMap<String, ByteArray>()
        override suspend fun list() = files.keys.toList()
        override suspend fun read(name: String) = files[name]
        override suspend fun write(name: String, data: ByteArray) { files[name] = data }
        override suspend fun delete(name: String) { files.remove(name) }
    }
    private class MemState : SyncStateStore {
        var json: String? = null
        override fun load() = json
        override fun save(json: String) { this.json = json }
    }

    private var t = 5_000_000_000L
    private val backend = MemBackend()

    private inner class Device(name: String) {
        private val db = createDatabase(JvmDatabaseDriverFactory())
        val searches = SearchHistoryRepository(db)
        val engine = SyncEngine(name, listOf(SearchHistoryDomain(db, { Instant.fromEpochMilliseconds(t) })), backend, PlainCodec, MemState(), { t += 10; t })
        fun search(query: String) { t += 1000; searches.add(query, Instant.fromEpochMilliseconds(t)) }
        fun all() = searches.recentWithTime(Long.MAX_VALUE).map { it.first }
    }

    @Test fun aNewSearchDoesNotDeleteTheOldestOnOtherDevices() = runTest {
        val a = Device("A"); val b = Device("B")
        repeat(1000) { a.search("query $it") }
        a.engine.sync(); b.engine.sync()
        a.search("one more")
        a.engine.sync(); b.engine.sync(); a.engine.sync()
        assertEquals(1001, b.all().size); assertTrue("query 0" in b.all())
        assertEquals(a.all().toSet(), b.all().toSet())
    }

    @Test fun aRemovedSearchGoesEverywhereAndAnotherSpellingReplacesTheOld() = runTest {
        val a = Device("A"); val b = Device("B")
        a.search("boats"); a.search("trains")
        a.engine.sync(); b.engine.sync()
        a.searches.remove("boats"); b.search("Trains")
        a.engine.sync(); b.engine.sync(); a.engine.sync()
        assertEquals(listOf("Trains"), a.all())
        // Where both were typed both stay; it is one search to Sync, and the newest spelling is the one it sends.
        assertEquals(listOf("Trains", "trains"), b.all())
    }
}
