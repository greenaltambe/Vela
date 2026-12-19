package com.greenaltambe.vela.feed

import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.data.SubscribedChannel
import com.greenaltambe.vela.feed.FeedDay.EARLIER
import com.greenaltambe.vela.feed.FeedDay.THIS_WEEK
import com.greenaltambe.vela.feed.FeedDay.TODAY
import com.greenaltambe.vela.feed.FeedDay.YESTERDAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class SubscriptionDaysTest {
    private val now = Instant.parse("2026-03-10T09:00:00Z")

    @Test fun daysGoByTheViewersCalendar() {
        assertEquals(listOf(TODAY, YESTERDAY, THIS_WEEK, THIS_WEEK, EARLIER, EARLIER), listOf(now - 2.hours, now - 10.hours, now - 2.days, now - 6.days, now - 7.days, null).map { feedDay(it, now, 0) })
        assertEquals(TODAY, feedDay(now - 10.hours, now, 330), "half past four in the morning where the viewer is")
        assertEquals(TODAY, feedDay(now + 1.days, now, 0), "a premiere")
    }

    private fun days(today: Int, yesterday: Int = 0, week: Int = 0, earlier: Int = 0) = List(today) { TODAY } + List(yesterday) { YESTERDAY } + List(week) { THIS_WEEK } + List(earlier) { EARLIER }
    private fun List<FeedMark>.said() = map { m -> "${m.at} " + when (m) { is FeedMark.Heading -> m.title; is FeedMark.Shorts -> "shorts"; is FeedMark.UpToDate -> "seen" } }

    @Test fun onAPhoneEveryDayHasItsHeading() = assertEquals(
        listOf("0 Today", "2 Yesterday", "4 shorts", "5 seen", "5 This week", "6 Earlier"), feedMarks(days(2, 3, 1, 4), 1, 4, 5).said(),
    )

    @Test fun inAGridADayTooShortForARowSharesItsHeading() {
        assertEquals(listOf("0 Today and yesterday", "4 shorts", "4 This week"), feedMarks(days(2, 2, 5), 4, 4, null).said())
        assertEquals(listOf("0 Today", "5 Yesterday, this week and earlier"), feedMarks(days(5, 1, 1, 9), 4, null, null).said())
    }

    @Test fun blocksWaitForTheEndOfARowButNotPastTheirDay() {
        assertEquals(listOf("0 Today", "6 shorts", "9 seen"), feedMarks(days(20), 3, 4, 7).said())
        assertEquals(listOf("0 Today", "5 seen", "5 Yesterday"), feedMarks(days(5, 9), 4, null, 5).said(), "the line ends with the day")
    }

    @Test fun theLineStandsOnTopWhenNothingIsNewAndAtTheEndWhenAllIs() {
        assertEquals(listOf("0 seen", "0 Today"), feedMarks(days(3), 1, null, 0).said())
        assertEquals(listOf("0 Today", "3 shorts", "3 seen"), feedMarks(days(3), 1, 4, 3).said())
        assertEquals(listOf("0 shorts"), feedMarks(emptyList(), 1, 4, null).said())
    }

    private fun channel(name: String, newest: Int?) = SubscribedChannel(name, name, null, now, newest?.let { now - it.days })
    private val list = listOf(channel("Bakehouse", 3), channel("clay", 400), channel("Atlas", null), channel("Drift", 1))

    @Test fun channelsWithSomethingNewComeFirst() = assertEquals(listOf("Drift", "Bakehouse", "Atlas", "clay"), channelsWithNewFirst(list, setOf("Bakehouse", "Drift")).map { it.name })

    @Test fun channelsSortByNameOrByTheirNewestVideo() {
        assertEquals(listOf("Atlas", "Bakehouse", "clay", "Drift"), sortChannels(list, ChannelOrder.NAME).map { it.name })
        assertEquals(listOf("Drift", "Bakehouse", "clay", "Atlas"), sortChannels(list, ChannelOrder.NEWEST).map { it.name })
        assertEquals(listOf("clay", "Bakehouse", "Drift", "Atlas"), sortChannels(list, ChannelOrder.QUIET).map { it.name })
    }

    @Test fun theLineMovesOnlyWithANewVisit() {
        val store = InMemorySettingsStore()
        val v = SubscriptionVisits(store, "a")
        assertNull(v.line(now), "the first visit has nothing to go by")
        v.saw(now - 5.hours, now)
        assertNull(v.line(now + 5.minutes), "still the first visit")
        val next = now + 1.days
        assertEquals(now - 5.hours, v.line(next))
        v.saw(next - 1.hours, next)
        assertEquals(now - 5.hours, v.line(next + 20.minutes), "a look at a video does not end the visit")
        v.saw(next + 10.minutes, next + 20.minutes)
        assertEquals(now - 5.hours, v.line(next + 40.minutes))
        assertEquals(next + 10.minutes, v.line(next + 51.minutes))
        assertNull(SubscriptionVisits(store, "b").line(next), "each account has its own")
    }

    @Test fun aPremiereAnnouncedForLaterDoesNotCountAsSeen() {
        val v = SubscriptionVisits(InMemorySettingsStore(), "a")
        v.saw(now + 3.days, now)
        assertEquals(now, v.line(now + 2.hours))
    }
}
