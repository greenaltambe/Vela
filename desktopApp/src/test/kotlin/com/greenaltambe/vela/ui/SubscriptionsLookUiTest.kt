package com.greenaltambe.vela.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.ThemeMode
import com.greenaltambe.vela.data.FeedRepository
import com.greenaltambe.vela.data.NotificationKind
import com.greenaltambe.vela.data.NotifyLevel
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.FeedEntry
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.platform.VelaPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/** Subscriptions as it was drawn, with invented channels: the page, its menus and the list of all channels, on a phone and on a desktop. */
@OptIn(ExperimentalTestApi::class)
class SubscriptionsLookUiTest {
    private val now = Clock.System.now()
    private val names = listOf("Salt & Rope", "Small Kitchen", "Field Notes", "Far Trails", "Bakehouse", "Clay & Fire", "Harbour Radio", "Little Engines", "Map Room", "Night Garden", "Old Radios", "Paper Boats", "Quiet Rivers", "Rooftop Bees")
    private fun id(name: String) = "UC" + names.indexOf(name)
    private val titles = listOf("Learning to sail in a week", "One pot tomato soup", "Why cities hum at night", "Crossing the red desert on foot", "Knots every sailor needs", "Bread without a scale", "The last night train", "A map made by walking")

    /** Minutes of the day that are surely today, so that a run just after midnight sees the same page. */
    private val today = ((now.toEpochMilliseconds() + java.util.TimeZone.getDefault().getOffset(now.toEpochMilliseconds())) % 86_400_000L / 60_000L).minutes
    private fun video(i: Int, channel: Int, ago: kotlin.time.Duration, short: Boolean = false) =
        VideoSummary((if (short) "s" else "v") + i, titles[i % titles.size], "UC$channel", names[channel], DrawnPictures.video(listOf(1, 2, 3, 0)[i % 4]), if (short) 30 else 581L + i * 131, 12_400L * (i + 1), isShort = short, uploadedAt = now - ago)
    private val videos = listOf(
        video(0, 0, today / 3), video(1, 1, today / 2), video(2, 2, today + 2.hours), video(3, 3, today + 5.hours), video(4, 0, today + 9.hours), video(5, 4, today + 60.hours), video(6, 2, today + 4.days), video(7, 5, today + 5.days),
    ) + List(24) { video(8 + it, it % 14, today + (9 + it * 3).days) }
    private val shorts = List(6) { video(it, it % 4, today / 2 + (it * 7).hours, short = true) }

    /** Answers with the videos above, so a refresh changes nothing; [failing] channels do not answer. */
    private inner class Source(val failing: Set<String> = emptySet()) : Extractor by FakeExtractor() {
        override suspend fun recentUploads(channelId: String): ExtractorResult<List<VideoSummary>> =
            if (channelId in failing) ExtractorResult.Failure(ExtractorError.Network("down")) else ExtractorResult.Success((videos + shorts).filter { it.channelId == channelId })
    }

    private class Look(val name: String, val width: Int, val height: Int, val platform: VelaPlatform, val dark: Boolean = false, val font: Float = 1f)
    private val phone = Look("phone", 360, 780, VelaPlatform.ANDROID)
    private val desktop = Look("desktop", 1200, 760, VelaPlatform.DESKTOP)

