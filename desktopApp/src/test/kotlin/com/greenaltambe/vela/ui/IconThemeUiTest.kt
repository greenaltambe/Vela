@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import com.greenaltambe.vela.ui.theme.AppIconSet
import com.greenaltambe.vela.core.settings.PhosphorWeight
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.graphics.vector.addPathNodes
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
    private val variants: List<Pair<String, AppIconSet>> = IconTheme.entries.flatMap { theme ->
        if (theme == IconTheme.PHOSPHOR) PhosphorWeight.entries.map { "Ph ${it.name.lowercase()}" to IconSets.of(theme, it) }
        else listOf((if (theme == IconTheme.MATERIAL) "Material" else if (theme == IconTheme.MATERIAL_ROUNDED) "Rounded" else "Fluent") to IconSets.of(theme))
    }

    /** Catches a shape placed off its grid (a wrong view box or offset), which would draw nothing or only a corner. */
    @Test fun everyShapeLiesOnItsGridAndFillsAGoodPartOfIt() {
        val wrong = IconSets.packs.flatMapIndexed { n, pack ->
            pack.icons.flatMap { (slot, pair) ->
                listOfNotNull(pair.ordinary, pair.filled).mapNotNull { shape ->
                    val boxes = shape.paths.map { addPathNodes(it).toPath().getBounds() }
                    val left = boxes.minOf { it.left }; val right = boxes.maxOf { it.right }
                    val top = boxes.minOf { it.top } + shape.lift; val bottom = boxes.maxOf { it.bottom } + shape.lift
                    val slack = shape.grid * 0.02f
                    val ok = left >= -slack && top >= -slack && right <= shape.grid + slack && bottom <= shape.grid + slack && maxOf(right - left, bottom - top) >= shape.grid * 0.35f
                    if (ok) null else "pack $n $slot: $left $top $right $bottom of ${shape.grid}"
                }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun everyIconOfEveryThemeIsDrawn() {
        // Two columns of slots, per theme the ordinary shape and, for the selectable ones, the filled shape.
        val rows = IconSlot.entries.chunked((IconSlot.entries.size + 1) / 2)
        for (dark in listOf(false, true)) runDesktopComposeUiTest(1500, 36 * rows.first().size + 60) {
            setContent {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else MaterialTheme.colorScheme) {
                    Surface {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                            for (column in rows) Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("", Modifier.width(140.dp))
                                    for ((name, _) in variants) Text(name, Modifier.width(64.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                for (slot in column) Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(slot.name.lowercase(), Modifier.width(140.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    for ((_, set) in variants) Row(Modifier.width(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(set[slot], null, Modifier.size(24.dp))
                                        if (slot.selectable) Icon(set.filled(slot), null, Modifier.size(24.dp))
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
        f.navigator.push(Route.CustomizePage("icons")); waitForIdle()
        onNodeWithTag("icons.PHOSPHOR").performClick(); waitForIdle()
        assertEquals(IconTheme.PHOSPHOR, f.services.settings.resolve(LookSettings.iconTheme))
        onNodeWithTag("icons.PHOSPHOR").assertIsSelected()
        screenshot("icons-customize-phosphor")
        // Phosphor's weights are offered only while Phosphor is chosen.
        onNodeWithTag("customize.page.icons").performScrollToNode(hasTestTag("setting.look.phosphorWeight"))
        onNodeWithTag("setting.look.phosphorWeight").performClick(); waitForIdle()
        onNodeWithTag("setting.look.phosphorWeight.option.BOLD").performClick(); waitForIdle()
        assertEquals(PhosphorWeight.BOLD, f.services.settings.resolve(LookSettings.phosphorWeight))
        screenshot("icons-customize-bold")
        for (theme in listOf(IconTheme.FLUENT, IconTheme.MATERIAL_ROUNDED)) {
            onNodeWithTag("customize.page.icons").performScrollToNode(hasTestTag("icons.${theme.name}"))
            onNodeWithTag("icons.${theme.name}").performClick(); waitForIdle()
            assertEquals(theme, f.services.settings.resolve(LookSettings.iconTheme))
            onNodeWithTag("setting.look.phosphorWeight").assertDoesNotExist()
            screenshot("icons-customize-${theme.name.lowercase()}")
        }
        f.navigator.back(); waitForIdle()
        screenshot("icons-home-rounded")
    }
}
