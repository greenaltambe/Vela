package com.greenaltambe.vela.innertube

import java.time.LocalDate
import kotlin.test.*

/** The history page on a hand-built response with the shapes seen live (every id, title and token is made up). */
class HistoryPageParserTest {
    private val tuesday = LocalDate.of(2026, 3, 10)

    private fun menuItem(picture: String, token: String) = """{"listItemViewModel":{"leadingImage":{"sources":[{"clientResource":{"imageName":"$picture"}}]},"tap":{"feedbackEndpoint":{"feedbackToken":"$token"}}}}"""
    private fun card(id: String, token: String?) = """{"lockupViewModel":{"contentId":"$id","contentType":"LOCKUP_CONTENT_TYPE_VIDEO","metadata":{"lockupMetadataViewModel":{"title":{"content":"T $id"}}},
        "menu":{"items":[${listOfNotNull(menuItem("SHARE", "other"), token?.let { menuItem("DELETE", it) }).joinToString(",")}]}}}"""
    private fun section(day: String, vararg cards: String) =
        """{"itemSectionRenderer":{"header":{"itemSectionHeaderRenderer":{"title":{"runs":[{"text":"$day"}]}}},"contents":[${cards.joinToString(",")}]}}"""

    @Test fun eachVideoHasItsDayAndWhatRemovesIt() {
        val page = lenientJson.parseToJsonElement("""{"contents":[${section("Today", card("a", "ta"), card("b", null))},${section("Sunday", card("a", "ta2"))},${section("Whenever", card("c", "tc"))}]}""")
        val e = HistoryPageParser.entries(page, tuesday)
        assertEquals(listOf("a", "b", "a", "c"), e.map { it.video.id })
        assertEquals(listOf(tuesday.toEpochDay(), tuesday.toEpochDay(), tuesday.toEpochDay() - 2, null), e.map { it.note.day })
        assertEquals(listOf("ta", null, "ta2", "tc"), e.map { it.note.removeToken })
    }

    @Test fun headingsAreDatesBeforeToday() {
        fun day(s: String?) = HistoryPageParser.dayOf(s, tuesday)
        assertEquals(tuesday, day("Today")); assertEquals(tuesday.minusDays(1), day("Yesterday"))
        assertEquals(tuesday.minusDays(7), day("Tuesday"), "the weekday of today is last week's")
        assertEquals(LocalDate.of(2026, 3, 1), day("Mar 1")); assertEquals(LocalDate.of(2025, 12, 18), day("Dec 18"), "never in the future")
        assertEquals(LocalDate.of(2024, 2, 29), day("Feb 29, 2024")); assertNull(day("Feb 29")); assertNull(day("Whenever")); assertNull(day(null))
    }
}
