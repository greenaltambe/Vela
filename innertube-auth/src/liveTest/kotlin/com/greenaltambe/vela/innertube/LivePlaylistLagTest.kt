package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import org.junit.Test

/**
 * Is a playlist read straight after a write already up to date? A sync takes out what a complete read lacks and brings in what it has, so a late list
 * would remove a just-added video, or bring a removed one (or a deleted playlist) back. THROWAWAY account (VELA_TEST_COOKIES): one private playlist is
 * made, changed and deleted again (12 writes). No spacing between calls, which is quicker than the app ever reads. Prints counts and times only.
 */
class LivePlaylistLagTest {
    private val audit = mutableListOf<AuditEntry>()
    private val governor = AccountGovernor("live-lag", limits = { GovernorLimits(writesPerHour = 20, browsePerMinute = 60, minSpacingMs = 0) }, audit = { audit += it })
    private val client = InnertubeClient(AuthSession(LiveCookies.jarOrSkip(), governor))
    private var stale = 0
    private var reads = 0

    /** Reads until [right] answers true (at most [tries] times, 2 s apart) and prints how long after the write that took. */
    private fun until(what: String, tries: Int = 8, right: () -> Boolean) {
        val written = System.nanoTime()
        fun ms() = (System.nanoTime() - written) / 1_000_000
        repeat(tries) { n ->
            val started = ms()
            val answer = runCatching(right)
            reads++
            val ok = answer.getOrDefault(false)
            val failed = answer.exceptionOrNull()?.let { " (${it.javaClass.simpleName})" } ?: ""
            println("$what: read ${n + 1} sent ${started} ms after, answered at ${ms()} ms: ${if (ok) "up to date" else "NOT up to date$failed"}")
            if (ok) return
            stale++
            Thread.sleep(2000)
        }
    }

    @Test fun readsRightAfterWrites() {
        val videos = listOf("jNQXAC9IVRw", "dQw4w9WgXcQ", "9bZkp7q19f0", "kJQP7kiw5Fk", "JGwWNGJdvx8", "OPf0YbXqDm0", "fJ9rUzIMcZQ", "RgKAFK5djSk")
        val held = LinkedHashSet<String>()
        var deleted = false
        val id = client.createPlaylist("vela-live-lag")
        try {
            fun listed(): Set<String> = client.playlistListing(id).also { check(it.second) { "list not read whole" } }.first.map { it.videoId }.toSet()
            until("new playlist in the account's list") { client.playlists().any { it.id == id } }
            videos.take(5).forEachIndexed { i, v ->
                client.addToPlaylist(id, v); held += v
                until("add ${i + 1}") { listed() == held }
            }
            val several = videos.drop(5)
            client.addManyToPlaylist(id, several); held += several
            until("add ${several.size} at once") { listed() == held }
            videos.take(4).forEachIndexed { i, v ->
                client.removeFromPlaylist(id, v); held -= v
                until("remove ${i + 1}") { listed() == held }
            }
            client.deletePlaylist(id); deleted = true
            until("deleted playlist gone from the account's list") { client.playlists().none { it.id == id } }
        } finally {
            if (!deleted) client.deletePlaylist(id)
            println("reads=$reads not up to date=$stale")
            println("AUDIT " + audit.groupBy { "${it.kind}:${it.result}" }.mapValues { it.value.size })
        }
    }
}
