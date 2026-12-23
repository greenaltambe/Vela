package com.greenaltambe.vela.ui.theme

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.addPathNodes
import com.greenaltambe.vela.core.settings.IconTheme
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.PhosphorWeight
import com.greenaltambe.vela.core.settings.SettingsResolver
import kotlin.test.*

class AppIconsTest {
    private val packs = mapOf(
        "Material" to MaterialShapes, "Material Rounded" to MaterialRoundedShapes, "Fluent" to FluentShapes, "Phosphor thin" to PhosphorThinShapes,
        "Phosphor light" to PhosphorLightShapes, "Phosphor" to PhosphorShapes, "Phosphor bold" to PhosphorBoldShapes,
    )
    private val sets = IconTheme.entries.flatMap { theme -> if (theme == IconTheme.PHOSPHOR) PhosphorWeight.entries.map { theme to it } else listOf(theme to PhosphorWeight.REGULAR) }

    @Test fun materialHasEveryIconSoThereIsAlwaysSomethingToFallBackTo() {
        assertEquals(emptyList(), IconSlot.entries.filterNot(MaterialShapes::covers))
        assertEquals(emptySet(), IconSets.Material.borrowed)
    }

    /**
     * Not a rule for themes, which may leave icons out: it records what each one takes from Material, so a new icon is noticed. Material Symbols draws its
     * download arrow the same off and on, so that pair is Material's. EXPAND, WIDE, PANEL, STAR, SIGN_OUT and DOCUMENT come into the packs the next time tools/icons.py writes them.
     */
    @Test fun themesBorrowOnlyWhatIsListed() {
        for ((theme, weight) in sets) {
            val borrowed = when (theme) { IconTheme.MATERIAL -> emptySet(); IconTheme.MATERIAL_ROUNDED -> setOf(IconSlot.DOWNLOAD, IconSlot.EXPAND, IconSlot.WIDE, IconSlot.PANEL, IconSlot.STAR, IconSlot.SIGN_OUT, IconSlot.DOCUMENT); else -> setOf(IconSlot.EXPAND, IconSlot.WIDE, IconSlot.PANEL, IconSlot.STAR, IconSlot.SIGN_OUT, IconSlot.DOCUMENT) }
            assertEquals(borrowed, IconSets.of(theme, weight).borrowed, "$theme $weight")
        }
        assertEquals(packs.size, sets.size)
    }

    @Test fun everyShapeReadsAsAPathStartingWithinItsGrid() {
        for ((theme, pack) in packs) for ((slot, pair) in pack.icons) for (shape in listOfNotNull(pair.ordinary, pair.filled)) {
            assertTrue(shape.paths.isNotEmpty(), "$theme $slot")
            for (d in shape.paths) {
                val nodes = addPathNodes(d)
                assertTrue(nodes.size > 1, "$theme $slot: $d")
                // The text holds one command letter per node: nothing was dropped or invented in reading it.
                assertEquals(d.count { it.isLetter() && it != 'e' && it != 'E' }, nodes.size, "$theme $slot: $d")
                // A path's first move is from nowhere, so a relative one is absolute too.
                val (x, y) = when (val first = nodes.first()) {
                    is PathNode.MoveTo -> first.x to first.y
                    is PathNode.RelativeMoveTo -> first.dx to first.dy
                    else -> fail("$theme $slot starts with $first")
                }
                assertTrue(x in 0f..shape.grid && y + shape.lift in 0f..shape.grid, "$theme $slot starts at $x $y")
            }
        }
    }

    @Test fun onlySelectableIconsHaveAFilledShapeAndItDiffers() {
        for ((theme, pack) in packs) for ((slot, pair) in pack.icons) {
            pair.filled?.let {
                assertTrue(slot.selectable, "$theme $slot has a filled shape it never shows")
                assertNotEquals(pair.ordinary.paths, it.paths, "$theme $slot: the filled shape is a different one")
            }
        }
        for (slot in IconSlot.entries.filterNot { it.selectable }) assertSame(IconSets.Material[slot], IconSets.Material.filled(slot), slot.name)
        assertSame(IconSets.Material[IconSlot.HOME], IconSets.Material[IconSlot.HOME, false]); assertSame(IconSets.Material.filled(IconSlot.HOME), IconSets.Material[IconSlot.HOME, true])
    }

    @Test fun aMissingIconOrHalfAPairComesFromTheFallbackWhole() {
        val own = IconShape(24f, listOf("M 1 1 L 2 2 Z")); val ownFilled = IconShape(24f, listOf("M 3 3 L 4 4 Z"))
        val partial = IconPack(mapOf(
            IconSlot.SEARCH to IconPair(own),                    // not selectable: one shape is enough
            IconSlot.HOME to IconPair(own, ownFilled),           // a whole pair
            IconSlot.LIKE to IconPair(own),                      // no filled shape: liked and not liked would look alike
        ))
        val set = AppIconSet(partial, MaterialShapes)
        assertEquals(IconSlot.entries.toSet() - IconSlot.SEARCH - IconSlot.HOME, set.borrowed)
        fun first(v: androidx.compose.ui.graphics.vector.ImageVector) = (v.root.first() as VectorPath).pathData
        assertEquals(addPathNodes(own.paths[0]), first(set[IconSlot.SEARCH])); assertEquals(addPathNodes(ownFilled.paths[0]), first(set.filled(IconSlot.HOME)))
        for (borrowed in listOf(IconSlot.LIKE, IconSlot.CLOSE)) assertEquals(first(IconSets.Material[borrowed]), first(set[borrowed]), borrowed.name)
        assertEquals(first(IconSets.Material.filled(IconSlot.LIKE)), first(set.filled(IconSlot.LIKE)), "both shapes of a borrowed pair")
    }

    @Test fun iconsThatPointFlipInRightToLeftInEveryTheme() {
        for ((theme, weight) in sets) {
            val set = IconSets.of(theme, weight)
            assertTrue(set[IconSlot.BACK].autoMirror, "$theme"); assertTrue(set[IconSlot.PLAYLIST].autoMirror, "$theme"); assertFalse(set[IconSlot.SEARCH].autoMirror, "$theme")
        }
    }

    @Test fun theSettingChoosesTheSetAndMaterialIsTheDefault() {
        val settings = SettingsResolver(InMemorySettingsStore())
        assertSame(IconSets.Material, DefaultAppearanceSource.resolve(settings).icons)
        for (theme in IconTheme.entries) {
            settings.set(LookSettings.iconTheme, theme)
            assertSame(IconSets.of(theme), DefaultAppearanceSource.resolve(settings).icons, "$theme")
        }
        settings.set(LookSettings.iconTheme, IconTheme.PHOSPHOR); settings.set(LookSettings.phosphorWeight, PhosphorWeight.BOLD)
        assertSame(IconSets.of(IconTheme.PHOSPHOR, PhosphorWeight.BOLD), DefaultAppearanceSource.resolve(settings).icons)
        assertNotSame(IconSets.of(IconTheme.PHOSPHOR), IconSets.of(IconTheme.PHOSPHOR, PhosphorWeight.BOLD))
    }
}
