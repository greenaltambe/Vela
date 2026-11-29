@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The channel page and the channel list send subscribe and unsubscribe to the account, as the video page does. */
class SubscribeEverywhereUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "AbCdEfGhIjKlMnOp/12345", ".youtube.com")))
    private val identity = GoogleIdentity("Test Person", "test.person@example.com", null, "UCtest")

    private class Recording(var answer: ActionResult = ActionResult.Ok) : AccountActions {
        val calls = mutableListOf<String>()
        private fun log(s: String): ActionResult { calls += s; return answer }
        override suspend fun subscribe(channelId: String) = log("subscribe $channelId")
        override suspend fun unsubscribe(channelId: String) = log("unsubscribe $channelId")
        override suspend fun rate(videoId: String, rating: VideoRating) = log("rate")
        override suspend fun addToPlaylist(playlistId: String, videoId: String) = log("add")
        override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = log("remove")
        override suspend fun createPlaylist(title: String) = log("create") to "PL1"
        override suspend fun renamePlaylist(playlistId: String, title: String) = log("rename")
        override suspend fun deletePlaylist(playlistId: String) = log("delete")
    }

    private fun Fixture.signInAndFollow(channelId: String) {
        services.accounts.addGoogle(identity, jar)
        services.subscriptions.subscribe(channelId, "Followed", null, services.clock.now())
    }

    @Test fun theChannelListUnsubscribesOnTheAccount() = runDesktopComposeUiTest(800, 1000) {
        val actions = Recording()
        val f = buildFixture(actions = actions)
        f.signInAndFollow("UCfollowed")
        f.navigator.push(Route.ManageSubscriptions)
        setContent { AppUnderTest(f) }; waitForIdle()
        onAllNodesWithTag("subs.channelMenu")[0].performClick(); waitForIdle()
        onNodeWithTag("subs.unsubscribe").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.isNotEmpty() }
        assertEquals("unsubscribe UCfollowed", actions.calls.single())
        assertTrue(!f.services.subscriptions.isSubscribed("UCfollowed"))
    }

    @Test fun aRefusedUnsubscribeFromTheListIsPutBack() = runDesktopComposeUiTest(800, 1000) {
        val actions = Recording(ActionResult.Failed("Account traffic is paused."))
        val f = buildFixture(actions = actions)
        f.signInAndFollow("UCfollowed")
        f.navigator.push(Route.ManageSubscriptions)
        setContent { AppUnderTest(f) }; waitForIdle()
        onAllNodesWithTag("subs.channelMenu")[0].performClick(); waitForIdle()
        onNodeWithTag("subs.unsubscribe").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.isNotEmpty() && f.services.subscriptions.isSubscribed("UCfollowed") }
    }

    @Test fun theChannelPageSubscribesAndUnsubscribesOnTheAccount() = runDesktopComposeUiTest(800, 1000) {
        val actions = Recording()
        val f = buildFixture(actions = actions)
        f.services.accounts.addGoogle(identity, jar)
        f.navigator.push(Route.Channel("UCpage", "Some channel"))
        setContent { AppUnderTest(f) }; waitForIdle()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("channel.subscribe").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("channel.subscribe").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.size == 1 }
        onNodeWithTag("channel.subscribe").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.size == 2 }
        assertEquals(listOf("subscribe", "unsubscribe"), actions.calls.map { it.substringBefore(' ') })
        assertTrue(actions.calls.all { it.substringAfter(' ').startsWith("UC") }, actions.calls.toString())
    }
}
