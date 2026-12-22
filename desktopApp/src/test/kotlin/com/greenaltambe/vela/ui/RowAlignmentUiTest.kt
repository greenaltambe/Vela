@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.ui.components.MediaRow
import com.greenaltambe.vela.ui.designsystem.VelaVideoRow
import com.greenaltambe.vela.ui.theme.AppTheme
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertTrue

/** A row with the thumbnail beside the text: the title starts at the thumbnail's top edge, as on YouTube, in a narrow and a wide window. */
class RowAlignmentUiTest {
    private fun check(width: Int) = runDesktopComposeUiTest(width, 600) {
        setContent {
            AppTheme(SettingsResolver(InMemorySettingsStore())) {
                Column {
                    VelaVideoRow(FakeData.videos[0], {}, Modifier.testTag("row.card"))
                    MediaRow("A playlist video", null, {}, {}, Modifier.testTag("row.media"), duration = "7:10", supporting = listOf("A channel"))
                }
            }
        }
        waitForIdle()
        val picture = onNode(hasTestTag("card.thumbnail") and hasAnyAncestor(hasTestTag("row.card")), useUnmergedTree = true).getBoundsInRoot()
        assertTrue((picture.right - picture.left).value <= 129f, "the picture keeps its size in a window of $width px: $picture")
        for (row in listOf("row.card", "row.media")) {
            val thumb = onNode(hasTestTag("card.thumbnail") and hasAnyAncestor(hasTestTag(row)), useUnmergedTree = true).getBoundsInRoot()
            val title = onNode(hasTestTag("card.title") and hasAnyAncestor(hasTestTag(row)), useUnmergedTree = true).getBoundsInRoot()
            assertTrue(abs((title.top - thumb.top).value) <= 1f, "$row at $width px: title top ${title.top}, thumbnail top ${thumb.top}")
            assertTrue(title.bottom < thumb.bottom, "$row at $width px: a short title ends above the thumbnail's bottom")
        }
    }

    @Test fun narrow() = check(420)
    @Test fun wide() = check(1400)
}
