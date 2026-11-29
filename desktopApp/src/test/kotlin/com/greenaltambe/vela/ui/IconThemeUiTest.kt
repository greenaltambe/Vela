@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.IconTheme
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.IconSets
import com.greenaltambe.vela.ui.theme.IconSlot
import org.junit.Test
import kotlin.test.assertEquals

/** The icon themes: a picture of every icon in each (to look at), and choosing one in Customize. */
class IconThemeUiTest {
    @Test fun everyIconOfEveryThemeIsDrawn() {
        // Two columns of slots, per theme the ordinary shape and, for the selectable ones, the filled shape.
        val rows = IconSlot.entries.chunked((IconSlot.entries.size + 1) / 2)
        for (dark in listOf(false, true)) runDesktopComposeUiTest(900, 36 * rows.first().size + 60) {
            setContent {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else MaterialTheme.colorScheme) {
                    Surface {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                            for (column in rows) Column {
                                Text("slot                                        Material      Phosphor", style = MaterialTheme.typography.labelSmall)
                                for (slot in column) Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(slot.name.lowercase(), Modifier.width(180.dp), style = MaterialTheme.typography.labelMedium)
                                    for (theme in IconTheme.entries) {
                                        val set = IconSets.of(theme)
                                        Icon(set[slot], null, Modifier.size(24.dp))
                                        if (slot.selectable) Icon(set.filled(slot), null, Modifier.size(24.dp)) else Text("", Modifier.width(24.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            waitForIdle(); screenshot(if (dark) "icons-all-dark" else "icons-all-light")
        }
    }

    @Test fun theThemeIsChosenInCustomizeAndTheAppFollows() = runDesktopComposeUiTest(900, 1600) {
        val f = buildFixture(withDownloads = false)
        setContent { AppUnderTest(f) }; waitForIdle()
        screenshot("icons-home-material")
        f.navigator.push(Route.Customize); waitForIdle()
        onNodeWithTag("icons.PHOSPHOR").performScrollTo().performClick(); waitForIdle()
        assertEquals(IconTheme.PHOSPHOR, f.services.settings.resolve(LookSettings.iconTheme))
        onNodeWithTag("icons.PHOSPHOR").assertIsSelected()
        screenshot("icons-customize-phosphor")
        f.navigator.back(); waitForIdle()
        screenshot("icons-home-phosphor")
    }
}
