package com.greenaltambe.vela.ui.theme

import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.addPathNodes
import com.greenaltambe.vela.core.settings.IconTheme
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.SettingsResolver
import kotlin.test.*

class AppIconsTest {
    private val packs = mapOf("Material" to MaterialShapes, "Phosphor" to PhosphorShapes)

    @Test fun materialHasEveryIconSoThereIsAlwaysSomethingToFallBackTo() {
        assertEquals(emptyList(), IconSlot.entries.filterNot(MaterialShapes::covers))
        assertEquals(emptySet(), IconSets.Material.borrowed)
    }

    /** Not a rule for themes, which may leave icons out: it records that this one is whole, so a new icon is noticed. */
    @Test fun phosphorHasEveryIconToo() = assertEquals(emptySet(), IconSets.of(IconTheme.PHOSPHOR).borrowed)

    @Test fun everyShapeReadsAsAPathWithinItsGrid() {
        for ((theme, pack) in packs) for ((slot, pair) in pack.icons) for (shape in listOfNotNull(pair.ordinary, pair.filled)) {
            assertTrue(shape.paths.isNotEmpty(), "$theme $slot")
            for (d in shape.paths) {
                val nodes = addPathNodes(d)
                assertTrue(nodes.size > 1, "$theme $slot: $d")
                // The text holds one command letter per node: nothing was dropped or invented in reading it.
                assertEquals(d.count { it.isLetter() && it != 'e' && it != 'E' }, nodes.size, "$theme $slot: $d")
                val first = nodes.first()
                assertTrue(first is androidx.compose.ui.graphics.vector.PathNode.MoveTo && first.x in 0f..shape.grid && first.y in 0f..shape.grid, "$theme $slot starts at $first")
            }
        }
    }

    @Test fun onlySelectableIconsHaveAFilledShapeAndItDiffers() {
        for ((theme, pack) in packs) for ((slot, pair) in pack.icons) {
            assertEquals(slot.selectable, pair.filled != null, "$theme $slot")
            pair.filled?.let { assertNotEquals(pair.ordinary.paths, it.paths, "$theme $slot: the filled shape is a different one") }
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
        for (theme in IconTheme.entries) {
            val set = IconSets.of(theme)
            assertTrue(set[IconSlot.BACK].autoMirror, "$theme"); assertTrue(set[IconSlot.PLAYLIST].autoMirror, "$theme"); assertFalse(set[IconSlot.SEARCH].autoMirror, "$theme")
        }
    }

    @Test fun theSettingChoosesTheSetAndMaterialIsTheDefault() {
        val settings = SettingsResolver(InMemorySettingsStore())
        assertSame(IconSets.Material, DefaultAppearanceSource.resolve(settings).icons)
        settings.set(LookSettings.iconTheme, IconTheme.PHOSPHOR)
        assertSame(IconSets.of(IconTheme.PHOSPHOR), DefaultAppearanceSource.resolve(settings).icons)
    }
}
