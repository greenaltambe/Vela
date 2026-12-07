package com.greenaltambe.vela.library

import com.greenaltambe.vela.data.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.feed.FeedService
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * What each bell level does with a new upload (report 250): None nothing; All a row and a system notification; Personalized signed out ("In app
 * only") a row only; Personalized signed in a row and a system notification for the uploads YouTube put in the inbox, nothing for the rest.
 */
class BellLevelsTest {
    private val now = Instant.fromEpochSeconds(10_000_000)
    private val clock = object : Clock { override fun now() = now }
    private val db = createDatabase(JvmDatabaseDriverFactory())
    private val subs = SubscriptionRepository(db)
    private val notes = NotificationRepository(db, "local")
    private var listing = mapOf<String, List<VideoSummary>>()
    private val extractor = object : Extractor by StubExtractor() {
        override suspend fun recentUploads(channelId: String) = ExtractorResult.Success(listing[channelId].orEmpty())
    }
    private val system = mutableListOf<String>()
    private var picks: Set<String>? = null
    private var inboxReads = 0
    private fun v(id: String, ch: String, age: kotlin.time.Duration = 1.hours) = VideoSummary(id, id, ch, ch, uploadedAt = now - age)
    private fun service() = FeedService(extractor, subs, FeedRepository(db), clock, notifications = notes, onNewUploads = { l -> system += l.map { it.id } }, personalPicks = { inboxReads++; picks })

    /** Subscribes [levels] and fills the cache once (a first fill announces nothing). */
    private suspend fun seed(levels: Map<String, NotifyLevel>) {
        levels.forEach { (ch, l) -> subs.subscribe(ch, ch, null, now); subs.setNotifyLevel(ch, l) }
        listing = levels.keys.associateWith { listOf(v("$it-old", it, 20.days)) }
        service().refresh()
    }
    private fun upload(vararg ids: Pair<String, String>) { listing = listing.mapValues { (ch, old) -> old + ids.filter { it.second == ch }.map { v(it.first, ch) } } }
    private fun rows() = notes.recent().map { it.videoId }.sorted()

    @Test fun signedOutPersonalizedIsInAppOnly() = runTest {
        seed(mapOf("all" to NotifyLevel.ALL, "pers" to NotifyLevel.PERSONALIZED, "none" to NotifyLevel.NONE))
        upload("a1" to "all", "p1" to "pers", "n1" to "none")
        service().refresh()
        assertEquals(listOf("a1", "p1"), rows())
        assertEquals(listOf("a1"), system)
    }

    @Test fun signedInPersonalizedFollowsYouTubesPicks() = runTest {
        picks = emptySet()
        seed(mapOf("all" to NotifyLevel.ALL, "pers" to NotifyLevel.PERSONALIZED, "none" to NotifyLevel.NONE))
        picks = setOf("p1", "n1")
        upload("a1" to "all", "p1" to "pers", "p2" to "pers", "n1" to "none")
        service().refresh()
        assertEquals(listOf("a1", "p1"), rows(), "p2 was not picked; None stays silent even when YouTube picked its upload")
        assertEquals(listOf("a1", "p1"), system.sorted())
    }

    @Test fun aPickThatArrivesAfterTheUploadIsAnnouncedOnce() = runTest {
        picks = emptySet()
        seed(mapOf("pers" to NotifyLevel.PERSONALIZED))
        upload("p1" to "pers")
        service().refresh()
        assertEquals(emptyList(), rows(), "not picked yet")
        picks = setOf("p1")
        service().refresh()
        assertEquals(listOf("p1"), rows())
        assertEquals(listOf("p1"), system)
        service().refresh()
        assertEquals(listOf("p1"), system, "announced once")
    }

    @Test fun oldPicksAndPicksOfOtherChannelsAreIgnored() = runTest {
        picks = emptySet()
        seed(mapOf("pers" to NotifyLevel.PERSONALIZED, "all" to NotifyLevel.ALL))
        picks = setOf("pers-old", "elsewhere")
        service().refresh()
        assertEquals(emptyList(), rows(), "an upload 20 days old is not new; a video not in the feed is not known")
    }

    @Test fun theInboxIsNotReadWhenNoChannelIsPersonalized() = runTest {
        picks = emptySet()
        seed(mapOf("all" to NotifyLevel.ALL, "none" to NotifyLevel.NONE))
        upload("a1" to "all")
        service().refresh()
        assertEquals(0, inboxReads)
        assertEquals(listOf("a1"), system)
    }
}
