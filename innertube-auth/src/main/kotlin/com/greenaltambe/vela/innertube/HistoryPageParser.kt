package com.greenaltambe.vela.innertube

import com.greenaltambe.vela.auth.HistoryNote
import com.greenaltambe.vela.extractor.VideoSummary
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

/** One entry of the account's watch history as its page lists it: the same video stands under every day it was watched on. */
class HistoryEntry(val video: VideoSummary, val note: HistoryNote)

/** Reads a page of `FEhistory`: sections headed by a day ("Today", "Thursday", "Dec 18"), each video with the command that removes it. */
object HistoryPageParser {
    /** Newest first. [today] is the viewer's date, which the page's words are relative to (the request says the viewer's UTC offset). */
    fun entries(json: JsonElement, today: LocalDate): List<HistoryEntry> {
        val out = ArrayList<HistoryEntry>()
        fun walk(e: JsonElement?, day: Long?) {
            when (e) {
                is JsonObject -> e.forEach { (key, value) ->
                    when (key) {
                        "itemSectionRenderer" -> walk(value["contents"], dayOf(value["header"]["itemSectionHeaderRenderer"]["title"].text(), today)?.toEpochDay())
                        in HomeFeedParser.VIDEO_KEYS -> runCatching { HomeFeedParser.video(key, value) }.getOrNull()?.takeIf { it.id.isNotBlank() }
                            ?.let { out += HistoryEntry(it, HistoryNote(day, InnertubeParsers.menuFeedbackToken(value, REMOVE))) }
                        else -> walk(value, day)
                    }
                }
                is JsonArray -> e.forEach { walk(it, day) }
                else -> {}
            }
        }
        walk(json, null)
        return out
    }

    /** The date a heading stands for; null for one that is not understood. A weekday is the last one before today, a date without a year the last one there was. */
    fun dayOf(label: String?, today: LocalDate): LocalDate? {
        val text = label?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.equals("Today", ignoreCase = true)) return today
        if (text.equals("Yesterday", ignoreCase = true)) return today.minusDays(1)
        DayOfWeek.entries.firstOrNull { it.name.equals(text, ignoreCase = true) }?.let { wanted -> return (1L..7L).map(today::minusDays).first { it.dayOfWeek == wanted } }
        runCatching { return LocalDate.parse(text, WITH_YEAR) }
        // The year is part of what is parsed, so "Feb 29" is only tried in a year that has one.
        return listOf(today.year, today.year - 1).firstNotNullOfOrNull { y -> runCatching { LocalDate.parse("$text, $y", WITH_YEAR) }.getOrNull()?.takeIf { it <= today } }
    }

    private val WITH_YEAR = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)
    /** The picture beside "Remove from watch history", the same in every language. */
    private val REMOVE = setOf("DELETE")
}
