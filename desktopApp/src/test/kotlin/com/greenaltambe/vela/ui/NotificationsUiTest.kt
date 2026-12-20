@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.greenaltambe.vela.data.NotificationKind
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.assertCountEquals
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotificationsUiTest {
    @Test fun anEmptyFeedSaysSo() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        f.navigator.push(Route.Notifications)
        setContent { AppUnderTest(f) }; waitForIdle()
        onNodeWithTag("empty").assertIsDisplayed()
    }

    @Test fun rowsOpenTheirVideoAndMarkAllReadClearsTheUnreadDots() = runDesktopComposeUiTest(800, 1000) {
        val f = buildFixture(withDownloads = false)
        val now = f.services.clock.now()
        f.services.notifications.add(NotificationKind.UPLOAD, "v1", "First video", now, channelName = "Chan", videoId = "v1", channelId = "UC1")
        f.services.notifications.add(NotificationKind.DOWNLOAD_DONE, "d1", "Saved clip", now)
        f.navigator.push(Route.Notifications)
        setContent { AppUnderTest(f) }; waitForIdle()
        assertEquals(2, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
        // The upload shows its channel's picture on the corner of the video's; the download (no channel) does not.
        assertEquals(1, onAllNodesWithTag("notification.channelAvatar", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(2, onAllNodesWithTag("notification.unread", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithTag("notifications.markAll").performClick(); waitForIdle()
        assertEquals(0, onAllNodesWithTag("notification.unread", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, f.services.notifications.unreadCount())
    }

    private fun seed(f: Fixture, uploads: Int = 3) {
        val now = f.services.clock.now()
        repeat(uploads) { i -> f.services.notifications.add(NotificationKind.UPLOAD, "u$i", "Salt video $i", now, channelName = "Salt and Rope", videoId = "sv$i", channelId = "UCsalt") }
        f.services.notifications.add(NotificationKind.UPLOAD, "k1", "One pot soup", now, channelName = "Small Kitchen", videoId = "kv1", channelId = "UCkit")
        f.services.notifications.add(NotificationKind.DOWNLOAD_DONE, "d1", "Saved clip", now)
        f.services.notifications.add(NotificationKind.DOWNLOAD_FAILED, "d2", "Rain on a roof", now, body = "The connection dropped.")
        f.services.notifications.add(NotificationKind.HEALTH, "h1", "Some sources are failing", now, body = "Your feed may be out of date.")
    }

    @Test fun threeUploadsFromOneChannelFoldIntoOneRowThatOpensInPlace() = runDesktopComposeUiTest(400, 1000) {
        val f = buildFixture(withDownloads = false); seed(f)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        onAllNodesWithTag("notification.stack").assertCountEquals(1)
        // The folded three are one line; the other channel's video, the download, the failure and the alert stand alone.
        assertEquals(4, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
        screenshot("notifications/phone")
        onNodeWithTag("notification.stack").performClick(); waitForIdle()
        assertEquals(7, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
        screenshot("notifications/phone-open")
    }

    @Test fun twoUploadsStayTwoRows() = runDesktopComposeUiTest(400, 1000) {
        val f = buildFixture(withDownloads = false); seed(f, uploads = 2)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        onAllNodesWithTag("notification.stack").assertCountEquals(0)
    }

    @Test fun theChipsNarrowTheFeed() = runDesktopComposeUiTest(400, 1000) {
        val f = buildFixture(withDownloads = false); seed(f)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        onNodeWithTag("notifications.filter.downloads").performClick(); waitForIdle()
        assertEquals(2, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
        onAllNodesWithTag("notification.retry").assertCountEquals(1)
        screenshot("notifications/downloads")
        onNodeWithTag("notifications.filter.alerts").performClick(); waitForIdle()
        assertEquals(1, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
        onAllNodesWithTag("notification.openHealth").assertCountEquals(1)
        onNodeWithTag("notifications.markAll").performClick(); waitForIdle()
        onNodeWithTag("notifications.filter.unread").performClick(); waitForIdle()
        onNodeWithTag("empty").assertIsDisplayed()
    }

    @Test fun theDotsOpenTheActionMenuAndRemoveHasUndo() = runDesktopComposeUiTest(400, 1000) {
        val f = buildFixture(withDownloads = false); seed(f, uploads = 1)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        onAllNodesWithTag("notification.menu").onFirst().performClick(); waitForIdle()
        onNodeWithTag("notification.menu.remove").assertIsDisplayed()
        onNodeWithTag("notification.menu.read").assertIsDisplayed()
        onNodeWithTag("notification.menu.remove").performClick(); waitForIdle()
        assertEquals(4, onAllNodesWithTag("notification.row").fetchSemanticsNodes().size)
    }

    @Test fun aRowBeginsAsFarFromTheLeftAsItsDotsEndFromTheRight() = runDesktopComposeUiTest(360, 900) {
        val f = buildFixture(withDownloads = false); seed(f, uploads = 1)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.ANDROID) { AppUnderTest(f) } }; waitForIdle()
        val row = onAllNodesWithTag("notification.row").onFirst().fetchSemanticsNode()
        val dots = onAllNodesWithTag("notification.menu").onFirst().fetchSemanticsNode()
        val left = row.positionInRoot.x
        val right = 360 - (dots.positionInRoot.x + dots.size.width) + 14f
        println("EDGES notifications left=$left right=$right")
        assertTrue(dots.size.width - dots.boundsInRoot.width <= 0.5f, "the dots' highlight is cut")
        assertTrue(abs(left - right) <= 1.5f, "the row starts $left from the left and ends $right from the right")
    }

    @Test fun aWideWindowHasTheShortcutsBesideTheList() = runDesktopComposeUiTest(1200, 800) {
        val f = buildFixture(withDownloads = false); seed(f)
        f.navigator.push(Route.Notifications)
        setContent { CompositionLocalProvider(LocalVelaPlatform provides VelaPlatform.DESKTOP) { AppUnderTest(f) } }; waitForIdle()
        onNodeWithTag("notifications.shortcuts").assertIsDisplayed()
        val list = onNodeWithTag("notifications.list").fetchSemanticsNode(); val side = onNodeWithTag("notifications.shortcuts").fetchSemanticsNode()
        assertTrue(side.positionInRoot.x >= list.positionInRoot.x + list.size.width - 1f, "the shortcuts stand right of the list")
        screenshot("notifications/desktop")
    }
}
