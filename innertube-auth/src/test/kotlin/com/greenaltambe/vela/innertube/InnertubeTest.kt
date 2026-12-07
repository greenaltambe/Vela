package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.JvmDatabaseDriverFactory
import com.greenaltambe.vela.data.createDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant

private fun fixture(name: String) = InnertubeTest::class.java.getResource("/fixtures/$name")!!.readText()

class FakeTransport(val responder: (String, String, Map<String, String>, String?) -> RawResponse) : AuthTransport {
    val calls = mutableListOf<Triple<String, String, Map<String, String>>>()
    override fun execute(method: String, url: String, headers: Map<String, String>, body: String?): RawResponse {
        calls += Triple(method, url, headers)
        return responder(method, url, headers, body)
    }
}
private fun ok(body: String, vararg setCookie: String) = RawResponse(200, body, if (setCookie.isEmpty()) emptyMap() else mapOf("Set-Cookie" to setCookie.toList()), "")
private class FixedClock(val at: Instant = Instant.fromEpochSeconds(1_700_000_000)) : Clock { override fun now() = at }

private fun gov(id: String = "a1") = AccountGovernor(id, FixedClock(), { GovernorLimits(minSpacingMs = 0, browsePerMinute = 1000) })
private fun registry() = GovernorRegistry(FixedClock(), { GovernorLimits(minSpacingMs = 0, browsePerMinute = 1000) })

