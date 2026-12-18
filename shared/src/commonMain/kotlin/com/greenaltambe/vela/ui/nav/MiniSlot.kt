package com.greenaltambe.vela.ui.nav

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.designsystem.rememberMiniPlayerSize
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * Where the shell has set aside room for the mini player, in window pixels: a strip as wide as the page, above the bottom bar (NaN until it has been
 * laid out, or while no video is playing). The shell writes it from [MiniPlayerSlotSpacer]; the player sheet reads it in its layout and puts the card
 * at the top of the strip, so the card follows the bar whatever the window and the sheet needs no sizes of its own.
 */
@Stable
class MiniSlot {
    var top by mutableFloatStateOf(Float.NaN)
    var left by mutableFloatStateOf(Float.NaN)
    var width by mutableFloatStateOf(Float.NaN)
    /** How much nearer to the window's edge the open video page starts, in pixels: the side bar is folded beside it. Its room stays, so the page under it is not laid out again. */
    var reclaimed by mutableFloatStateOf(0f)
    val isSet: Boolean get() = !top.isNaN() && !left.isNaN() && !width.isNaN()
}

/** The room for the mini player's card and the gap under it, which reports to [slot] where it is. */
@Composable
fun MiniPlayerSlotSpacer(slot: MiniSlot, modifier: Modifier = Modifier, floating: Boolean = false) {
    // The floating window takes no room of its own (it hovers over the page); the strip still tells the sheet where the page area is.
    val height = if (floating) 0.dp else rememberMiniPlayerSize().height + VelaTheme.styles.miniBar.gap
    Spacer(
        modifier.fillMaxWidth().height(height).onGloballyPositioned { c -> val p = c.positionInWindow(); slot.left = p.x; slot.top = p.y; slot.width = c.size.width.toFloat() },
    )
}
