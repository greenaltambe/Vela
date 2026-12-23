package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

/**
 * What the app reports really lands in the history of the THROWAWAY account (VELA_TEST_COOKIES), through the app's own classes. Leaves both videos
 * there (they move to the top on every run). YouTube answers 204 to every ping, so only reading the history back proves anything.
 */
class LiveHistoryTest {
    private val jar = LiveCookies.jarOrSkip()
    private val registry = GovernorRegistry(limits = { GovernorLimits(browsePerMinute = 30) })
    private val accounts = AccountManager(createDatabase(JvmDatabaseDriverFactory()), CredentialStore(InMemorySecretStore()))
    private val account = accounts.addGoogle(GoogleIdentity("Test", "test@example.com", null, "UCtest"), jar).also { accounts.switchTo(it.id) }
    private val client = InnertubeClient(AuthSession(jar, registry.forAccount(account.id)))

    /** The video ids of the history page, newest first. */
    private fun history(): List<String> =
        Regex("\"videoId\":\"([\\w-]{11})\"").findAll(client.browse("FEhistory", Duration.parse("70s")).toString()).map { it.groupValues[1] }.distinct().toList()

    private fun assertBecomesNewest(id: String, before: List<String>) {
        repeat(6) {
            Thread.sleep(3000)
            if (history().firstOrNull() == id) return println("HISTORY $id is the newest (was at ${before.indexOf(id)})")
        }
        error("$id is not the newest in the history")
    }

    @Test fun markAsWatchedReachesTheHistory() {
        val before = history()
        val id = listOf("dQw4w9WgXcQ", "jNQXAC9IVRw").first { it != before.firstOrNull() }
        assertEquals(ActionResult.Ok, runBlocking { InnertubeAccountActions(accounts, registry).markWatched(id, 0) })
        assertBecomesNewest(id, before)
    }

    @Test fun aPlayedVideoReachesTheHistory() {
        val before = history()
        val id = listOf("M7lc1UVf-VE", "9bZkp7q19f0").first { it != before.firstOrNull() }
        val notes = java.util.Collections.synchronizedList(mutableListOf<String>())
        val activity = InnertubeAccountActivity(accounts, registry, enabled = { true }, note = { notes += it })
        activity.started("k", id, 200_000, offline = false)
        Thread.sleep(6000)
        activity.watchTime("k", id, 5_000, 200_000, listOf(0L..5_000L), playing = false, final = true)
        assertBecomesNewest(id, before)
        assertTrue(notes.isEmpty(), notes.toString())
    }
}