private fun jar(vararg extra: Cookie) = CookieJar(listOf(
    Cookie("SID", "sid-v", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/1234567890", ".youtube.com"),
    Cookie("__Secure-1PSIDTS", "old-ts", ".youtube.com")) + extra)

class InnertubeTest {
    private fun json(name: String): JsonElement = lenientJson.parseToJsonElement(fixture(name))

    @Test fun accountInfoIsReadFromTheRecordedMenu() {
        val info = InnertubeParsers.accountInfo(json("account_menu.json"))!!
        assertEquals("Test Person", info.displayName)
        assertEquals("test.person@example.com", info.email)
        assertTrue(info.avatarUrl!!.startsWith("https://example.invalid/"))
    }

    @Test fun aMenuWithoutAnActiveAccountIsSignedOut() {
        assertNull(InnertubeParsers.accountInfo(lenientJson.parseToJsonElement("""{"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"sections":[]}}}}]}""")))
    }

    @Test fun subscriptionsAreFoundInTheRecordedFeed() {
        val channels = InnertubeParsers.channels(json("subscriptions.json"))
        assertTrue(channels.size > 50, "found ${channels.size}")
        assertTrue(channels.all { it.channelId.startsWith("UCscrubbed") && it.title.isNotBlank() })
    }

    @Test fun parsersSurviveMissingAndRenamedFields() {
        val odd = lenientJson.parseToJsonElement("""{"gridChannelRenderer":{"channelId":"UC1"},"x":[{"gridChannelRenderer":{"title":{"simpleText":"T"}}}],"channelRenderer":{"channelId":"UC2","title":{"runs":[{"text":"A"},{"text":"B"}]},"thumbnail":{"thumbnails":[{"url":"//img/a.png"}]}}}""")
        val got = InnertubeParsers.channels(odd)
        assertEquals(listOf("UC2"), got.map { it.channelId })
        assertEquals("AB", got.single().title)
        assertEquals("https://img/a.png", got.single().avatarUrl)
        assertEquals(emptyList(), InnertubeParsers.channels(lenientJson.parseToJsonElement("[1,\"a\",null]")))
    }

    @Test fun sessionSignsRequestsAsTheBrowserDoes() {
        val t = FakeTransport { _, _, _, _ -> ok("{}") }
        AuthSession(jar(), gov(), t, FixedClock()).send(CallKind.BROWSE, "POST", "https://www.youtube.com/youtubei/v1/browse", "{}")
        val h = t.calls.single().third
        assertEquals("SAPISIDHASH 1700000000_6aeb9e08815c5ecdb84affddc7278a326b39e88e", h["Authorization"])
        assertEquals("0", h["X-Goog-AuthUser"]); assertEquals("https://www.youtube.com", h["Origin"]); assertEquals("https://www.youtube.com", h["X-Origin"])
        assertTrue(h["Cookie"]!!.contains("SAPISID=") && h["Cookie"]!!.contains("SID="))
    }

    @Test fun rotatedCookiesFromSetCookieAreKeptAndReported() {
        var saved: CookieJar? = null
        val t = FakeTransport { _, _, _, _ -> ok("{}", "__Secure-1PSIDTS=new-ts; Domain=.youtube.com; Path=/; Secure; HttpOnly; Expires=Wed, 21 Oct 2026 07:28:00 GMT") }
        val s = AuthSession(jar(), gov(), t, FixedClock(), onCookiesChanged = { saved = it })
        s.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x")
        assertEquals("new-ts", s.jar.get("__Secure-1PSIDTS"))
        assertEquals("new-ts", saved!!.get("__Secure-1PSIDTS"))
    }

    @Test fun http429OpensTheBreakerAndTheNextCallIsRefusedWithoutBeingSent() {
        val t = FakeTransport { _, _, _, _ -> RawResponse(429, "", mapOf("Retry-After" to listOf("7")), "") }
        val s = AuthSession(jar(), gov(), t, FixedClock())
        assertFailsWith<AuthFailure.RateLimited> { s.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x") }
        assertFailsWith<GovernorDenied> { s.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x") }
        assertEquals(1, t.calls.size)
    }

    @Test fun sorryRedirectAndUnusualTrafficPagesAreBlocksNotData() {
        val sorry = AuthSession(jar(), gov(), FakeTransport { _, _, _, _ -> RawResponse(200, "<html>captcha</html>", emptyMap(), "https://www.google.com/sorry/index?continue=x") }, FixedClock())
        assertEquals(BlockSignal.CAPTCHA, assertFailsWith<AuthFailure.Blocked> { sorry.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x") }.signal)
        val traffic = AuthSession(jar(), gov("a2"), FakeTransport { _, _, _, _ -> RawResponse(200, "<p>Our systems have detected unusual traffic</p>", emptyMap(), "https://www.youtube.com/x") }, FixedClock())
        assertEquals(BlockSignal.UNUSUAL_TRAFFIC, assertFailsWith<AuthFailure.Blocked> { traffic.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x") }.signal)
    }

    @Test fun jsonAnswersMentioningCaptchaAreNotBlocks() {
        val s = AuthSession(jar(), gov(), FakeTransport { _, _, _, _ -> ok("""{"config":"recaptcha unusual traffic"}""") }, FixedClock())
        s.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x")
    }

    @Test fun credentialsOnlyExistInTheSessionsOwnHeaders() {
        val t = FakeTransport { _, _, _, _ -> ok("{}") }
        AuthSession(jar(), gov(), t, FixedClock()).send(CallKind.BROWSE, "GET", "https://www.youtube.com/x")
        assertTrue(t.calls.single().third.keys.containsAll(listOf("Cookie", "Authorization")), "the transport sees credentials only from the session")
    }

    @Test fun unauthorizedMeansLoggedOut() {
        val s = AuthSession(jar(), gov(), FakeTransport { _, _, _, _ -> RawResponse(401, "", emptyMap(), "") }, FixedClock())
        assertFailsWith<AuthFailure.LoggedOut> { s.send(CallKind.BROWSE, "GET", "https://www.youtube.com/x") }
    }

    @Test fun clientVersionIsScrapedFromYtcfg() {
        assertEquals("2.20261001.05.00", WebClient.versionFrom("""foo "INNERTUBE_CLIENT_VERSION":"2.20261001.05.00","bar"""))
        assertNull(WebClient.versionFrom("<html></html>"))
        assertEquals("WEB", WebClient.bundled().clientName)
    }

    // --- login -----------------------------------------------------------------------------------------------

    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val secrets = InMemorySecretStore()
    private val accounts = AccountManager(db, CredentialStore(secrets))
    private fun login(t: AuthTransport) = InnertubeAccountLogin(accounts, registry(), t, clock = FixedClock())

    @Test fun importingValidCookiesCreatesAndActivatesTheAccountAndStoresOnlyGoogleCookies() = runBlocking {
        val file = jar(Cookie("unrelated", "x", ".example.com")).toNetscape()
        val r = login(FakeTransport { _, _, _, _ -> ok(fixture("account_menu.json")) }).importCookies(file)
        val account = assertIs<LoginResult.Success>(r).account
        assertEquals(account.id, accounts.active.value.id)
        assertEquals("Test Person", account.displayName)
        assertNull(accounts.cookies(account.id)!!.get("unrelated"))
        assertEquals(setOf("cookies.${account.id}"), secrets.keys())
    }

    @Test fun expiredCookiesAreRejectedWithAClearMessageAndStoreNothing() = runBlocking {
        val signedOutMenu = """{"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"sections":[]}}}}]}"""
        val r = login(FakeTransport { _, _, _, _ -> ok(signedOutMenu) }).importCookies(jar().toNetscape())
        assertTrue(assertIs<LoginResult.Failure>(r).message.contains("signed out or expired"))
        assertTrue(secrets.keys().isEmpty())
        assertEquals(1, accounts.all.value.size)
    }

    @Test fun garbageAndCookielessFilesAreRejectedWithoutANetworkCall() = runBlocking {
        val t = FakeTransport { _, _, _, _ -> error("must not be called") }
        assertIs<LoginResult.Failure>(login(t).importCookies("hello"))
        assertIs<LoginResult.Failure>(login(t).importCookies(CookieJar(listOf(Cookie("PREF", "x", ".youtube.com"))).toNetscape()))
        assertTrue(t.calls.isEmpty())
    }

    @Test fun checkSessionMarksReloginWhenSignedOutAndKeepsStateOnNetworkErrors() = runBlocking {
        val ok = login(FakeTransport { _, _, _, _ -> ok(fixture("account_menu.json")) })
        val id = (ok.importCookies(jar().toNetscape()) as LoginResult.Success).account.id
        assertEquals(AuthState.OK, ok.checkSession(id))
        val out = login(FakeTransport { _, _, _, _ -> ok("""{"actions":[]}""") })
        assertEquals(AuthState.NEEDS_RELOGIN, out.checkSession(id))
        assertEquals(AuthState.NEEDS_RELOGIN, accounts.get(id)!!.authState)
        val flaky = login(FakeTransport { _, _, _, _ -> throw java.io.IOException("offline") })
        assertEquals(AuthState.NEEDS_RELOGIN, flaky.checkSession(id), "a network error changes nothing")
    }
}

class SyncTest {
    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val accounts = AccountManager(db, CredentialStore(InMemorySecretStore()))
    private val g = accounts.addGoogle(GoogleIdentity("T", "t@example.com", null, "UCx"), jar())
    private fun sync(t: AuthTransport) = InnertubeAccountSync(accounts, registry(), db, t, clock = FixedClock())
    private val feed = FakeTransport { _, _, _, _ -> ok(fixture("subscriptions.json")) }

    @Test fun pullIsIdempotentAndNeverDeletesLocalRows() = runBlocking {
        val repo = com.greenaltambe.vela.data.SubscriptionRepository(db, g.id)
        repo.subscribe("UClocalOnly", "Local only", null, Instant.fromEpochSeconds(1))
        val first = sync(feed).pullSubscriptions()
        assertNull(first.failure); assertTrue(first.added > 50)
        val second = sync(feed).pullSubscriptions()
        assertEquals(0, second.added); assertEquals(first.added, second.alreadyHad)
        assertTrue(repo.isSubscribed("UClocalOnly"))
        assertEquals(first.added + 1, repo.all().size)
    }

    @Test fun withRemovalAskedForOnlyChannelsNoLongerFollowedGo() = runBlocking {
        val repo = com.greenaltambe.vela.data.SubscriptionRepository(db, g.id)
        val long = Instant.fromEpochSeconds(1)
        repo.subscribe("UCgone", "Unfollowed on YouTube", null, long)
        repo.subscribe("UCjust", "Just subscribed", null, FixedClock().at)
        repo.subscribe("UCwaiting", "Waiting to be sent", null, long)
        repo.subscribe("@handle", "No real id", null, long)
        val waiting = com.greenaltambe.vela.auth.DbPendingWrites(db)
        waiting.put(com.greenaltambe.vela.auth.PendingWrite(g.id, "sub:UCwaiting", "1", 1))
        var asked = 0
        val r = sync(feed).pullSubscriptions(removeMissing = true) { asked++ }
        assertEquals(1, r.removed, r.note); assertEquals(1, asked, "a safety copy first")
        assertTrue(!repo.isSubscribed("UCgone"))
        for (kept in listOf("UCjust", "UCwaiting", "@handle")) assertTrue(repo.isSubscribed(kept), kept)
        assertEquals(0, sync(feed).pullSubscriptions(removeMissing = true) { asked++ }.removed); assertEquals(1, asked)
    }

    @Test fun nothingIsRemovedWhenItLooksWrongOrTheBackupFails() = runBlocking {
        val repo = com.greenaltambe.vela.data.SubscriptionRepository(db, g.id)
        repo.subscribe("UCgone", "Gone", null, Instant.fromEpochSeconds(1))
        val refused = sync(feed).pullSubscriptions(removeMissing = true) { error("disk full") }
        assertEquals(0, refused.removed); assertTrue("backup" in refused.note!!); assertTrue(repo.isSubscribed("UCgone"))
        // The first page, then the server fails: a part of the list proves nothing.
        var pages = 0
        val first = """{"items":[{"channelRenderer":{"channelId":"UCfirst","title":{"simpleText":"First"}}},{"continuationCommand":{"token":"next"}}]}"""
        val cut = FakeTransport { _, _, _, _ -> if (pages++ == 0) ok(first) else RawResponse(500, "", emptyMap(), "") }
        val part = sync(cut).pullSubscriptions(removeMissing = true)
        assertEquals(0, part.removed); assertTrue("not read to its end" in part.note!!, part.note)
        // Far more here than YouTube lists.
        repeat(200) { repo.subscribe("UCmany$it", "Many $it", null, Instant.fromEpochSeconds(1)) }
        val many = sync(feed).pullSubscriptions(removeMissing = true)
        assertEquals(0, many.removed); assertTrue("did not load" in many.note!!, many.note)
        assertTrue(repo.isSubscribed("UCmany5"))
    }

    @Test fun theBellsSetOnYouTubeAreTakenExceptOneWaitingToBeSent() = runBlocking {
        fun row(id: String, state: Int) = """{"channelRenderer":{"channelId":"$id","title":{"simpleText":"$id"},"subscribeButton":{"subscribeButtonRenderer":{"notificationPreferenceButton":{"subscriptionNotificationToggleButtonRenderer":{
            "states":[{"stateId":2,"state":{"buttonRenderer":{"icon":{"iconType":"NOTIFICATIONS_ACTIVE"}}}},{"stateId":3,"state":{"buttonRenderer":{"icon":{"iconType":"NOTIFICATIONS_NONE"}}}},{"stateId":0,"state":{"buttonRenderer":{"icon":{"iconType":"NOTIFICATIONS_OFF"}}}}],
            "currentStateId":$state}}}}}}"""
        val page = """{"items":[${row("UCall", 2)},${row("UCpers", 3)},${row("UCnone", 0)},${row("UCwait", 0)}]}"""
        val repo = com.greenaltambe.vela.data.SubscriptionRepository(db, g.id)
        repo.subscribe("UCpers", "pers", null, Instant.fromEpochSeconds(1)); repo.setNotifyLevel("UCpers", com.greenaltambe.vela.data.NotifyLevel.ALL)
        repo.subscribe("UCwait", "wait", null, Instant.fromEpochSeconds(1)); repo.setNotifyLevel("UCwait", com.greenaltambe.vela.data.NotifyLevel.ALL)
        // Set to All here, not yet sent: YouTube still shows the old bell, which must not undo it.
        com.greenaltambe.vela.auth.DbPendingWrites(db).put(com.greenaltambe.vela.auth.PendingWrite(g.id, "bell:UCwait", "ALL", 1))
        sync(FakeTransport { _, _, _, _ -> ok(page) }).pullSubscriptions()
        val levels = repo.notifyLevels()
        assertEquals(com.greenaltambe.vela.data.NotifyLevel.ALL, levels["UCall"], "a new channel comes with its bell")
        assertEquals(com.greenaltambe.vela.data.NotifyLevel.PERSONALIZED, levels["UCpers"], "YouTube's bell replaces the one here")
        assertEquals(com.greenaltambe.vela.data.NotifyLevel.NONE, levels["UCnone"])
        assertEquals(com.greenaltambe.vela.data.NotifyLevel.ALL, levels["UCwait"], "a change waiting to be sent is kept")
    }

    @Test fun otherAccountsRowsAreUntouched() = runBlocking {
        val local = com.greenaltambe.vela.data.SubscriptionRepository(db)
        sync(feed).pullSubscriptions()
        assertEquals(0, local.all().size)
    }

    @Test fun failedPullKeepsExistingRowsAndSignedOutMarksRelogin() = runBlocking {
        val repo = com.greenaltambe.vela.data.SubscriptionRepository(db, g.id)
        repo.subscribe("UC1", "One", null, Instant.fromEpochSeconds(1))
        val offline = sync(FakeTransport { _, _, _, _ -> throw java.io.IOException("offline") }).pullSubscriptions()
        assertNotNull(offline.failure); assertEquals(1, repo.all().size)
        val empty = sync(FakeTransport { _, _, _, _ -> ok("{}") }).pullSubscriptions()
        assertNotNull(empty.failure); assertEquals(1, repo.all().size, "an empty answer must not wipe or replace anything")
        val out = sync(FakeTransport { _, _, _, _ -> RawResponse(401, "", emptyMap(), "") }).pullSubscriptions()
        assertTrue(out.failure!!.contains("Signed out"))
        assertEquals(AuthState.NEEDS_RELOGIN, accounts.get(g.id)!!.authState)
        assertEquals(1, repo.all().size)
    }

    @Test fun noSignedInAccountMeansNothingHappens() = runBlocking {
        accounts.switchTo("local")
        val t = FakeTransport { _, _, _, _ -> error("no call expected") }
        assertNotNull(sync(t).pullSubscriptions().failure); assertTrue(t.calls.isEmpty())
    }
}
