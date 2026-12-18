package com.greenaltambe.vela.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.extractor.VideoSummary
import com.greenaltambe.vela.ui.components.CardExtras
import com.greenaltambe.vela.ui.designsystem.VelaVideoRow
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.player.rememberPlayerHaptics
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.VelaTheme
import kotlin.math.roundToInt

/**
 * The queue as rows the viewer can rearrange: hold the two lines and drag a row up or down, the others make room and it drops where you let go. A tap plays that
 * video now; its three dots take it out. Screen readers get Move up and Move down instead of the drag.
 */
@Composable
fun QueueRows(services: AppServices, videos: List<VideoSummary>, extras: (VideoSummary) -> CardExtras, onPlay: (Int) -> Unit, onMove: (Int, Int) -> Unit, onRemove: (VideoSummary) -> Unit, modifier: Modifier = Modifier) {
    var dragging by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(0f) }
    val haptics = rememberPlayerHaptics()
    val motion = LocalMotion.current
    val gap = VelaTheme.spacing.smd
    val step = rowHeight + with(LocalDensity.current) { gap.toPx() }
    fun targetOf(from: Int) = if (step <= 0f) from else (from + (dragOffset / step).roundToInt()).coerceIn(0, videos.lastIndex)
    Column(modifier.fillMaxWidth().testTag("queue.list"), verticalArrangement = Arrangement.spacedBy(gap)) {
        videos.forEachIndexed { i, v ->
            key(v.id) {
                val index by rememberUpdatedState(i)
                val target = if (dragging >= 0) targetOf(dragging) else -1
                // The rows between the dragged one and where it is headed make room: they move one row the other way.
                val shift = when {
                    dragging < 0 || i == dragging -> 0f
                    dragging < target && i in (dragging + 1)..target -> -step
                    dragging > target && i in target until dragging -> step
                    else -> 0f
                }
                val moved by animateFloatAsState(shift, if (dragging >= 0) VelaMotion.tween(motion, VelaMotion.Level.QUICK) else snap(), label = "queue shift")
                val lifted = i == dragging
                val s = VelaTheme.styles.video
                val surface = VelaTheme.surfaces.floating
                val fill by animateColorAsState(if (lifted) surface else surface.copy(alpha = 0f), VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "queue row")
                Row(
                    Modifier.fillMaxWidth().onSizeChanged { if (i == 0 || rowHeight == 0f) rowHeight = it.height.toFloat() }.zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) dragOffset else moved; shadowElevation = if (lifted) LIFT.toPx() else 0f; shape = s.pressShape; clip = false }
                        .clip(s.pressShape).background(fill)
                        .semantics {
                            customActions = buildList {
                                if (i > 0) add(CustomAccessibilityAction("Move up") { onMove(index, index - 1); true })
                                if (i < videos.lastIndex) add(CustomAccessibilityAction("Move down") { onMove(index, index + 1); true })
                                add(CustomAccessibilityAction("Remove from queue") { onRemove(v); true })
                            }
                        }.testTag("queue.row"),
                ) {
                    // Beside the handle there is no room for the views as well as the age.
                    VelaVideoRow(v.copy(viewCount = null), { onPlay(index) }, Modifier.weight(1f), extras(v)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Only the handle starts a drag, so the page still scrolls with a finger on a row.
                            Box(
                                Modifier.size(VelaTheme.styles.target).testTag("queue.handle").pointerInput(v.id) {
                                    detectDragGestures(
                                        onDragStart = { dragging = index; dragOffset = 0f; haptics.click() },
                                        onDrag = { change, d -> change.consume(); dragOffset += d.y },
                                        onDragEnd = { val from = dragging; val to = if (from >= 0) targetOf(from) else from; dragging = -1; dragOffset = 0f; if (from >= 0 && to != from) { onMove(from, to); haptics.confirm() } },
                                        onDragCancel = { dragging = -1; dragOffset = 0f },
                                    )
                                },
                                contentAlignment = Alignment.CenterEnd,
                            ) { Icon(AppIcons.dragHandle, "Drag to reorder", Modifier.size(s.menuDots), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            VideoMenu(services, v, sharedCard = true, onRemoveFromQueue = { onRemove(v) })
                        }
                    }
                }
            }
        }
    }
}

private val LIFT = 6.dp
