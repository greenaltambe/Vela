package com.greenaltambe.vela.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class SyncResult(
    val authored: Int,
    val appliedLocally: Int,
    val devicesRead: Int,
    /** Files that could not be read or decoded (wrong passphrase, truncated); their data is ignored, never deleted. */
    val skipped: List<String>,
    /** How many of [skipped] could not be decoded with this device's sync code (the code differs or the file is damaged). */
    val wrongCode: Int = 0,
    /** The other devices seen in this sync: name and when they last synced (epoch ms). */
    val devices: List<SyncDevice> = emptyList(),
)

data class SyncDevice(val id: String, val name: String, val syncedAt: Long)

class SyncAbortedException(message: String) : Exception(message)

/** Every other device's file failed to open with this code: nothing was published or changed, so a typo never pollutes the folder. */
class SyncWrongCodeException : Exception("This sync code does not open the files in the folder.")

/**
 * Convergent sync over dumb storage. Every device owns one file; it rewrites only that one and only reads the others, and the winner per
 * key is the highest [Hlc]. Merging is commutative and idempotent, so repeated, partial, duplicated or reordered syncs converge.
 *
 * Local changes are found by diffing the domains against what the last sync left behind (no hooks in each repository).
 *
 * The app can be closed at any point. What was published is remembered at once, and what is about to be written here is noted down first, so the next
 * run finishes that writing instead of taking it for changes made here (which would give old values a new date).
 */
