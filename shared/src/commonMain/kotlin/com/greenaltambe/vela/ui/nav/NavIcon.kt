package com.greenaltambe.vela.ui.nav

import androidx.compose.animation.Crossfade
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.theme.LocalMotion

/**
 * A navigation icon whose outlined and filled forms cross-fade when its tab is chosen or left; it neither moves nor changes its size. [icon] gives the form
 * for "selected" or not. With [animate] off the icon just changes.
 */
@Composable
fun AnimatedNavIcon(
    selected: Boolean, animate: Boolean, contentDescription: String?,
    /** By default what the item around it says (the bar's selected or unselected colour). Never Unspecified: that draws the icon in its own black. */
    tint: Color = LocalContentColor.current,
    modifier: Modifier = Modifier, icon: @Composable (Boolean) -> ImageVector,
) {
    if (!animate) { Icon(icon(selected), contentDescription, modifier, tint); return }
    Crossfade(selected, animationSpec = VelaMotion.tween(LocalMotion.current, VelaMotion.Level.QUICK), label = "nav-icon") { on -> Icon(icon(on), contentDescription, modifier, tint) }
}
