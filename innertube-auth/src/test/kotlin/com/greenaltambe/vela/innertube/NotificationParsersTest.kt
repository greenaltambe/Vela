package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.data.NotifyLevel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The bell and inbox parts of YouTube's answers, in the shapes measured on the test account (2026-12-07, report 250). */
class NotificationParsersTest {
    private fun json(s: String): JsonElement = Json.parseToJsonElement(s)

    @Test fun bellParamsAreTheOnesYouTubeHandsOut() {
        // Copied from the bell menus of `FEchannels` on the test account.
        assertEquals("ChhVQ29PSmhRSFZqdFJNMU9iWFg3eGlYSEESAggCGAAgBFIICgIIARIAGAA%3D", InnertubeParsers.bellParams("UCoOJhQHVjtRM1ObXX7xiXHA", NotifyLevel.ALL))
        assertEquals("ChhVQ29PSmhRSFZqdFJNMU9iWFg3eGlYSEESAggBGAAgBFIICgIIARIAGAA%3D", InnertubeParsers.bellParams("UCoOJhQHVjtRM1ObXX7xiXHA", NotifyLevel.PERSONALIZED))
        assertEquals("ChhVQ29PSmhRSFZqdFJNMU9iWFg3eGlYSEESAggDGAAgBFIICgIIARIAGAA%3D", InnertubeParsers.bellParams("UCoOJhQHVjtRM1ObXX7xiXHA", NotifyLevel.NONE))
        assertEquals("ChhVQ3RSRm1TeUw0ZlNMUWtuLXdNcWxtZEESAggDGAAgBFIICgIIARIAGAA%3D", InnertubeParsers.bellParams("UCtRFmSyL4fSLQkn-wMqlmdA", NotifyLevel.NONE))
    }

    private fun channelRow(id: String, current: Int?) = """
        {"channelRenderer": {"channelId": "$id", "title": {"simpleText": "Name $id"}, "thumbnail": {"thumbnails": [{"url": "//yt3/x.jpg"}]},
         "subscribeButton": {"subscribeButtonRenderer": {"notificationPreferenceButton": {"subscriptionNotificationToggleButtonRenderer": {
           "states": [
             {"stateId": 2, "state": {"buttonRenderer": {"icon": {"iconType": "NOTIFICATIONS_ACTIVE"}}}},
             {"stateId": 3, "state": {"buttonRenderer": {"icon": {"iconType": "NOTIFICATIONS_NONE"}}}},
             {"stateId": 0, "state": {"buttonRenderer": {"icon": {"iconType": "NOTIFICATIONS_OFF"}}}}
           ]${current?.let { ", \"currentStateId\": $it" } ?: ""}
         }}}}}}"""

    @Test fun eachSubscribedChannelCarriesItsBell() {
        val page = json("""{"items": [${channelRow("UCa", 2)}, ${channelRow("UCb", 3)}, ${channelRow("UCc", 0)}, ${channelRow("UCd", null)},
            {"channelRenderer": {"channelId": "UCe", "title": {"simpleText": "No bell"}}}]}""")
        val bells = InnertubeParsers.channels(page).associate { it.channelId to it.bell }
        assertEquals(mapOf("UCa" to NotifyLevel.ALL, "UCb" to NotifyLevel.PERSONALIZED, "UCc" to NotifyLevel.NONE, "UCd" to null, "UCe" to null), bells)
    }

    @Test fun theInboxKeepsVideosAndPostsApart() {
        val inbox = json("""{"actions": [{"openPopupAction": {"popup": {"multiPageMenuRenderer": {"sections": [{"multiPageMenuNotificationSectionRenderer": {"items": [
            {"notificationRenderer": {"notificationId": "1", "read": false, "shortMessage": {"simpleText": "A uploaded: Video"},
              "navigationEndpoint": {"commandMetadata": {"webCommandMetadata": {"url": "/watch?v=abcdefghijk"}}, "watchEndpoint": {"videoId": "abcdefghijk"}}}},
            {"notificationRenderer": {"notificationId": "2", "read": true, "shortMessage": {"simpleText": "B uploaded a Short"},
              "navigationEndpoint": {"commandMetadata": {"webCommandMetadata": {"url": "/shorts/zyxwvutsrqp"}}, "reelWatchEndpoint": {"videoId": "zyxwvutsrqp"}}}},
            {"notificationRenderer": {"notificationId": "3", "read": false, "shortMessage": {"simpleText": "C posted \"hello\""},
              "navigationEndpoint": {"commandMetadata": {"webCommandMetadata": {"url": "/post/Ugkx"}}, "browseEndpoint": {"browseId": "FEpost_detail"}}}}
        ]}}]}}}}]}""")
        val items = InnertubeParsers.notificationInbox(inbox)
        assertEquals(listOf("abcdefghijk", "zyxwvutsrqp", null), items.map { it.videoId })
        assertEquals(listOf(false, true, false), items.map { it.read })
        assertEquals("C posted \"hello\"", items[2].message)
        assertNull(InnertubeParsers.notificationInbox(json("{}")).firstOrNull())
    }
}
