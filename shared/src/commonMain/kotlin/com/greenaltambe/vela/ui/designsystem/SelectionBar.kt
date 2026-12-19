package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.theme.floatingShadow

/** One thing a [VelaSelectionBar] does with what is selected. The harsh one, such as removing, is [destructive] and stands last. */
@Immutable
class SelectionAction(val label: String, val icon: ImageVector, val tag: String, val destructive: Boolean = false, val onClick: () -> Unit)

/**
 * The actions on selected rows, in the place of the bottom bar, under the thumb: a floating bar of the bottom bar's own shape with each action named under its
 * icon. With very large text the names are left out and screen readers still read them.
 */
@Composable
fun VelaSelectionBar(actions: List<SelectionAction>, modifier: Modifier = Modifier) {
    val s = VelaTheme.styles.bottomBar
    val surfaces = VelaTheme.surfaces
    val named = LocalDensity.current.fontScale <= 1.3f
    Box(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).padding(start = s.margin, end = s.margin, bottom = s.margin)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (named) s.namedPillHeight else s.pillHeight).height(androidx.compose.foundation.layout.IntrinsicSize.Min).floatingShadow(s.shadow, s.shape).background(surfaces.floating, s.shape)
                .border(s.outline, surfaces.cardOutline, s.shape).testTag("selection.bar"),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { a ->
                val color = if (a.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                Column(
                    Modifier.weight(1f).clip(s.shape).clickable(role = Role.Button, onClick = a.onClick).semantics { contentDescription = a.label }.padding(vertical = s.inset).testTag(a.tag),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(a.icon, null, Modifier.size(s.icon), tint = color)
                    if (named) Text(a.label, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
