package com.greenaltambe.vela.feed

import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorError
import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.Page
import com.greenaltambe.vela.extractor.StubExtractor
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockedShortsTest {
    private class Channels : Extractor by StubExtractor() {
        val asked = mutableListOf<String>()
        var failing = false
        override suspend fun channelShorts(channelId: String, continuation: String?): ExtractorResult<Page<VideoSummary>> {
            asked += channelId
            return if (failing) ExtractorResult.Failure(ExtractorError.Unplayable("no"))
            else ExtractorResult.Success(Page(listOf(VideoSummary("$channelId-1", "t", "", ""), VideoSummary("$channelId-2", "t", "", "")), null))
        }
    }
    private val store = InMemorySettingsStore().also { Blocklist(it).blockChannel("old", "Old") }
    private val blocklist = Blocklist(store)
    private val channels = Channels()
    private val shorts = BlockedShorts(blocklist, channels)

    @Test fun onlyChannelsBlockedSinceTheStartAreAskedAndOnlyOnce() = runTest {
        assertEquals(emptySet(), shorts.ids())
        blocklist.blockChannel("new", "New")
        assertEquals(setOf("new-1", "new-2"), shorts.ids()); shorts.ids()
        assertEquals(listOf("new"), channels.asked)
    }

    @Test fun unblockingBringsThemBackAndBlockingAnOldOneAgainCountsAsNew() = runTest {
        blocklist.blockChannel("new", "New"); shorts.ids()
        blocklist.unblockChannel("new")
        assertEquals(emptySet(), shorts.ids())
        blocklist.unblockChannel("old"); blocklist.blockChannel("old", "Old")
        assertEquals(setOf("old-1", "old-2"), shorts.ids())
    }

    @Test fun aListThatCannotBeReadIsAskedAgain() = runTest {
        blocklist.blockChannel("new", "New")
        channels.failing = true; assertEquals(emptySet(), shorts.ids())
        channels.failing = false; assertEquals(2, shorts.ids().size)
    }
}
