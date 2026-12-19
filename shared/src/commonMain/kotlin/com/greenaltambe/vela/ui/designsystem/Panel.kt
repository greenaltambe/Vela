package com.greenaltambe.vela.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.components.Avatar
import com.greenaltambe.vela.ui.components.SheetHandle
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.player.playerVerticalSwipe
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlinx.coroutines.launch

/** Where a [VelaPanel] stands. */
enum class PanelForm {
    /** In the room under a picture that stays in view: it has a pull bar, and pulling it down closes it. */ UNDER,
    /** Beside the picture, as high as the window. */ BESIDE,
    /** A column of the page itself, which is always there. */ COLUMN,
    /** A card over a full screen. */ CARD,
    /** A card in the room under a picture: it is pulled down like [UNDER]. */ FLOATING,
}

/** One part a [VelaPanel] can show. [id] names it for tests, as "tag.id". */
@Immutable
data class PanelPart(val id: String, val label: String)

/** A page opened from within a part, such as the replies to a comment: its title and a way back stand where the switch was. */
@Immutable
class PanelPage(val title: String, val onBack: () -> Unit)

/**
 * A place that shows one of several [parts] of the same thing, such as a video's description, comments and chapters. A switch at the top goes from one to another
 * without closing, and each part keeps its place; a single part has its name there instead. [onClose] adds the cross.
 */
