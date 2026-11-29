package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

/**
 * YouTube's custom feeds on the THROWAWAY account (VELA_TEST_COOKIES), through the app's own [InnertubeAccountActions]: one is made, renamed and
 * its description changed, deleted again. Feeds that were there before are never touched. Four writes. Prints counts and times only.
 */
class LiveCustomFeedWritesTest {
    private val jar = LiveCookies.jarOrSkip()
    private val audit = mutableListOf<AuditEntry>()
    private val registry = GovernorRegistry(limits = { GovernorLimits(writesPerHour = 10, browsePerMinute = 30) }, audit = { audit += it })
    private val accounts = AccountManager(createDatabase(JvmDatabaseDriverFactory()), CredentialStore(InMemorySecretStore()))
    private val account = accounts.addGoogle(GoogleIdentity("Test", "test@example.com", null, "UCtest"), jar)
    private val actions = InnertubeAccountActions(accounts, registry)
    private val client = InnertubeClient(AuthSession(jar, registry.forAccount(account.id)))

    private fun custom() = InnertubeParsers.homeChips(client.browse("FEwhat_to_watch", Duration.parse("70s"))).filter { it.kind == HomeChipKind.CUSTOM_FEED }
    /** Reads Home until its custom feeds show a change, 2 s apart, and says how long that took: the app does the same. */
    private fun shown(what: String, there: (List<HomeChip>) -> Boolean): List<HomeChip> {
        val started = System.currentTimeMillis()
        repeat(6) { i ->
            if (i > 0) Thread.sleep(2000)
            val now = custom()
            val ok = there(now)
            println("$what: read ${i + 1} at ${System.currentTimeMillis() - started} ms ${if (ok) "shows it" else "does not show it yet"}")
            if (ok) return now
        }
        error("$what never showed")
    }
    private fun <T> timed(what: String, change: suspend () -> T): T = runBlocking {
        val started = System.currentTimeMillis()
        change().also { println("$what: ${System.currentTimeMillis() - started} ms") }
    }

    @Test fun createRenameDelete() {
        accounts.switchTo(account.id)
        val before = custom().map { it.label }
        println("before: ${before.size} custom feed(s)")
        var mine: String? = null
        try {
            val (result, name) = timed("create") { actions.createCustomFeed("calm videos about chess endgames and puzzles") }
            println("create result=$result name of ${name?.length} characters")
            assertEquals(ActionResult.Ok, result)
            mine = name
            val made = shown("create") { all -> all.any { it.label == name && it.label !in before } }.single { it.label == name && it.label !in before }
            val (read, held) = timed("read description") { actions.customFeedDescription(made) }
            println("description read=$read, the one sent=${held == "calm videos about chess endgames and puzzles"}")
            assertEquals(ActionResult.Ok, read)
            val (changed, newName) = timed("change") { actions.changeCustomFeed(made, "videos about cooking pasta, no chess") }
            println("change result=$changed, renamed by YouTube=${newName != name}")
            assertEquals(ActionResult.Ok, changed)
            mine = newName
            val after2 = shown("change") { all -> all.any { it.label == newName && it.feed?.uniqueId == made.feed?.uniqueId } }.single { it.label == newName && it.feed?.uniqueId == made.feed?.uniqueId }
            val titles = HomeFeedParser.parse(client.continuation(after2.token!!, Duration.parse("70s"))).videos.map { it.title.lowercase() }
            println("changed feed: ${titles.size} videos, pasta in ${titles.count { "pasta" in it }}, chess in ${titles.count { "chess" in it }}")
            val now = timed("read again") { actions.customFeedDescription(after2) }.second
            println("description now the new one=${now == "videos about cooking pasta, no chess"}")
            assertEquals(ActionResult.Ok, timed("rename") { actions.renameCustomFeed(after2, "Vela test feed") }.also { println("rename result=$it") })
            mine = "Vela test feed"
            val renamed = shown("rename") { all -> all.any { it.label == "Vela test feed" } }.single { it.label == "Vela test feed" }
            assertEquals(ActionResult.Ok, timed("delete") { actions.deleteCustomFeed(renamed) }.also { println("delete result=$it") })
            shown("delete") { all -> all.none { it.label == "Vela test feed" } }
            mine = null
        } finally {
            // Only ever the feed this run made.
            mine?.let { name -> custom().firstOrNull { it.label == name && name !in before }?.let { chip -> println("CLEANUP " + runBlocking { actions.deleteCustomFeed(chip) }) } }
            if (custom().map { it.label } != before) Thread.sleep(5000)
            val after = custom().map { it.label }
            println("after: ${after.size} custom feed(s), same as before=${after == before}")
            println("AUDIT " + audit.groupBy { "${it.kind}:${it.result}" }.mapValues { it.value.size })
            assertEquals(before, after)
        }
    }
}