class SyncEngine(
    private val deviceId: String,
    private val domains: List<SyncDomain>,
    private val backend: SyncBackend,
    private val codec: SyncCodec,
    private val state: SyncStateStore,
    private val now: () -> Long,
    private val deviceName: String = "",
    /** A sync that would delete more than this many keys at once, and over half of what it knew, is refused (a failed read must not wipe a library). */
    private val massDeleteFloor: Int = 10,
    /** Called with how many local items the merge is about to change, before anything is changed (a safety backup is made here). A throw stops the sync before it changes anything. */
    private val beforeApply: (suspend (changes: Int) -> Unit)? = null,
) {
    @Serializable
    private data class Saved(
        val lastWall: Long = 0, val lastCounter: Int = 0, val records: Map<String, SyncRecord> = emptyMap(), val publishedSig: String = "", val publishedAt: Long = 0, val seenLocal: Set<String>? = null,
        /** A merge being written here: each key with the value it had before. Empty or null when nothing is half done. */
        val applying: Map<String, String?>? = null,
        /** The domains the last finished sync wrote to: a deletion on record in one of them was carried out here. */
        val writtenTo: Set<String> = emptySet(),
    )

    private val json = Json { ignoreUnknownKeys = true }
    private fun fileName(device: String) = "$device.vsync"

    private fun readLocal(): Map<String, String> = HashMap<String, String>().also { local ->
        for (d in domains) for ((k, v) in d.read()) {
            require(k.startsWith(d.prefix)) { "key $k is outside ${d.prefix}" }
            local[k] = v
        }
    }

    /**
     * Finishes a merge that was cut off: writes what had not been written yet and counts all of it as seen here. A key that has changed here since is left
     * alone, so it is read as the change made here that it is. Keys of a domain that is not there now (an account signed out) wait for it.
     */
    private fun finishCutOff(saved: Saved): Saved {
        val before = saved.applying.orEmpty()
        val here = before.keys.filterTo(HashSet()) { k -> domains.any { k.startsWith(it.prefix) } }
        if (here.isEmpty()) return saved
        val local = readLocal()
        for (d in domains) {
            val changes = here.filter { it.startsWith(d.prefix) && local[it] == before[it] && local[it] != saved.records[it]?.value }.associateWith { saved.records[it]?.value }
            if (changes.isNotEmpty()) d.apply(changes)
        }
        val seen = saved.seenLocal.orEmpty().toMutableSet()
        for (k in here) if (saved.records[k]?.value != null) seen += k else seen -= k
        val done = saved.copy(seenLocal = seen, applying = (before - here).ifEmpty { null })
        state.save(json.encodeToString(done))
        return done
    }

    suspend fun sync(): SyncResult {
        val loaded = state.load()?.let { runCatching { json.decodeFromString<Saved>(it) }.getOrNull() } ?: Saved()
        val saved = finishCutOff(loaded)
        val known = saved.records.toMutableMap()
        var wall = saved.lastWall
        var counter = saved.lastCounter
        fun tick(): Hlc {
            val t = now()
            if (t > wall) { wall = t; counter = 0 } else counter++
            return Hlc(wall, counter, deviceId)
        }

        // 1. Local changes since the last sync.
        val local = readLocal()
        val authored = ArrayList<SyncRecord>()
        for ((k, v) in local) if (known[k]?.value != v) {
            val domain = domains.first { k.startsWith(it.prefix) }
            // Something that was deleted here and is back (Undo, or watched again) came after the deletion, whatever its own time says: an Undo brings
            // the old time back, and a clock can be wrong.
            val isBack = known[k].let { it != null && it.value == null } && domain.prefix in saved.writtenTo
            val at = if (isBack) null else domain.happenedAt(v)
            authored += SyncRecord(k, v, if (at != null) Hlc(at, 0, deviceId) else tick())
        }
        // Only what this device really had before can have been deleted here. Records that arrived from elsewhere but were never applied here (a domain that
        // just appeared, e.g. a Google account that was just signed in) are not deletions.
        val had = saved.seenLocal ?: known.filter { it.value.value != null }.keys
        val removed = known.filter { (k, r) -> r.value != null && k !in local && k in had && domains.any { k.startsWith(it.prefix) } }.keys
        val live = known.values.count { it.value != null }
        if (removed.size > massDeleteFloor && removed.size * 2 > live) {
            throw SyncAbortedException("Sync was stopped to protect your data: it would remove ${removed.size} of $live items from all your devices, which looks like data that failed to load. If you cleared them on purpose, use the Clear option in the app again (it asks for confirmation), then sync.")
        }
        for (k in removed) authored += SyncRecord(k, null, tick())
        for (r in authored) known[r.key] = r

        // 2. Read the other devices.
        var devicesRead = 0
        val skipped = ArrayList<String>()
        var wrongCode = 0
        val devices = ArrayList<SyncDevice>()
        val aliveElsewhere = HashSet<String>()
        for (name in backend.list()) {
            if (!name.endsWith(".vsync") || name == fileName(deviceId)) continue
            val file = try {
                val bytes = backend.read(name) ?: continue
                json.decodeFromString<DeviceFile>(codec.decode(bytes).decodeToString())
            } catch (e: Exception) {
                skipped += name
                if (e is SyncDecodeException) wrongCode++
                continue
            }
            devicesRead++
            devices += SyncDevice(file.device, file.name.ifBlank { file.device }, file.syncedAt)
            for (r in file.records) {
                if (r.hlc.wallMs > wall || (r.hlc.wallMs == wall && r.hlc.counter > counter)) { wall = r.hlc.wallMs; counter = r.hlc.counter }
                if (r.value != null) aliveElsewhere += r.key
                val cur = known[r.key]
                if (cur == null || r.hlc > cur.hlc) known[r.key] = r
            }
        }

        if (wrongCode > 0 && devicesRead == 0) throw SyncWrongCodeException()

        // 3. Publish ours: every winning record we authored (so a rewrite is complete, never partial).
        val mine = known.values.filter { it.hlc.device == deviceId }
        // Only when something changed (or every 30 minutes as a heartbeat): a rewrite makes other devices fetch it, so rewriting for nothing would ping-pong.
        val sig = json.encodeToString(DeviceFile(device = deviceId, name = deviceName, records = mine))
        val unchanged = sig == saved.publishedSig && now() - saved.publishedAt < 30 * 60_000L && fileName(deviceId) in backend.list()
        var publishedAt = saved.publishedAt
        if (!unchanged) {
            val payload = json.encodeToString(DeviceFile(device = deviceId, name = deviceName, syncedAt = now(), records = mine)).encodeToByteArray()
            backend.write(fileName(deviceId), codec.encode(payload))
            publishedAt = now()
        }

        // Published: these changes are on record from here, so a run cut off after this does not date them anew.
        val seenNow = had + local.keys
        state.save(json.encodeToString(Saved(wall, counter, saved.records + authored.associateBy { it.key }, sig, publishedAt, seenNow, saved.applying, saved.writtenTo)))

        // 4. Apply what differs locally. Only after the upload succeeded, so a failed sync changes nothing here.
        val pending = domains.map { d ->
            d to HashMap<String, String?>().also { m -> for ((k, r) in known) if (k.startsWith(d.prefix) && local[k] != r.value) m[k] = r.value }
        }.filter { it.second.isNotEmpty() }
        val total = pending.sumOf { it.second.size }
        if (total > 0) {
            beforeApply?.invoke(total)
            val before = pending.flatMap { it.second.keys }.associateWith { local[it] }
            state.save(json.encodeToString(Saved(wall, counter, known, sig, publishedAt, seenNow, saved.applying.orEmpty() + before, domains.mapTo(HashSet()) { it.prefix })))
        }
        var applied = 0
        for ((d, changes) in pending) { d.apply(changes); applied += changes.size }

        // 5. Remember. Tombstones older than 90 days are dropped from the books, but not while a file still has the item: a device that is no longer used
        // leaves its file behind, and without the tombstone the item would come back from there. A file that could not be read may have it, too.
        val cutoff = now() - 90L * 24 * 3600 * 1000
        known.entries.removeAll { it.value.value == null && it.value.hlc.wallMs < cutoff && skipped.isEmpty() && it.key !in aliveElsewhere }
        val seen = (had.filter { k -> domains.none { k.startsWith(it.prefix) } } + known.filter { (k, r) -> r.value != null && domains.any { k.startsWith(it.prefix) } }.keys).toSet()
        state.save(json.encodeToString(Saved(wall, counter, known, sig, publishedAt, seen, saved.applying, domains.mapTo(HashSet()) { it.prefix })))
        return SyncResult(authored.size, applied, devicesRead, skipped, wrongCode, devices)
    }
}
