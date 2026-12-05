@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.ui.screens.LinkedText
import com.greenaltambe.vela.ui.screens.RichText
import com.greenaltambe.vela.ui.screens.rememberLinkLook
import com.greenaltambe.vela.ui.screens.richText
import com.greenaltambe.vela.ui.theme.AppTheme
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The chips' rounded backgrounds are drawn from the layout's lines. Compose Desktop counts an inline icon as one character whatever its alternate
 * text; with "Instagram" as that text every later chip was drawn a few characters off, one of them behind a hashtag (owner's screenshot, report 239).
 */
class ChipPlacementUiTest {
    private val raw = "SUB TO ALL CHANNELS<br><a href=\"https://www.youtube.com/@moresidemen\">@moresidemen</a><br><a href=\"https://www.youtube.com/@sideplus\">@sideplus</a><br><br>" +
        "<a href=\"https://www.instagram.com/sidemen\">Instagram: Sidemen</a><br><a href=\"https://twitter.com/sidemen\">Twitter: Sidemen</a><br><br>" +
        "SUBMIT A <a href=\"https://www.youtube.com/hashtag/sidemensunday\">#sidemensunday</a> IDEA<br>• <a href=\"https://www.youtube.com/@zerkaa\">@zerkaa</a><br>• <a href=\"https://www.instagram.com/zerkaa\">Instagram: Zerkaa</a>"

    @Test fun eachChipSitsOnItsOwnLineAndNothingElseGetsOne() = runDesktopComposeUiTest(640, 700) {
        var layout: TextLayoutResult? = null
        var content: RichText? = null
        setContent {
            AppTheme(SettingsResolver(InMemorySettingsStore())) {
                val look = rememberLinkLook()
                val c = richText(raw, look, "dQw4w9WgXcQ", {}).also { content = it }
                LinkedText(c, look, style = MaterialTheme.typography.bodyLarge, onTextLayout = { layout = it })
            }
        }
        waitForIdle()
        val l = layout!!; val c = content!!
        val text = c.text.text
        assertEquals(6, c.chips.size)
        val expected = listOf("@moresidemen", "@sideplus", "Sidemen", "Sidemen", "@zerkaa", "Zerkaa")
        c.chips.forEachIndexed { i, r ->
            val line = l.getLineForOffset(r.first)
            assertEquals(line, l.getLineForOffset(r.last), "chip $i on one line")
            val lineText = text.substring(l.getLineStart(line), l.getLineEnd(line))
            assertTrue(expected[i] in lineText && "#sidemensunday" !in lineText, "chip $i is drawn on the line '$lineText'")
        }
    }
}
