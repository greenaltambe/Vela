@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.ui.test.*
import com.greenaltambe.vela.extractor.*
import com.greenaltambe.vela.ui.nav.Route
import org.junit.Test
import kotlin.test.assertEquals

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

    @Test fun sortAndMembersFilterAreChosenIndependently() = runDesktopComposeUiTest(1280, 900) {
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
        fun selected() = listOf("latest", "popular", "oldest", "members_only", "public").filter {
            onNodeWithTag("channel.sort.$it", useUnmergedTree = true).fetchSemanticsNode().config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ToggleableState) { null } == androidx.compose.ui.state.ToggleableState.On
        }
        fun tap(tag: String) { onNodeWithTag("channel.sort.$tag").performClick(); waitForIdle(); mainClock.advanceTimeBy(1000); waitForIdle() }
        assertEquals(listOf("latest"), selected())
        tap("members_only"); assertEquals(listOf("latest", "members_only"), selected())
        tap("popular"); assertEquals(listOf("popular", "members_only"), selected())
        assertEquals("sort:Popular:Members only", asked.last(), "the sort asked within the filter")
        tap("members_only"); assertEquals(listOf("popular"), selected(), "tapping the chosen filter again turns it off; asked $asked")
        tap("latest"); assertEquals(listOf("latest"), selected())
    }
}
