@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.NotifyLevel
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock

/** The bell menus (report 250): signed out Personalized is "In app only" and stays on the device; signed in a change is sent to the account, a refusal puts it back. */
class BellUiTest {
    private val jar = CookieJar(listOf(Cookie("SID", "s", ".google.com"), Cookie("SAPISID", "p", ".youtube.com")))
    private class Recording(var answer: ActionResult = ActionResult.Ok) : AccountActions {
        val calls = mutableListOf<String>()
        override suspend fun setNotifyLevel(channelId: String, level: NotifyLevel): ActionResult { calls += "bell $channelId $level"; return answer }
        override suspend fun subscribe(channelId: String) = ActionResult.Ok
        override suspend fun unsubscribe(channelId: String) = ActionResult.Ok
        override suspend fun rate(videoId: String, rating: VideoRating) = ActionResult.Ok
        override suspend fun addToPlaylist(playlistId: String, videoId: String) = ActionResult.Ok
        override suspend fun removeFromPlaylist(playlistId: String, videoId: String) = ActionResult.Ok
        override suspend fun createPlaylist(title: String) = ActionResult.Ok to null
        override suspend fun renamePlaylist(playlistId: String, title: String) = ActionResult.Ok
        override suspend fun deletePlaylist(playlistId: String) = ActionResult.Ok
    }

    private fun ComposeUiTest.openChannels(f: Fixture) {
        f.services.subscriptions.subscribe("UCbell", "Bell channel", null, Clock.System.now())
        f.navigator.push(Route.ManageSubscriptions)
        setContent { AppUnderTest(f) }
        waitForIdle()
    }

    @Test fun signedOutPersonalizedIsInAppOnlyAndNothingIsSent() = runDesktopComposeUiTest(800, 1200) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions)
        openChannels(f)
        onAllNodesWithText("In app only", substring = true).onFirst().assertExists()
        assertTrue(onAllNodesWithText("Personalized", substring = true).fetchSemanticsNodes().isEmpty(), "no 'Personalized' while signed out")
        onAllNodesWithTag("channel.bell").onFirst().performClick(); waitForIdle()
        onNodeWithText("Every new video, listed in Notifications only.").assertExists()
        onNodeWithTag("channel.bell.ALL").performClick(); waitForIdle()
        assertEquals(NotifyLevel.ALL, f.services.subscriptions.notifyLevel("UCbell"))
        assertTrue(actions.calls.isEmpty(), actions.calls.toString())
    }

    @Test fun signedInTheBellReachesTheAccountAndARefusalPutsItBack() = runDesktopComposeUiTest(800, 1200) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions)
        f.services.accounts.addGoogle(GoogleIdentity("Bell Person", "bell@example.com", null, "UCme"), jar)
        openChannels(f)
        onAllNodesWithText("Personalized", substring = true).onFirst().assertExists()
        onAllNodesWithTag("channel.bell").onFirst().performClick(); waitForIdle()
        onNodeWithText("Only the videos YouTube picks for you, here and as a system notification.").assertExists()
        onNodeWithTag("channel.bell.NONE").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.isNotEmpty() }
        assertEquals(listOf("bell UCbell NONE"), actions.calls)
        assertEquals(NotifyLevel.NONE, f.services.subscriptions.notifyLevel("UCbell"))
        actions.answer = ActionResult.Failed("Account traffic is paused.")
        onAllNodesWithTag("channel.bell").onFirst().performClick(); waitForIdle()
        onNodeWithTag("channel.bell.ALL").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.size == 2 && f.services.subscriptions.notifyLevel("UCbell") == NotifyLevel.NONE }
        assertEquals(NotifyLevel.NONE, f.services.subscriptions.notifyLevel("UCbell"), "the refused change was put back")
    }

    @Test fun signedInSettingEveryChannelAsksFirstThenSendsEachChange() = runDesktopComposeUiTest(800, 1200) {
        val actions = Recording()
        val f = buildFixture(withDownloads = false, actions = actions)
        f.services.accounts.addGoogle(GoogleIdentity("Bell Person", "bell@example.com", null, "UCme"), jar)
        f.services.subscriptions.subscribe("UCbell2", "Second", null, Clock.System.now())
        openChannels(f)
        onNodeWithTag("subs.notifyAll.ALL").performClick(); waitForIdle()
        onNodeWithText("Set 2 channels to All?").assertExists()
        assertTrue(actions.calls.isEmpty(), "nothing before the answer")
        onNodeWithTag("subs.notifyAll.confirm").performClick(); waitForIdle()
        waitUntil(timeoutMillis = 3_000) { actions.calls.size == 2 }
        assertEquals(setOf("bell UCbell ALL", "bell UCbell2 ALL"), actions.calls.toSet())
        assertEquals(NotifyLevel.ALL, f.services.subscriptions.notifyLevel("UCbell2"))
    }
}