@Composable
fun VelaPanel(
    parts: List<PanelPart>, shown: String, onShow: (String) -> Unit, modifier: Modifier = Modifier, form: PanelForm = PanelForm.UNDER, onClose: (() -> Unit)? = null,
    page: PanelPage? = null, tag: String = "panel", /** The part to draw, the title of the [page] open in it, and the room to keep. */ content: @Composable (part: String, page: String?, padding: PaddingValues) -> Unit,
) {
    val s = VelaTheme.styles.panel
    val space = VelaTheme.spacing
    val motion = LocalMotion.current
    var drag by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val closeAt = with(LocalDensity.current) { CLOSE_AT.toPx() }
    val pulls = onClose != null && (form == PanelForm.UNDER || form == PanelForm.FLOATING)
    // The pull bar and the line under it can both be taken hold of: the panel follows the finger, and goes back when it was not pulled far.
    val swipe = if (!pulls) Modifier else Modifier.playerVerticalSwipe(
        onDelta = { drag = (drag + it).coerceAtLeast(0f) },
        onEnd = { _, v -> if (drag > closeAt || v > FLICK) onClose() else scope.launch { animate(drag, 0f, animationSpec = VelaMotion.tween(motion)) { x, _ -> drag = x } } },
    )
    val card = form == PanelForm.CARD || form == PanelForm.FLOATING
    val side = if (form == PanelForm.COLUMN || form == PanelForm.CARD) space.smd else space.md
    val bottom = if (card) 0.dp else WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val name = page?.title ?: parts.firstOrNull { it.id == shown }?.label.orEmpty()
    Surface(
        modifier.graphicsLayer { translationY = drag }.semantics { paneTitle = name }.testTag(tag),
        shape = if (card) s.shape else RectangleShape, color = if (form == PanelForm.COLUMN) Color.Transparent else VelaTheme.surfaces.floating,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column {
            Column(swipe.fillMaxWidth().then(if (pulls) Modifier.testTag("$tag.handle") else Modifier)) {
                if (pulls) SheetHandle()
                Row(
                    Modifier.fillMaxWidth().padding(start = side, end = if (onClose != null) space.xs else side, top = if (form == PanelForm.CARD || form == PanelForm.BESIDE) space.sm else 0.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.xs),
                ) {
                    if (page != null) {
                        VelaIconButton(AppIcons.back, "Back", page.onBack, Modifier.testTag("$tag.back"))
                        Text(page.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else if (parts.size == 1) Text(name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else VelaSwitch(parts, shown, onShow, Modifier.weight(1f), tag, tight = parts.size > 3)
                    if (onClose != null) VelaIconButton(AppIcons.close, "Close", onClose, Modifier.testTag("$tag.close"))
                }
            }
            val places = rememberSaveableStateHolder()
            AnimatedContent(
                shown to page?.title, Modifier.fillMaxWidth().weight(1f), label = "panel part",
                transitionSpec = { fadeIn(VelaMotion.tween(motion, VelaMotion.Level.QUICK)) togetherWith fadeOut(VelaMotion.tween(motion, VelaMotion.Level.PRESS)) },
            ) { (part, sub) ->
                places.SaveableStateProvider("$part/$sub") { content(part, sub, PaddingValues(start = side, end = side, top = space.sm, bottom = bottom + space.lg)) }
            }
        }
    }
}

private val CLOSE_AT = 72.dp
private const val FLICK = 900f

/** Shows whether a line of a page is on, where a full-size switch would outweigh the words. The line itself is what is pressed; with its [source] the knob shows the press. */
@Composable
fun VelaSmallSwitch(checked: Boolean, modifier: Modifier = Modifier, source: MutableInteractionSource? = null) = Switch(
    checked, null,
    modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        layout((p.width * SMALL).toInt(), (p.height * SMALL).toInt()) { p.placeWithLayer(0, 0) { scaleX = SMALL; scaleY = SMALL; transformOrigin = TransformOrigin(0f, 0f) } }
    },
    interactionSource = source,
)

private const val SMALL = 0.78f

/** Short choices in one pill, the chosen one filled. It scrolls sideways where they do not all fit, with the chosen one in view. With touch the whole height of a target can be pressed. */
@Composable
fun VelaSwitch(parts: List<PanelPart>, shown: String, onShow: (String) -> Unit, modifier: Modifier = Modifier, tag: String = "switch", /** Less room around the words, for four of them in a narrow panel. */ tight: Boolean = false) {
    val s = VelaTheme.styles.panel
    val target = maxOf(VelaTheme.styles.target, s.switchHeight)
    val c = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val track = VelaTheme.surfaces.sheetGroup
    val above = (target - s.switchHeight) / 2
    Box(modifier) {
        Row(
            Modifier.clip(VelaTheme.styles.button.shape).drawBehind {
                val y = above.toPx(); val h = size.height - 2 * y
                drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
            }.horizontalScroll(rememberScrollState()).padding(horizontal = s.inset).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            parts.forEach { p ->
                val on = p.id == shown
                val source = remember { MutableInteractionSource() }
                val view = remember { BringIntoViewRequester() }
                LaunchedEffect(on) { if (on) view.bringIntoView() }
                val fill by animateColorAsState(if (on) c.primary else c.primary.copy(alpha = 0f), VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "segment")
                val ink by animateColorAsState(if (on) c.onPrimary else c.onSurface, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "segment text")
                Box(
                    Modifier.bringIntoViewRequester(view).selectable(on, source, indication = null, role = Role.Tab) { onShow(p.id) }.heightIn(min = target).padding(vertical = above + s.inset).testTag("$tag.${p.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.clip(VelaTheme.styles.button.shape).background(fill).indication(source, LocalIndication.current).heightIn(min = s.switchHeight - s.inset * 2).padding(horizontal = (if (tight) s.segmentPadding * 0.7f else s.segmentPadding)),
                        contentAlignment = Alignment.Center,
                    ) { Text(p.label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

/** A row of a [VelaLinkCard]. [detail] follows the title in a quieter colour, such as a count. */
@Immutable
class VelaLink(
    val title: String, val icon: ImageVector? = null, val detail: String? = null, val supporting: String? = null, val avatar: VelaAvatar? = null, val tag: String? = null, val onClick: () -> Unit,
)

/** Rows that each open something, in one card. A card on a page that lies flat says "this opens", so nothing else there has one. */
@Composable
fun VelaLinkCard(links: List<VelaLink>, modifier: Modifier = Modifier, /** For a card lying on another one. */ outlined: Boolean = false) {
    if (links.isEmpty()) return
    val s = VelaTheme.styles.row
    val c = MaterialTheme.colorScheme
    // Icons and pictures stand in places of one width, so the words of all rows begin on one line.
    val lead = if (links.any { it.avatar != null }) AVATAR else ICON
    Column(modifier.fillMaxWidth().clip(VelaTheme.styles.card.shape).then(if (outlined) Modifier.border(VelaTheme.cardBorder, VelaTheme.styles.card.shape) else Modifier.background(VelaTheme.surfaces.sheetGroup))) {
        links.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = VelaTheme.surfaces.cardOutline)
            Row(
                (if (l.tag != null) Modifier.testTag(l.tag) else Modifier).fillMaxWidth().clickable(role = Role.Button, onClick = l.onClick).heightIn(min = s.minHeight)
                    .padding(start = VelaTheme.styles.card.padding, end = VelaTheme.spacing.smd, top = VelaTheme.spacing.sm, bottom = VelaTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VelaTheme.spacing.smd),
            ) {
                if (l.avatar != null) Avatar(l.title, size = AVATAR, url = l.avatar.url)
                else if (l.icon != null) Box(Modifier.size(lead), contentAlignment = Alignment.Center) { Icon(l.icon, null, Modifier.size(ICON), tint = c.onSurface) }
                Column(Modifier.weight(1f)) {
                    Text(
                        buildAnnotatedString {
                            append(l.title)
                            if (l.detail != null) withStyle(SpanStyle(c.onSurfaceVariant, fontWeight = MaterialTheme.typography.bodyMedium.fontWeight)) { append("  ${l.detail}") }
                        },
                        style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    if (l.supporting != null) Text(l.supporting.colorEmoji(), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(AppIcons.chevronRight, null, Modifier.size(ICON), tint = c.onSurfaceVariant)
            }
        }
    }
}

private val ICON = 20.dp
private val AVATAR = 28.dp
