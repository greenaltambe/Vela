package com.greenaltambe.vela.ui.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.HScrollRow
import com.greenaltambe.vela.ui.components.bleed
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.components.onHold
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

/** Someone in a [VelaFaces] row: a channel. [marked] puts the ring around the picture, and [note] says to screen readers what it means. */
@Immutable
class VelaFace(val id: String, val name: String, val url: String?, val marked: Boolean = false, val note: String? = null)

/**
 * People or channels as a row of round pictures through the page's margins, such as the channels you follow. Holding one (a right click with a mouse) opens its
 * menu. [end] stays in view at the end of the row while the others scroll away under its edge, in reach of the thumb however many there are.
 */
@Composable
fun VelaFaces(faces: List<VelaFace>, onOpen: (VelaFace) -> Unit, modifier: Modifier = Modifier, onMenu: ((VelaFace) -> Unit)? = null, end: VelaAction? = null, tag: String = "faces") {
    val s = VelaTheme.styles.faces
    val gutter = Spacing.gutter
    // A picture is narrower than its place: the row starts that much further out, so that the pictures stand in line with the page.
    val side = (s.width - s.picture - (s.ring + s.ringGap) * 2) / 2
    // Who has something new is often known a moment after the row is there, or changes with a refresh. They come in at its start, so a row at its start stays there.
    val state = rememberLazyListState()
    val drawn = remember { arrayOf(faces) }
    SideEffect { if (drawn[0] !== faces) { drawn[0] = faces; if (!state.canScrollBackward) state.requestScrollToItem(0) } }
    val start = (gutter - side).coerceAtLeast(VelaTheme.spacing.xs)
    Row(modifier.bleed(gutter).testTag(tag), verticalAlignment = Alignment.Top) {
        HScrollRow(Modifier.weight(1f).then(if (end != null) Modifier.fadesAtEnd() else Modifier), Arrangement.spacedBy(VelaTheme.spacing.xs), PaddingValues(start = start, end = if (end != null) s.fade else start), state = state) {
            items(faces, key = { it.id }) { f ->
                Place(f.name, if (f.marked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, { onOpen(f) }, Modifier.then(if (onMenu != null) Modifier.onHold("Options for ${f.name}") { onMenu(f) } else Modifier).testTag("$tag.item").semantics { if (f.note != null) stateDescription = f.note }) {
                    Box(Modifier.then(if (f.marked) Modifier.border(s.ring, MaterialTheme.colorScheme.primary, VelaTheme.styles.button.shape) else Modifier).padding(s.ring + s.ringGap)) { Avatar(f.name, size = s.picture, url = f.url) }
                }
            }
        }
        if (end != null) Box(Modifier.padding(end = start)) { Place(end.label, MaterialTheme.colorScheme.onSurface, end.onClick, end.tagged()) {
            Box(Modifier.padding(s.ring + s.ringGap).size(s.picture).clip(VelaTheme.styles.button.shape).background(VelaTheme.surfaces.field), contentAlignment = Alignment.Center) {
                if (end.icon != null) Icon(end.icon, null, Modifier.size(VelaTheme.styles.row.icon), tint = MaterialTheme.colorScheme.onSurface)
            }
        } }
    }
}

/** One place of the row: the picture with a name under it, which is cut, not wrapped: the pictures are what is looked for. */
@Composable
private fun Place(name: String, ink: Color, onClick: () -> Unit, modifier: Modifier, picture: @Composable () -> Unit) = Column(
    Modifier.width(VelaTheme.styles.faces.width).clip(VelaTheme.styles.video.shape).then(modifier).clickable(role = Role.Button, onClick = onClick).padding(vertical = VelaTheme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(VelaTheme.spacing.xs),
) {
    picture()
    Text(name.colorEmoji(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

/** The last bit of the row goes over into the page, whatever its colour: there is more under the button. */
@Composable
private fun Modifier.fadesAtEnd(): Modifier {
    val fade = VelaTheme.styles.faces.fade
    val solid = MaterialTheme.colorScheme.onSurface
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val w = fade.toPx()
        drawRect(Brush.horizontalGradient(listOf(solid, Color.Transparent), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height), blendMode = BlendMode.DstIn)
    }
}
