@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A channel with members-only videos (report 242): the sort (Latest / Popular / Oldest) and the filter (Members only / Public) are chosen
 * independently, each showing YouTube's selection. Before, choosing Members only left no way back to Latest, and Popular and Oldest were missing.
 */
class ChannelMembersSortUiTest {
    /** YouTube's answer for a sort and a filter, as the native tier parses it. */
    private fun page(sort: String, filter: String?) = ChannelTabPage(
        FakeData.videos.take(3).map { ChannelItem.Video(it) },
        filters = listOf(
            ChannelFilterGroup(true, "Sort by", listOf("Latest", "Popular", "Oldest").map { ChannelFilterOption(it, it == sort, token = "sort:$it:$filter") }),
            ChannelFilterGroup(false, null, listOf("Members only", "Public").map { ChannelFilterOption(it, it == filter, token = "filter:$sort:${if (it == filter) null else it}") }),
        ),
    )

    @Test fun sortAndMembersFilterAreChosenIndependently() = runDesktopComposeUiTest(360, 800) {
        val asked = mutableListOf<String?>()
        val x = object : Extractor by FakeExtractor() {
            override val capabilities = ExtractorCapabilities(channelTabs = true, channelTabFilters = true)
            override suspend fun channelLanding(channelId: String) = ExtractorResult.Success(ChannelLanding(
                ChannelPage(channelId, "Members Channel", subscriberCount = 1000),
                listOf(ChannelTab(ChannelTabKind.VIDEOS, "Videos", selected = true)), page("Latest", null)))
            override suspend fun channelTab(channelId: String, tab: ChannelTab, filterOption: ChannelFilterOption?, continuation: String?): ExtractorResult<ChannelTabPage> {
                asked += filterOption?.token
                val parts = filterOption?.token?.split(":") ?: listOf("", "Latest", "null")
                return ExtractorResult.Success(page(parts[1], parts[2].takeIf { it != "null" }))
            }
        }
        val f = buildFixture(withDownloads = false, extractorOverride = x)
        f.navigator.push(Route.Channel("UC_M", "Members Channel"))
        setContent { AppUnderTest(f) }; waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle()
        fun on(tag: String) = onNodeWithTag("channel.sort.$tag").fetchSemanticsNode().config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Selected) { null } == true
        fun tap(tag: String) { onNodeWithTag(tag).performClick(); waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle() }
        fun sort(tag: String) { tap("channel.sortDropdown"); tap("channel.sort.$tag") }
        fun picture(name: String) = org.jetbrains.skia.Image.makeFromBitmap(onAllNodes(isRoot()).onLast().captureToImage().asSkiaBitmap()).encodeToData()!!.bytes.let { java.io.File(screensDir("channel"), "$name.png").writeBytes(it) }
        val order = { onNodeWithTag("channel.sortDropdown") }
        order().assertTextEquals("Latest"); assertEquals(false, on("members_only")); onNodeWithTag("channel.sort.public").assertDoesNotExist()
        assertTrue(onNodeWithTag("channel.sort.members_only").getUnclippedBoundsInRoot().right.value <= 360f, "both chips fit on a small phone")
        picture("sort-members-off")
        tap("channel.sort.members_only"); order().assertTextEquals("Latest"); assertTrue(on("members_only")); picture("sort-members-on")
        tap("channel.sortDropdown"); picture("sort-menu"); tap("channel.sort.popular")
        order().assertTextEquals("Popular"); assertTrue(on("members_only"))
        assertEquals("sort:Popular:Members only", asked.last(), "the sort asked within the filter")
        tap("channel.sort.members_only"); order().assertTextEquals("Popular"); assertEquals(false, on("members_only"), "tapping it again turns it off; asked $asked")
        // The opposite filter is in the menu, and takes the chip's place while it is on.
        sort("hideMembers"); assertTrue(on("public")); onNodeWithTag("channel.sort.members_only").assertDoesNotExist(); order().assertTextEquals("Popular")
        tap("channel.sort.public"); assertEquals(false, on("members_only"))
        sort("latest"); order().assertTextEquals("Latest")
    }
}
