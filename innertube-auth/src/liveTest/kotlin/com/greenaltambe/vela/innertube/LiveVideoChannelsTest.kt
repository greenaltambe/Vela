package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoChannel
import kotlinx.coroutines.runBlocking
import org.junit.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The channels of a public collaboration and of an ordinary video, asked of YouTube without an account. Prints counts only. */
class LiveVideoChannelsTest {
    private fun ask(id: String): List<VideoChannel> = runBlocking { assertIs<ExtractorResult.Success<List<VideoChannel>>>(AltClientExtractor(profiles = { emptyList() }).videoChannels(id)).value }

    @Test fun aCollaborationNamesThemAll() {
        val found = ask("LOn-mmezykQ"); println("collaboration: ${found.size} channels")
        assertTrue(found.size >= 2 && found.all { it.avatarUrl != null && it.subscribersText != null })
    }

    @Test fun anOrdinaryVideoNamesOne() { val found = ask("dQw4w9WgXcQ"); println("ordinary: ${found.size} channel"); assertTrue(found.size == 1) }
}
