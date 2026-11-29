package com.greenaltambe.vela.ui

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withLink
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.emojiRanges
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which parts of a text are drawn as emoji. */
class ColorEmojiTest {
    private fun parts(text: String) = emojiRanges(text).map { text.substring(it.first, it.last + 1) }

    @Test fun emojiByDefaultAreFoundAndNeighboursJoined() {
        assertEquals(listOf("\uD83D\uDE00\uD83D\uDE02", "\u2705"), parts("ha \uD83D\uDE00\uD83D\uDE02 ok \u2705 done"))
    }

    @Test fun otherSymbolsAreEmojiOnlyWhenTheTextSaysSo() {
        assertEquals(listOf("\u2764\uFE0F"), parts("a \u2764\uFE0F b \u2764 c"))
        assertEquals(listOf("\u00A9\uFE0F"), parts("\u00A9 2026 \u00A9\uFE0F"))
        assertEquals(emptyList(), parts("\uD83D\uDE00\uFE0E 1 # * \u2663 \u2714 plain, 100%"))
    }

    @Test fun sequencesStayWhole() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val heartOnFire = "\u2764\uFE0F\u200D\uD83D\uDD25"
        val thumb = "\u261D\uD83C\uDFFD"
        val flag = "\uD83C\uDDEE\uD83C\uDDF3"
        val keycap = "1\uFE0F\u20E3"
        for (one in listOf(family, heartOnFire, thumb, flag, keycap)) assertEquals(listOf(one), parts("x $one y"), one)
    }

    @Test fun cutOffTextDoesNotBreakIt() {
        assertEquals(emptyList(), parts(""))
        parts("end \u200D"); parts("half \uD83D"); parts("\uD83D\uDE00\u200D")
    }

    @Test fun onlyTheEmojiChangeFontAndLinksStay() {
        val text = buildAnnotatedString { append("see "); withLink(LinkAnnotation.Url("https://example.com")) { append("this \uD83D\uDD25") } }
        val out = text.colorEmoji(FontFamily.Monospace)
        assertEquals(text.text, out.text)
        assertEquals(listOf(9 to 11), out.spanStyles.map { it.start to it.end })
        assertEquals(1, out.getLinkAnnotations(0, out.length).size)
        assertEquals(text, text.colorEmoji(null))
        assertEquals(0, "no emoji".colorEmoji(FontFamily.Monospace).spanStyles.size)
    }
}
