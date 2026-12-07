package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.*
import com.greenaltambe.vela.data.NotifyLevel
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The bell on the THROWAWAY account (VELA_TEST_COOKIES): the inbox is read and parsed, every listed channel shows its bell, and one channel's bell
 * is changed with params Vela builds itself, read back, and put back as it was (two writes).
 */
class LiveBellTest {
    private val jar = LiveCookies.jarOrSkip()
    private val audit = mutableListOf<AuditEntry>()
    private val governor = AccountGovernor("live-bell", limits = { GovernorLimits(writesPerHour = 6, browsePerMinute = 20) }, audit = { audit += it })
    private val client = InnertubeClient(AuthSession(jar, governor))

    private fun bellOf(channelId: String) = client.subscriptions(maxPages = 3).firstOrNull { it.channelId == channelId }?.bell

    @Test fun inboxAndBellRoundTrip() {
        val inbox = client.notificationInbox()
        println("INBOX items=${inbox.size} videos=${inbox.count { it.videoId != null }} unread=${inbox.count { !it.read }}")
        val subs = client.subscriptions(maxPages = 3)
        println("BELLS " + subs.groupingBy { it.bell }.eachCount())
        assertTrue(subs.isNotEmpty() && subs.all { it.bell != null }, "every listed channel shows its bell")
        val ch = subs.first { it.bell == NotifyLevel.PERSONALIZED }.channelId
        client.setBell(ch, NotifyLevel.NONE); Thread.sleep(3000)
        val changed = bellOf(ch)
        client.setBell(ch, NotifyLevel.PERSONALIZED); Thread.sleep(3000)
        val restored = bellOf(ch)
        println("BELL channel=$ch changed=$changed restored=$restored")
        println("AUDIT " + audit.groupBy { "${it.kind}:${it.result}" }.mapValues { it.value.size })
        assertEquals(NotifyLevel.NONE, changed)
        assertEquals(NotifyLevel.PERSONALIZED, restored)
    }
}
