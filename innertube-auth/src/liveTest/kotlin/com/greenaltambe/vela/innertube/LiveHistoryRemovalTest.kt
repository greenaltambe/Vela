package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assume
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Removing from the history and "Not interested", on the THROWAWAY account (VELA_TEST_COOKIES) through the app's own classes. Prints no ids or titles. */
class LiveHistoryRemovalTest {
    private val jar = LiveCookies.jarOrSkip()
    private val registry = GovernorRegistry(limits = { GovernorLimits(browsePerMinute = 30) })
    private val accounts = AccountManager(createDatabase(JvmDatabaseDriverFactory()), CredentialStore(InMemorySecretStore()))
    init { accounts.addGoogle(GoogleIdentity("Test", "test@example.com", null, "UCtest"), jar).also { accounts.switchTo(it.id) } }
    private val notes = mutableListOf<String>()
    private val reads = InnertubeAccountReads(accounts, registry, onFailure = { notes += it })
    private val actions = InnertubeAccountActions(accounts, registry)

    private suspend fun page(token: String? = null) = assertNotNull(reads.historyPage(token), "history: $notes")

    @Test fun theHistoryHasDaysAndRemoveCommandsOnEveryPage() = runBlocking {
        val first = page()
        val second = first.continuation?.let { page(it) }
        for (p in listOfNotNull(first, second)) {
            println("HISTORY ${p.videos.size} videos, ${p.videos.count { it.isShort }} Shorts, days ${p.videos.map { p.notes[it.id]?.day }.distinct()}, without token ${p.videos.count { p.notes[it.id]?.removeToken == null }}, more ${p.continuation != null}")
        }
        assertTrue(first.videos.isNotEmpty() && first.videos.all { first.notes[it.id]?.day != null && first.notes[it.id]?.removeToken != null })
    }

    /** One with the page's token, one that is looked up. A video listed under several days is taken when there is one: all its entries must go. */
    @Test fun aRemovedVideoIsGone() = runBlocking {
        val listed = HistoryPageParser.entries(InnertubeClient(AuthSession(jar, registry.forAccount(accounts.active.value.id))).browse("FEhistory", kotlin.time.Duration.parse("70s")), java.time.LocalDate.now())
        val twice = listed.groupBy { it.video.id }.filter { it.value.size > 1 }.keys
        val ids = (twice + listed.map { it.video.id }.reversed()).distinct().take(2)
        Assume.assumeTrue("the history is too short", ids.size == 2 && listed.size > 10)
        println("REMOVING ${ids.map { id -> listed.count { it.video.id == id } }} entries")
        assertEquals(ActionResult.Ok, actions.removeFromHistory(ids[0], listed.first { it.video.id == ids[0] }.note.removeToken))
        assertEquals(ActionResult.Ok, actions.removeFromHistory(ids[1], null))
        repeat(6) { n ->
            Thread.sleep(3000)
            val left = page().videos.map { it.id }.filter { it in ids }
            if (left.isEmpty()) { println("GONE after ${(n + 1) * 3} s"); return@runBlocking }
        }
        error("still in the history")
    }

    @Test fun aSuggestionSentAwayIsTaken() = runBlocking {
        val home = assertNotNull(reads.home(), "home: $notes")
        val all = home.videos + home.groups.flatMap { it.videos }
        println("HOME ${all.size} cards, ${all.count { it.notInterestedToken != null }} with a token")
        val v = home.videos.first { it.notInterestedToken != null }
        assertEquals(ActionResult.Ok, actions.notInterested(v.id, v.notInterestedToken!!))
        Thread.sleep(4000)
        val again = assertNotNull(reads.home(), "home: $notes")
        assertFalse((again.videos + again.groups.flatMap { it.videos }).any { it.id == v.id }, "suggested again at once")
    }
}
