package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.greenaltambe.vela.ui.platform.LocalVelaPlatform
import com.greenaltambe.vela.ui.theme.Accent
import com.greenaltambe.vela.ui.theme.VelaTheme

/** Material pads every control to 48 dp. Inside a shared component that floor is the platform's own: 48 dp with touch, less with a mouse. */
@Composable
internal fun PlatformTarget(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides VelaTheme.styles.target, content = content)

/**
 * [Accent]'s blended colours behind a Material control that can only take one colour, drawn exactly as large as the control itself: the room for a finger is
 * around this box, not inside it. [modifier] is the control's own.
 */
@Composable
internal fun AccentGround(shape: Shape, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) = PlatformTarget {
    val ground = Modifier.background(Accent.brush, shape)
    Box(modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center, propagateMinConstraints = true) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) { content(ground) }
    }
}

/** How much a button asks for attention. One [PRIMARY] on a screen or a dialog at most. */
enum class ButtonKind { PRIMARY, SECONDARY, TEXT }

/** The app's button. [destructive] colours it as a warning, for something that cannot be undone. */
@Composable
fun VelaButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.PRIMARY, icon: ImageVector? = null, enabled: Boolean = true, destructive: Boolean = false,
) {
    val s = VelaTheme.styles.button
    val c = MaterialTheme.colorScheme
    val colors = when (kind) {
        ButtonKind.PRIMARY -> if (destructive) ButtonDefaults.buttonColors(c.error, c.onError) else ButtonDefaults.buttonColors()
        ButtonKind.SECONDARY -> ButtonDefaults.buttonColors(VelaTheme.surfaces.button, if (destructive) c.error else c.onSecondaryContainer)
        ButtonKind.TEXT -> ButtonDefaults.textButtonColors(contentColor = if (destructive) c.error else c.primary)
    }
    val side = if (kind == ButtonKind.TEXT) s.padding / 2 else s.padding
    val blended = kind == ButtonKind.PRIMARY && !destructive && enabled && Accent.look != null
    val button = @Composable { m: Modifier ->
        Button(
            onClick, m.heightIn(min = s.minHeight), enabled = enabled, shape = s.shape, colors = if (blended) ButtonDefaults.buttonColors(Color.Transparent, Accent.onBrush) else colors, elevation = null,
            contentPadding = PaddingValues(horizontal = side, vertical = VelaTheme.spacing.xs),
        ) {
            if (icon != null) { Icon(icon, null, Modifier.size(s.icon)); Spacer(Modifier.width(VelaTheme.spacing.sm)) }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (blended) AccentGround(s.shape, modifier, button) else PlatformTarget { button(modifier) }
}

/**
 * A round button with a ground of its own, for where there is no bar or row to hold it, such as beside a picture. [floating] is for one that lies over a page, in the look of the
 * floating bottom bar. [label] is what screen readers say, and the tooltip under a mouse.
 */
@Composable
fun VelaRoundButton(
    icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = VelaTheme.styles.shorts.round, selected: Boolean = false, enabled: Boolean = true, floating: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val bar = VelaTheme.styles.bottomBar
    val fill = if (selected) c.primary else if (floating) VelaTheme.surfaces.floating else VelaTheme.surfaces.sheetGroup
    val button = @Composable { m: Modifier ->
        androidx.compose.material3.Surface(
            onClick, m.size(size), enabled = enabled, shape = bar.shape, color = fill, contentColor = if (selected) c.onPrimary else c.onSurface,
            border = if (floating) androidx.compose.foundation.BorderStroke(bar.outline, VelaTheme.surfaces.cardOutline) else null,
        ) { androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) { Icon(icon, label, Modifier.size(bar.icon).alpha(if (enabled) 1f else DISABLED_ALPHA)) } }
    }
    if (LocalVelaPlatform.current.pointer) VelaTooltip(label, modifier) { button(Modifier) } else button(modifier)
}

/** A button that is only an icon. [label] is what screen readers say, and the tooltip under a mouse. [selected] is for one that switches something on. */
@Composable
fun VelaIconButton(
    icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false,
) {
    val s = VelaTheme.styles.button
    val c = MaterialTheme.colorScheme
    val colors = IconButtonDefaults.iconButtonColors(
        containerColor = if (selected) c.secondaryContainer else Color.Transparent, contentColor = if (selected) c.onSecondaryContainer else c.onSurfaceVariant,
    )
    val button = @Composable { m: Modifier ->
        PlatformTarget { IconButton(onClick, m.size(s.minHeight), enabled = enabled, colors = colors) { Icon(icon, label, Modifier.size(VelaTheme.styles.row.icon)) } }
    }
    if (LocalVelaPlatform.current.pointer) VelaTooltip(label, modifier) { button(Modifier) } else button(modifier)
}
