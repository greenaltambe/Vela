package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.AccountGovernor
import com.greenaltambe.vela.auth.HomeChip
import com.greenaltambe.vela.auth.HomeChipKind
import kotlinx.serialization.json.JsonElement
import org.junit.Assume
import org.junit.Test
import kotlin.time.Duration

/**
 * How long a Home chip's token keeps working. One Home response is read; its tokens are followed at the checkpoints of `VELA_CHIP_MINUTES`
 * (default 0,10,30,60), each time some used for the first time (age alone) and the first ones again (reuse). No other Home is read in between;
 * at the end one is, and old tokens are tried once more. Prints counts only, no ids or tokens. Takes as long as the last checkpoint.
 */
class LiveChipLifetimeTest {
    private val session = AuthSession(LiveCookies.jarOrSkip(), AccountGovernor("live-chip-age"))
    private val client = InnertubeClient(session)
    private val patience = Duration.parse("70s")
    private val minutes = (System.getenv("VELA_CHIP_MINUTES") ?: "0,10,30,60").split(",").map { it.trim().toInt() }

    private fun follow(what: String, token: String, all: Set<String>): JsonElement? {
        val result = runCatching { client.continuation(token, patience) }
        val page = result.getOrElse { e ->
            println("  $what: FAILED ${e.javaClass.simpleName}${(e as? AuthFailure.Http)?.let { " HTTP ${it.code}" } ?: ""}")
            return null
        }
        val feed = HomeFeedParser.parse(page)
        println("  $what: ${feed.videos.size} videos, ${feed.groups.size} rows, ${feed.videos.count { it.id in all }} also in All, next page=${feed.continuation != null}")
        return page
    }

    @Test fun lifetime() {
        val start = System.currentTimeMillis()
        val home = client.browse("FEwhat_to_watch", patience)
        Assume.assumeFalse("the test account's cookies no longer sign in", InnertubeParsers.isSignedOutPage(home))
        val first = HomeFeedParser.parse(home)
        val allIds = first.videos.map { it.id }.toSet()
        val chips = InnertubeParsers.homeChips(home).filter { it.token != null && it.kind != HomeChipKind.CREATE_CUSTOM_FEED }
        println("Home: ${first.videos.size} videos, next page=${first.continuation != null}, ${chips.size} chips with a token (${chips.groupingBy { it.kind }.eachCount()})")
        Assume.assumeTrue("too few chips to measure", chips.size >= minutes.size * 2)

        // Custom feeds first, so one of them is among the reused ones. Each checkpoint gets two chips of its own.
        val ordered = chips.sortedBy { if (it.kind == HomeChipKind.CUSTOM_FEED) 0 else 1 }
        val own: List<List<Pair<Int, HomeChip>>> = ordered.withIndex().map { it.index + 1 to it.value }.chunked(2).take(minutes.size)
        var chipNext: String? = null

        minutes.forEachIndexed { i, at ->
            val wait = start + at * 60_000L - System.currentTimeMillis()
            if (wait > 0) Thread.sleep(wait)
            println("after ${(System.currentTimeMillis() - start) / 60_000} min")
            own[i].forEach { (n, c) ->
                val page = follow("chip $n (${c.kind}, first use)", c.token!!, allIds)
                if (i == 0 && chipNext == null && page != null) chipNext = HomeFeedParser.parse(page).continuation
            }
            if (i > 0) {
                own[0].forEach { (n, c) -> follow("chip $n (${c.kind}, used before)", c.token!!, allIds) }
                chipNext?.let { follow("page 2 of a chip", it, allIds) }
                first.continuation?.let { follow("page 2 of All", it, allIds) }
            }
        }

        val fresh = client.browse("FEwhat_to_watch", patience)
        val freshTokens = InnertubeParsers.homeChips(fresh).associate { it.label to it.token }
        println("after a newer Home: ${chips.count { freshTokens[it.label] == it.token }} of ${chips.size} chips kept the same token")
        own[0].forEach { (n, c) -> follow("chip $n (old token)", c.token!!, allIds) }
    }
}