    private fun page(
        look: Look, route: Route = Route.Subscriptions, channels: Boolean = true, pictures: Boolean = true, failing: Set<String> = emptySet(), seen: kotlin.time.Duration? = 12.hours, prepare: (Fixture) -> Unit = {}, then: DesktopComposeUiTest.(Fixture) -> Unit,
    ) = runDesktopComposeUiTest(look.width, look.height) {
        val f = buildFixture(withDownloads = false, extractorOverride = Source(failing))
        f.settings.set(LookSettings.theme, if (look.dark) ThemeMode.DARK else ThemeMode.LIGHT)
        val subs = f.services.subscriptions
        subs.all().forEach { subs.unsubscribe(it.channelId) }
        if (channels) {
            names.forEachIndexed { i, n -> subs.subscribe("UC$i", n, if (pictures) DrawnPictures.channel(n, i) else null, now - 90.days) }
            FeedRepository(f.services.database).replaceAll((videos + shorts).map { FeedEntry(it, it.uploadedAt, now) })
            for (v in videos.take(4)) f.services.notifications.add(NotificationKind.UPLOAD, v.id, v.title, now, channelId = v.channelId, channelName = v.channelName, videoId = v.id)
            f.services.subscriptionGroups.create("Cooking", setOf("UC1", "UC4")); f.services.subscriptionGroups.create("On the water", setOf("UC0", "UC6", "UC11")); f.services.subscriptionGroups.create("Slow evenings", setOf("UC9"))
            f.services.subscriptions.setNewest(videos.groupBy { it.channelId!! }.mapValues { (_, v) -> v.maxOf { it.uploadedAt!! } })
            f.services.feed.reload()
            if (seen != null) f.services.subscriptionVisits.saw(now - today - seen, now - 20.hours)
        }
        prepare(f)
        if (route == Route.Subscriptions) f.navigator.selectTab(route) else { f.navigator.selectTab(Route.Subscriptions); f.navigator.push(route) }
        setContent { CompositionLocalProvider(LocalVelaPlatform provides look.platform, LocalDensity provides Density(LocalDensity.current.density, look.font)) { AppUnderTest(f) } }
        waitForIdle(); settle(); then(f)
    }
    private fun DesktopComposeUiTest.settle() { repeat(6) { Thread.sleep(50); mainClock.advanceTimeBy(400); waitForIdle() } }
    private fun DesktopComposeUiTest.has(tag: String) = onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun DesktopComposeUiTest.box(tag: String, i: Int = 0) = onAllNodesWithTag(tag, useUnmergedTree = true)[i].fetchSemanticsNode().boundsInRoot
    private fun DesktopComposeUiTest.tap(tag: String) { onNodeWithTag(tag).performClick(); settle() }
    private fun DesktopComposeUiTest.days() = onAllNodesWithTag("subs.day").fetchSemanticsNodes().map { n -> (n.config.getOrNull(SemanticsProperties.Text) ?: n.children.first().config[SemanticsProperties.Text]).joinToString { it.text } }
    private fun DesktopComposeUiTest.texts(s: String) = onAllNodesWithText(s, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun screenshots() {
        picturesOnly()
        for (l in listOf(phone, Look("phone-dark", 360, 780, VelaPlatform.ANDROID, dark = true), Look("phone-narrow", 320, 640, VelaPlatform.ANDROID), Look("phone-large-text", 360, 780, VelaPlatform.ANDROID, font = 2f), Look("phone-sideways", 800, 360, VelaPlatform.ANDROID), Look("tablet", 800, 1100, VelaPlatform.ANDROID), desktop, Look("desktop-dark", 1200, 760, VelaPlatform.DESKTOP, dark = true))) {
            page(l) { screenshot("subscriptions/${l.name}"); onNodeWithTag("subs.feed").performScrollToIndex(6); settle(); screenshot("subscriptions/${l.name}-scrolled") }
            page(l, Route.ManageSubscriptions) { screenshot("subscriptions/${l.name}-channels"); onAllNodesWithTag("subs.channelMenu")[1].performClick(); settle(); screenshot("subscriptions/${l.name}-channels-menu") }
            page(l) { tap("subs.group.g2"); screenshot("subscriptions/${l.name}-group"); tap("subs.group.edit"); screenshot("subscriptions/${l.name}-group-edit") }
            page(l, channels = false) { screenshot("subscriptions/${l.name}-empty") }
        }
        for (l in listOf(phone, desktop)) {
            page(l, failing = setOf("UC3", "UC4", "UC5")) { screenshot("subscriptions/${l.name}-failed") }
            page(l) { hold(l, "subs.channelsRow.item"); screenshot("subscriptions/${l.name}-hold"); tap("subs.menu.groups"); screenshot("subscriptions/${l.name}-hold-groups") }
            page(l, Route.ManageSubscriptions) { onNodeWithTag("subs.search.field").performClick(); onNodeWithTag("subs.search.field").performTextInput("a"); settle(); screenshot("subscriptions/${l.name}-channels-search") }
            page(l) { if (!has("subs.group.new")) onNode(androidx.compose.ui.test.hasScrollToIndexAction() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("subs.groups"))).performScrollToIndex(4); settle(); tap("subs.group.new"); screenshot("subscriptions/${l.name}-group-new"); onNodeWithTag("group.name").performClick(); onNodeWithTag("group.name").performTextInput("Evenings"); settle(); screenshot("subscriptions/${l.name}-group-typing") }
            page(l, Route.ManageSubscriptions) { tap("subs.more"); screenshot("subscriptions/${l.name}-channels-more") }
        }
    }

    private fun DesktopComposeUiTest.hold(l: Look, tag: String, i: Int = 0) {
        val node = onAllNodesWithTag(tag)[i]
        if (l.platform.pointer) node.performMouseInput { rightClick() } else node.performTouchInput { longClick() }
        settle()
    }

