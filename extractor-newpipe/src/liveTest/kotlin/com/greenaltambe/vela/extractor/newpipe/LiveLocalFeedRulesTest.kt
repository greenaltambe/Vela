package com.greenaltambe.vela.extractor.newpipe

import com.greenaltambe.vela.extractor.ExtractorResult
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.feed.LocalFeed
import com.greenaltambe.vela.feed.ageOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * What a local feed's rules have to work with in real search results: two pages per word, as the feed reads them, and how many videos each rule lets
 * through. Prints counts only.
 */
class LiveLocalFeedRulesTest {
    @Test fun rulesOnRealSearchResults() = runBlocking<Unit> {
        val x = NewPipeExtractor()
        var all = 0
        for (word in listOf("chess", "kotlin", "football highlights", "lofi music")) {
            val videos = ArrayList<VideoSummary>()
            var next: String? = null
            for (page in 0 until 2) {
                val r = x.search(word, next) as? ExtractorResult.Success ?: break
                videos += r.value.items
                next = r.value.continuation ?: break
            }
            val found = videos.distinctBy { it.id }
            val now = Clock.System.now()
            fun passing(rules: LocalFeed) = found.count { v -> rules.allows(v, now) { false } }
            val base = LocalFeed(name = "x")
            println(
                "'$word': ${found.size} videos; shorts ${found.count { it.isShort }}, live ${found.count { it.isLive }}, length known ${found.count { (it.durationSeconds ?: 0) > 0 }}, " +
                    "age known ${found.count { ageOf(it, now) != null }} (dated ${found.count { it.uploadedAt != null }}); " +
                    "pass: any ${passing(base)}, 20 min or more ${passing(base.copy(minMinutes = 20))}, " +
                    listOf(1, 7, 30, 365).joinToString { "within $it d ${passing(base.copy(newerThanDays = it))}" },
            )
            all += found.size
        }
        assertTrue(all > 0, "no search answered")
    }
}
