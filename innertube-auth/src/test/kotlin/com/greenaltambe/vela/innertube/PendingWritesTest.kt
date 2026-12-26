package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.SubscriptionRepository
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Changes held back by the hourly limit: kept in the database, sent later, given up on only after real refusals. */
class PendingWritesTest {
    private class MovingClock(var ahead: Duration = Duration.ZERO) : Clock { override fun now() = Instant.fromEpochSeconds(1_700_000_000) + ahead }
    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore()))
    private val account = accounts.addGoogle(GoogleIdentity("T", "t@example.com", null, "UCx"), CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/12345", ".youtube.com"))))
    private val clock = MovingClock()
    private val registry = GovernorRegistry(clock, { GovernorLimits(minSpacingMs = 0, browsePerMinute = 100, writesPerHour = 1) })
    private val sent = mutableListOf<String>()
    private var status = 200
    private var offline = false
    private var answer: (String, String) -> String = { _, _ -> """{"responseContext":{}}""" }
    private val transport = FakeTransport { _, url, _, body ->
        if (offline) throw java.io.IOException("no route")
        sent += url.substringAfter("/v1/").substringBefore('?') + " " + body.orEmpty().toString().substringAfter("channelIds", "")
        RawResponse(status, answer(url, body.orEmpty()), emptyMap(), "")
    }
    private var paused = false
    private fun actions() = InnertubeAccountActions(accounts, registry, transport, WebClient("WEB", "2.0", "en", "US", "UA"), clock, pending = DbPendingWrites(db), paused = { paused })

    /** Uses up the hour's one write, so [change] waits. */
    private suspend fun InnertubeAccountActions.queue(change: suspend InnertubeAccountActions.() -> ActionResult) {
        assertEquals(ActionResult.Ok, subscribe("UCfirst")); assertIs<ActionResult.Queued>(change()); sent.clear()
    }

    @Test fun aWaitingUnsubscribeSurvivesARestartAndIsSentOnce() = runBlocking<Unit> {
        actions().queue { unsubscribe("UCwait") }
        val afterRestart = actions()
        assertEquals(1, afterRestart.queuedCount)
        clock.ahead = 2.hours
        afterRestart.sendDue()
        assertEquals(1, sent.size); assertTrue(sent.single().startsWith("subscription/unsubscribe") && "UCwait" in sent.single(), sent.single())
        assertEquals(0, afterRestart.queuedCount)
    }

    @Test fun nothingIsSentWhileIncognitoOrOffline() = runBlocking<Unit> {
        val actions = actions()
        actions.queue { unsubscribe("UCwait") }
        clock.ahead = 2.hours
        paused = true; actions.sendDue()
        assertTrue(sent.isEmpty())
        paused = false; offline = true
        repeat(8) { clock.ahead += 2.hours; actions.sendDue() }
        assertEquals(1, actions.queuedCount, "no connection is never a reason to give up")
        assertNull(actions.problems.value)
    }

    @Test fun aChangeYouTubeKeepsRefusingIsDroppedAndSaid() = runBlocking<Unit> {
        val actions = actions()
        actions.queue { unsubscribe("UCwait") }
        status = 400
        repeat(5) { clock.ahead += 2.hours; actions.sendDue() }
        assertEquals(0, actions.queuedCount)
        assertTrue(actions.problems.value!!.startsWith("Could not unsubscribe on your YouTube account"), actions.problems.value)
    }

    @Test fun aWaitingChangeIsSentForItsAccountEvenWhenAnotherIsActive() = runBlocking<Unit> {
        val actions = actions()
        actions.queue { unsubscribe("UCwait") }
        accounts.switchTo("local")
        clock.ahead = 2.hours
        actions.sendDue()
        assertEquals(1, sent.size); assertEquals(0, actions.queuedCount)
    }

    @Test fun aNewerChangeReplacesTheWaitingOne() = runBlocking<Unit> {
        val actions = actions()
        actions.queue { unsubscribe("UCwait") }
        clock.ahead = 2.hours
        assertEquals(ActionResult.Ok, actions.subscribe("UCwait"))
        assertEquals(0, actions.queuedCount, "the older unsubscribe must not be sent after it")
    }

    @Test fun waitingUnsubscribesAreKnownToTheSubscriptionRead() = runBlocking<Unit> {
        actions().queue { unsubscribe("UCwait") }
        assertEquals(setOf("UCwait"), DbPendingWrites(db).unsubscribing(account.id))
    }

    @Test fun removingTheAccountForgetsItsWaitingChanges() = runBlocking<Unit> {
        actions().queue { unsubscribe("UCwait") }
        accounts.remove(account.id)
        assertTrue(DbPendingWrites(db).all().isEmpty())
    }

    // ---- the history and "Not interested" ----

    private fun taken(yes: Boolean) = """{"feedbackResponses":[{"isProcessed":$yes}]}"""
    private fun historyWith(vararg videos: String) = """{"contents":[{"itemSectionRenderer":{"header":{"itemSectionHeaderRenderer":{"title":{"runs":[{"text":"Today"}]}}},"contents":[${videos.joinToString(",") { """{"lockupViewModel":{"contentId":"$it","contentType":"LOCKUP_CONTENT_TYPE_VIDEO","metadata":{"lockupMetadataViewModel":{"title":{"content":"T"}}},"menu":{"listItemViewModel":{"leadingImage":{"sources":[{"clientResource":{"imageName":"DELETE"}}]},"tap":{"feedbackEndpoint":{"feedbackToken":"fresh-$it"}}}}}}""" }}]}}]}"""
    private fun paths() = sent.map { it.substringBefore(' ') }

    @Test fun aVideoLeavesTheHistoryWithItsTokenInOneCall() = runBlocking<Unit> {
        answer = { _, _ -> taken(true) }
        assertEquals(ActionResult.Ok, actions().removeFromHistory("v1", "known")); assertEquals(listOf("feedback"), paths())
    }

    @Test fun withAnOldTokenOrNoneTheVideoIsLookedForAndNotFindingItIsFine() = runBlocking<Unit> {
        answer = { url, body -> if ("feedback" in url) taken("fresh-v1" in body) else historyWith("v0", "v1") }
        assertEquals(ActionResult.Ok, actions().removeFromHistory("v1", null)); assertEquals(listOf("browse", "feedback"), paths())
        sent.clear(); clock.ahead = 2.hours
        assertEquals(ActionResult.Ok, actions().removeFromHistory("gone", null)); assertEquals(listOf("browse"), paths())
    }

    @Test fun aRefusedNotInterestedIsAFailure() = runBlocking<Unit> {
        answer = { _, _ -> taken(false) }
        assertIs<ActionResult.Failed>(actions().notInterested("v1", "t"))
        answer = { _, _ -> taken(true) }; clock.ahead = 2.hours
        assertEquals(ActionResult.Ok, actions().notInterested("v1", "t"))
    }

    @Test fun inIncognitoARemovalWaitsAndIsSentAfterwards() = runBlocking<Unit> {
        answer = { _, _ -> taken(true) }
        paused = true
        val actions = actions()
        assertIs<ActionResult.Queued>(actions.removeFromHistory("v1", "known"))
        assertTrue(sent.isEmpty(), "no request uses the account in incognito"); assertEquals(setOf("v1"), actions.waitingHistoryRemovals())
        paused = false; clock.ahead = 2.hours; actions.sendDue()
        assertEquals(listOf("feedback"), paths()); assertTrue(actions.waitingHistoryRemovals().isEmpty())
    }
}