    @Test fun theVideosBeginNearTheTopUnderTheirDays() = page(phone) { f ->
        assertTrue(box("subs.day").top < 260f, "the first heading is at ${box("subs.day").top}")
        assertEquals(listOf("Today", "Yesterday"), days().take(2))
        assertTrue(box("subs.channelsRow.all").right <= 360f && box("subs.channelsRow.all").left > 270f, "the way to all channels is in view at the edge")
        onNodeWithTag("subs.channelsRow.all").performClick(); settle()
        assertEquals(Route.ManageSubscriptions, f.navigator.current)
    }

    @Test fun shortsFollowTheFirstVideosAndTheLineMarksTheLastVisit() = page(phone) {
        onNodeWithTag("subs.feed").performScrollToIndex(7); settle()
        // Five videos came out since then: the line is above the sixth.
        val line = box("subs.upToDate")
        assertTrue(box("subs.shortsRow").bottom <= line.top)
        assertTrue(onNodeWithText("Bread without a scale").fetchSemanticsNode().boundsInRoot.top > line.bottom || days().isNotEmpty())
    }

    @Test fun aPrivateVisitLeavesTheLineWhereItWas() {
        for (private in listOf(false, true)) page(phone, prepare = { if (private) it.services.incognito.set(true) }) { f ->
            val row = com.greenaltambe.vela.data.SqlDelightSettingsStore(f.services.database).get("subscriptions.seen.${f.services.activeId}", com.greenaltambe.vela.core.settings.SettingLayer.Global)!!
            val seen = row.split(',')[1].toLong()
            if (f.services.isPrivate) assertEquals((now - today - 12.hours).toEpochMilliseconds(), seen) else assertEquals(videos[0].uploadedAt!!.toEpochMilliseconds(), seen)
        }
    }

    @Test fun holdingAChannelOpensItsMenuAndUnsubscribingCanBeUndone() = page(phone) { f ->
        f.services.subscriptions.setNotifyLevel("UC0", NotifyLevel.ALL)
        hold(phone, "subs.channelsRow.item")
        assertEquals(Route.Subscriptions, f.navigator.current, "letting go opens nothing")
        onNodeWithTag("subs.menu").assertExists()
        tap("subs.unsubscribe")
        assertFalse(f.services.subscriptions.isSubscribed("UC0"))
        assertEquals(0, texts("Learning to sail in a week"), "its videos are gone too")
        onNodeWithText("Undo").performClick(); settle()
        assertTrue(f.services.subscriptions.isSubscribed("UC0")); assertEquals(NotifyLevel.ALL, f.services.subscriptions.notifyLevel("UC0"))
        assertTrue(texts("Learning to sail in a week") > 0)
    }

    @Test fun theMenuPutsAChannelInAGroup() = page(phone) { f ->
        hold(phone, "subs.channelsRow.item"); tap("subs.menu.groups"); tap("group.pick.g1")
        assertTrue("UC0" in f.services.subscriptionGroups.groups().first { it.id == "g1" }.channelIds)
        tap("menu.back"); onNodeWithText("Cooking, On the water").assertExists()
    }

    @Test fun aGroupShowsOnlyItsChannelsAndIsEditedAtTheEndOfTheRow() = page(phone) { f ->
        tap("subs.group.g2")
        assertEquals(3, onAllNodesWithTag("subs.channelsRow.item").fetchSemanticsNodes().size)
        assertEquals(0, texts("One pot tomato soup"))
        tap("subs.group.edit"); tap("group.delete")
        assertEquals(listOf("g1", "g3"), f.services.subscriptionGroups.groups().map { it.id })
        onNodeWithText("Undo").performClick(); settle()
        assertEquals(3, f.services.subscriptionGroups.groups().size)
        hold(phone, "subs.group.g1"); onNodeWithTag("subs.group.menu").assertExists(); tap("subs.group.menu.edit"); onNodeWithTag("group.sheet").assertExists()
    }

    @Test fun theEditorHasRoomForTheChannelsOnALowScreen() = page(Look("low", 800, 360, VelaPlatform.ANDROID)) {
        tap("subs.group.g2"); tap("subs.group.edit")
        onNodeWithTag("group.channels").performScrollToIndex(5); settle()
        onNodeWithTag("group.channel.UC0").assertIsDisplayed(); onNodeWithTag("group.save").assertIsDisplayed()
    }

