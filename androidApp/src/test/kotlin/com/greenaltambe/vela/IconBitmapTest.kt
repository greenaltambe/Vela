package com.greenaltambe.vela

import android.graphics.Color
import com.greenaltambe.vela.core.settings.IconTheme
import com.greenaltambe.vela.core.settings.PhosphorWeight
import com.greenaltambe.vela.ui.theme.IconSets
import com.greenaltambe.vela.ui.theme.IconSlot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconBitmapTest {
    @Test fun theMusicIconDrawsInEveryThemeAndWeight() {
        val drawn = IconTheme.entries.flatMap { theme -> PhosphorWeight.entries.map { theme to it } }.map { (theme, weight) ->
            val bitmap = iconBitmap(IconSets.of(theme, weight).shape(IconSlot.AUDIO_TRACK), 3f)
            assertEquals(72 to 72, bitmap.width to bitmap.height)
            val pixels = IntArray(72 * 72).also { bitmap.getPixels(it, 0, 72, 0, 0, 72, 72) }
            // A shape drawn off its grid would leave the bitmap empty or fill all of it.
            val inked = pixels.count { Color.alpha(it) > 128 }
            assertTrue(inked in 200..pixels.size / 2, "$theme $weight: $inked pixels")
            assertEquals(0, Color.alpha(pixels[0]), "$theme $weight: the corner is clear")
            pixels.toList()
        }
        // Material, Material Rounded, Fluent and Phosphor's four weights.
        assertEquals(7, drawn.distinct().size)
    }
}
