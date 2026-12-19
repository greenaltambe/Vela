package com.greenaltambe.vela.feed

import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.SettingsStore
import com.greenaltambe.vela.data.SubscribedChannel
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** How long ago a video came out, as the headings of the Subscriptions page say it. */
enum class FeedDay(val label: String) { TODAY("Today"), YESTERDAY("Yesterday"), THIS_WEEK("This week"), EARLIER("Earlier") }

/** By the viewer's own calendar day ([offsetMinutes] from UTC). This week is the last seven days, so a Monday does not begin with "Earlier". A video without a date is [FeedDay.EARLIER], as it stands last in the feed. */
fun feedDay(publishedAt: Instant?, now: Instant, offsetMinutes: Int): FeedDay {
    publishedAt ?: return FeedDay.EARLIER
    fun day(i: Instant) = (i.toEpochMilliseconds() + offsetMinutes * 60_000L).floorDiv(86_400_000L)
    return when (val ago = day(now) - day(publishedAt)) {
        1L -> FeedDay.YESTERDAY
        else -> if (ago <= 0) FeedDay.TODAY else if (ago < 7) FeedDay.THIS_WEEK else FeedDay.EARLIER
    }
}

/** Something that stands between the videos of the Subscriptions page, after [at] of them. */
sealed interface FeedMark {
    val at: Int
    /** The title over the videos that follow. More than one day where one alone would not fill a row. */
    data class Heading(override val at: Int, val days: List<FeedDay>) : FeedMark {
        val title: String get() = days.mapIndexed { i, d -> if (i == 0) d.label else d.label.replaceFirstChar { it.lowercase() } }
            .let { if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString(", ") + " and " + it.last() }
    }
    data class Shorts(override val at: Int) : FeedMark
    /** Everything above it is new since the last visit. */
    data class UpToDate(override val at: Int) : FeedMark
}

/**
 * Where the headings, the Shorts and the "up to date" line stand among videos of these [days] (newest first), in a list of [columns]. A day with fewer videos than a
 * row holds shares its heading with the day after it, and nothing but a heading ends a row early. [shortsAfter] and [seenAfter] are the number of videos
 * above the Shorts and above the line; null leaves them out.
 */
fun feedMarks(days: List<FeedDay>, columns: Int, shortsAfter: Int?, seenAfter: Int?): List<FeedMark> {
    val headings = ArrayList<FeedMark.Heading>()
    days.forEachIndexed { i, d ->
        val last = headings.lastOrNull()
        when {
            last == null -> headings += FeedMark.Heading(i, listOf(d))
            last.days.last() == d -> {}
            i - last.at < columns -> headings[headings.lastIndex] = last.copy(days = last.days + d)
            else -> headings += FeedMark.Heading(i, listOf(d))
        }
    }
    /** The end of the row that [n] videos reach into. */
    fun rowEnd(n: Int): Int {
        if (n <= 0) return 0
        if (n >= days.size) return days.size
        val from = headings.last { it.at < n }.at
        val to = headings.firstOrNull { it.at >= n }?.at ?: days.size
        return minOf(from + (n - from + columns - 1) / columns * columns, to)
    }
    // At one place the Shorts belong to what is above, the line parts the two, and the heading belongs to what is below.
    return (listOfNotNull(shortsAfter?.let { FeedMark.Shorts(rowEnd(it)) }, seenAfter?.let { FeedMark.UpToDate(rowEnd(it)) }) + headings).sortedBy { it.at }
}

/** The channels with something new first, the one that published last in front; then the rest from A to Z. */
fun channelsWithNewFirst(channels: List<SubscribedChannel>, unread: Set<String>): List<SubscribedChannel> {
    val (new, rest) = channels.partition { it.channelId in unread }
    return new.sortedByDescending { it.newestAt } + rest.sortedBy { it.name.lowercase() }
}

/** How the list of all channels is ordered. */
enum class ChannelOrder(val label: String) { NAME("A to Z"), NEWEST("Newest video"), QUIET("Quiet for long") }

/** Channels whose newest video is not known stand last in both orders by time. */
fun sortChannels(channels: List<SubscribedChannel>, order: ChannelOrder): List<SubscribedChannel> {
    val byName = channels.sortedBy { it.name.lowercase() }
    return when (order) {
        ChannelOrder.NAME -> byName
        ChannelOrder.NEWEST -> byName.sortedWith(compareBy(nullsLast(reverseOrder())) { it.newestAt })
        ChannelOrder.QUIET -> byName.sortedWith(compareBy(nullsLast()) { it.newestAt })
    }
}

/**
 * How far the viewer of one account has seen the Subscriptions page: what the "You are up to date" line goes by. The line stays where it is during a visit, also
 * over a look at a video or another page; a visit ends after [REST] away. Kept as one plain row: `line,seen,at` in milliseconds.
 */
class SubscriptionVisits(private val store: SettingsStore, accountId: String) {
    private val key = "subscriptions.seen.$accountId"

    private class Row(val line: Long, val seen: Long, val at: Long)
    private fun row(): Row? = store.get(key, SettingLayer.Global)?.split(',')?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 3 }?.let { Row(it[0], it[1], it[2]) }
    private fun write(r: Row) = store.put(key, SettingLayer.Global, "${r.line},${r.seen},${r.at}")

    /** Where the line stands now: what came out after it is new. Null on the first visit of all. */
    fun line(now: Instant): Instant? {
        val r = row() ?: return null
        val at = if (now.toEpochMilliseconds() - r.at > REST.inWholeMilliseconds) r.seen else r.line
        return at.takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds)
    }

    /** The page showed videos up to [newest]. */
    fun saw(newest: Instant?, now: Instant) {
        val line = line(now)?.toEpochMilliseconds() ?: 0
        // What is announced for later must not count everything until then as seen.
        val seen = maxOf(row()?.seen ?: 0, minOf(newest ?: return, now).toEpochMilliseconds())
        write(Row(line, seen, now.toEpochMilliseconds()))
    }

    companion object { val REST = 30.minutes }
}