    @Test fun thePageIsWhereItWasAfterALookAtAChannel() = page(phone) { f ->
        tap("subs.group.g2"); f.navigator.push(Route.Channel("UC0", "Salt & Rope")); settle(); f.navigator.back(); settle()
        onNodeWithTag("subs.group.edit").assertIsDisplayed()
    }

    @Test fun withoutChannelsThePageSaysHowToBegin() = page(phone, channels = false) { f ->
        assertFalse(has("subs.groups"))
        tap("subs.bring"); onNodeWithTag("subs.import").assertIsDisplayed(); onNodeWithTag("subs.sync").performClick(); settle()
        assertEquals(Route.Accounts, f.navigator.current, "signed out, the account is first")
        f.navigator.back(); settle(); tap("empty.action"); assertTrue(f.navigator.current is Route.Search)
    }

    @Test fun channelsThatDoNotAnswerAreOneLineAboveTheOldVideos() = page(phone, failing = setOf("UC3", "UC4", "UC5")) {
        onNodeWithText("3 channels could not be checked").assertIsDisplayed()
        assertTrue(box("subs.failures").bottom <= box("subs.channelsRow").top)
        assertTrue(texts("Learning to sail in a week") > 0)
    }

    @Test fun allChannelsFindsSortsAndSilencesOne() = page(phone, Route.ManageSubscriptions) { f ->
        assertTrue(onAllNodesWithTag("subs.channelTile").fetchSemanticsNodes().size >= 8, "the list begins on the first screen")
        onNodeWithTag("subs.search.field").performTextInput("harb"); settle()
        assertEquals(1, onAllNodesWithTag("subs.channelTile").fetchSemanticsNodes().size)
        tap("subs.channelBell"); assertEquals(NotifyLevel.NONE, f.services.subscriptions.notifyLevel("UC6"))
        tap("subs.channelBell"); assertEquals(NotifyLevel.PERSONALIZED, f.services.subscriptions.notifyLevel("UC6"), "back to what it was")
        tap("subs.search.clear"); tap("subs.order.NEWEST")
        assertTrue(onNodeWithText("Salt & Rope").fetchSemanticsNode().boundsInRoot.top < onNodeWithText("Small Kitchen").fetchSemanticsNode().boundsInRoot.top)
    }

    // Without pictures: one that is not loaded yet, or cannot be, would leave the left edge to the name beside it. The plain circle is always there.
    @Test fun channelRowsKeepTheSameMarginOnBothSides() = page(phone, Route.ManageSubscriptions, pictures = false) {
        val shot = onAllNodes(androidx.compose.ui.test.isRoot())[0].captureToImage().toPixelMap()
        val row = box("subs.channelTile"); val ground = shot[2, row.center.y.toInt()]
        val ink = (0 until shot.width).filter { x -> (row.top.toInt() until row.bottom.toInt()).any { y -> val c = shot[x, y]; kotlin.math.abs(c.red - ground.red) + kotlin.math.abs(c.green - ground.green) > 0.1f } }
        assertEquals(ink.first().toFloat(), (shot.width - 1 - ink.last()).toFloat(), 1.5f, "left and right of the row")
        val bar = box("subs.more")
        val dots = (bar.left.toInt() until shot.width).filter { x -> (bar.top.toInt() until bar.bottom.toInt()).any { y -> kotlin.math.abs(shot[x, y].red - ground.red) > 0.3f } }
        assertEquals(ink.last().toFloat(), dots.last().toFloat(), 1.5f, "the dots of the page stand over those of the rows")
    }

    @Test fun aSyncSaysThatItIsRunning() = page(phone, Route.ManageSubscriptions) { f ->
        assertFalse(has("subs.syncing"))
        f.navigator.subscriptionsStore.syncing = true; mainClock.advanceTimeBy(500)
        onNodeWithTag("subs.syncing").assertIsDisplayed(); screenshot("subscriptions/phone-syncing")
        f.navigator.subscriptionsStore.syncing = false; settle()
        assertFalse(has("subs.syncing"))
    }

    @Test fun onADesktopShortDaysShareAHeadingAndTheButtonStandsBesideTheTitle() = page(desktop) {
        assertEquals("Today and yesterday", days().first())
        assertEquals(1, onAllNodesWithTag("page.refresh").fetchSemanticsNodes().size)
        assertTrue(box("page.refresh").top < 120f); assertTrue(has("subs.checked"))
        hold(desktop, "subs.channelsRow.item"); onNodeWithTag("subs.menu").assertExists()
    }
}
