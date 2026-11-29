package com.greenaltambe.vela.feed

import com.greenaltambe.vela.extractor.Extractor
import com.greenaltambe.vela.extractor.ExtractorResult

/** At most this many newly blocked channels are asked about (a restored backup or a sync can add many at once). */
private const val MOST_ASKED = 10

/**
 * YouTube's rows of Shorts on Home name no channel, so blocking one cannot be matched against them. A channel blocked since the app started is asked for
 * its own Shorts, once, and those are taken out. Only its newest page is read, which is what a row on Home is likely to hold.
 */
class BlockedShorts(private val blocklist: Blocklist, private val extractor: Extractor) {
    private val known = HashMap<String, Set<String>>()

    /** The ids of Shorts by newly blocked channels. A channel whose list cannot be read is asked again next time. */
    suspend fun ids(): Set<String> {
        val channels = blocklist.blockedSinceStart().takeLast(MOST_ASKED)
        for (channel in channels) {
            if (channel in known) continue
            val result = extractor.channelShorts(channel)
            if (result is ExtractorResult.Success) known[channel] = result.value.items.mapTo(HashSet()) { it.id }
        }
        return channels.flatMapTo(HashSet()) { known[it].orEmpty() }
    }
}
