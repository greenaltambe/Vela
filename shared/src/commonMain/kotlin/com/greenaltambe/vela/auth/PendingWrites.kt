package com.greenaltambe.vela.auth

import com.greenaltambe.vela.data.db.VelaDatabase

/** One change waiting to reach the account [accountId]. [key] names the thing changed ("sub:<channel>", "rate:<video>", "bell:<channel>"), [value] what it should become. */
data class PendingWrite(val accountId: String, val key: String, val value: String, val createdAt: Long, val attempts: Int = 0) {
    companion object {
        const val SUBSCRIPTION = "sub:"
        const val RATING = "rate:"
        /** A channel's bell; the value is a [com.greenaltambe.vela.data.NotifyLevel] name. */
        const val BELL = "bell:"
        /** A video to take out of the YouTube history; the value is its remove token, or empty. */
        const val HISTORY = "history:"
        /** "Not interested" in a suggested video; the value is its token. */
        const val NOT_INTERESTED = "dismiss:"
        const val SUBSCRIBED = "1"
        const val UNSUBSCRIBED = "0"
    }
}

/** The account changes still to be sent, at most one per account and key. */
interface PendingWrites {
    /** Oldest first. */
    fun all(): List<PendingWrite>
    fun get(accountId: String, key: String): PendingWrite?
    fun put(write: PendingWrite)
    fun remove(accountId: String, key: String)

    /** The channels [accountId] is waiting to unsubscribe from: reading the account must not bring them back. */
    fun unsubscribing(accountId: String): Set<String> = all()
        .filter { it.accountId == accountId && it.key.startsWith(PendingWrite.SUBSCRIPTION) && it.value == PendingWrite.UNSUBSCRIBED }
        .mapTo(HashSet()) { it.key.removePrefix(PendingWrite.SUBSCRIPTION) }

    /** The channels whose bell [accountId] is waiting to change: reading the account must not undo that change here. */
    fun bellsPending(accountId: String): Set<String> = all()
        .filter { it.accountId == accountId && it.key.startsWith(PendingWrite.BELL) }
        .mapTo(HashSet()) { it.key.removePrefix(PendingWrite.BELL) }
}

/** Kept only while the app runs: for tests. */
class MemoryPendingWrites : PendingWrites {
    private val writes = LinkedHashMap<Pair<String, String>, PendingWrite>()
    override fun all() = writes.values.sortedBy { it.createdAt }
    override fun get(accountId: String, key: String) = writes[accountId to key]
    override fun put(write: PendingWrite) { writes[write.accountId to write.key] = write }
    override fun remove(accountId: String, key: String) { writes.remove(accountId to key) }
}

/** Kept in the database, so they outlive the app. */
class DbPendingWrites(private val db: VelaDatabase) : PendingWrites {
    private val q get() = db.pendingAccountWriteQueries
    override fun all() = q.selectAll().executeAsList().map { PendingWrite(it.accountId, it.writeKey, it.value_, it.createdAt, it.attempts.toInt()) }
    override fun get(accountId: String, key: String) = q.selectOne(accountId, key).executeAsOneOrNull()?.let { PendingWrite(it.accountId, it.writeKey, it.value_, it.createdAt, it.attempts.toInt()) }
    override fun put(write: PendingWrite) { q.upsert(write.accountId, write.key, write.value, write.createdAt, write.attempts.toLong()) }
    override fun remove(accountId: String, key: String) { q.deleteOne(accountId, key) }
}
