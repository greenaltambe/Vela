package com.greenaltambe.vela.ui.player

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaChoiceTiles
import com.greenaltambe.vela.ui.theme.VelaTheme
import com.greenaltambe.vela.ui.components.colorEmoji
import com.greenaltambe.vela.ui.theme.AppIcons
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.shape.CircleShape
import com.greenaltambe.vela.ui.theme.ExtraColors
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.LocalMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.look.VelaMotion
import com.greenaltambe.vela.ui.look.pressable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** What a button press should feel like. The system's own "touch feedback" setting still decides whether anything is felt. */
enum class HapticKind { TICK, CLICK, CONFIRM, HEAVY, TOGGLE_ON, TOGGLE_OFF }

/** The player's haptics in one place, so every button and gesture feels from the same small vocabulary. */
@Stable
class PlayerHaptics(private val feedback: HapticFeedback) {
    fun perform(kind: HapticKind) {
        feedback.performHapticFeedback(
            when (kind) {
                HapticKind.TICK -> HapticFeedbackType.SegmentTick
                HapticKind.CLICK -> HapticFeedbackType.ContextClick
                HapticKind.CONFIRM -> HapticFeedbackType.Confirm
                HapticKind.HEAVY -> HapticFeedbackType.LongPress
                HapticKind.TOGGLE_ON -> HapticFeedbackType.ToggleOn
                HapticKind.TOGGLE_OFF -> HapticFeedbackType.ToggleOff
            },
        )
    }
    fun tick() = perform(HapticKind.TICK)
    fun click() = perform(HapticKind.CLICK)
    fun confirm() = perform(HapticKind.CONFIRM)
    fun heavy() = perform(HapticKind.HEAVY)
    fun toggle(on: Boolean) = perform(if (on) HapticKind.TOGGLE_ON else HapticKind.TOGGLE_OFF)
}

@Composable
fun rememberPlayerHaptics(): PlayerHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { PlayerHaptics(feedback) }
}

/**
 * A round player button with feedback you can see and feel: Material's highlight, and a haptic the moment the finger lands. The icon itself stays where it is.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    haptic: HapticKind = HapticKind.CLICK,
    halo: Color = ExtraColors.onMedia,
    /** A filled disc behind the icon (the player's buttons wear a translucent scrim so they read over any picture); it deepens while pressed. */
    background: Color = Color.Transparent,
    /** A press-and-hold action (a second, heavier gesture; the buzz is stronger when it fires). */
    onLongClick: (() -> Unit)? = null,
    /** A right click with a mouse (desktop): the same second action as [onLongClick], without having to hold the button. */
    onSecondaryClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val latestSecondary by androidx.compose.runtime.rememberUpdatedState(onSecondaryClick)
    val secondary = if (onSecondaryClick == null) Modifier else Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; latestSecondary?.invoke() }
            }
        }
    }
    val pressed by source.collectIsPressedAsState()
    val haptics = rememberPlayerHaptics()
    // ONE implementation for every round player button: Material 3 Expressive's own icon button (it morphs from a circle to a rounded square while
    // pressed), on the scrim disc when there is one. A press-and-hold action is added on top of the same button, so a button with one (captions)
    // looks exactly like the others: same disc, same glyph size, same press shape.
    val longFired = remember { androidx.compose.runtime.mutableStateOf(false) }
    val longTimeout = androidx.compose.ui.platform.LocalViewConfiguration.current.longPressTimeoutMillis
    val latestLong by androidx.compose.runtime.rememberUpdatedState(onLongClick)
    LaunchedEffect(pressed) {
        if (pressed && enabled) {
            longFired.value = false
            haptics.perform(haptic)
            if (latestLong != null) { delay(longTimeout); longFired.value = true; haptics.perform(HapticKind.HEAVY); latestLong?.invoke() }
        }
    }
    // The release that ends a long press must not also count as a click.
    val click: () -> Unit = { if (longFired.value) { longFired.value = false } else { onClick() } }
    val body: @Composable () -> Unit = { Box(contentAlignment = Alignment.Center) { content() } }
    if (background != Color.Transparent) androidx.compose.material3.FilledIconButton(
        onClick = click, modifier = modifier.size(size).then(secondary), enabled = enabled, interactionSource = source,
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = background, contentColor = ExtraColors.onMedia, disabledContainerColor = background.copy(alpha = 0.12f)),
        content = body,
    ) else androidx.compose.material3.IconButton(
        onClick = click, modifier = modifier.size(size).then(secondary), enabled = enabled, interactionSource = source,
        shapes = androidx.compose.material3.IconButtonDefaults.shapes(), content = body,
    )
}

/** An icon that swaps with a short pop (play becomes pause, mute becomes volume) instead of cutting. */
@Composable
fun SwapIcon(icon: ImageVector, description: String?, tint: Color, modifier: Modifier = Modifier) {
    val motion = LocalMotion.current
    val color by animateColorAsState(tint, VelaMotion.tween(motion, VelaMotion.Level.QUICK), label = "swapIconTint")
    AnimatedContent(
        targetState = icon, modifier = modifier,
        transitionSpec = {
            (fadeIn(VelaMotion.tween(motion, VelaMotion.Level.QUICK)) + scaleIn(VelaMotion.bouncy(motion), initialScale = 0.45f)) togetherWith
                (fadeOut(VelaMotion.tween(motion, VelaMotion.Level.PRESS)) + scaleOut(VelaMotion.tween(motion, VelaMotion.Level.PRESS), targetScale = 0.45f))
        },
        label = "swapIcon",
    ) { Icon(it, description, tint = color) }
}

// ---------------------------------------------------------------------------------------------------------------------------------------------
// Speed
// ---------------------------------------------------------------------------------------------------------------------------------------------

/** The speeds offered as one-tap tiles; the slider above them reaches everything in between. */
val SpeedChoices = listOf(0.25f, 0.5f, 0.75f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 4f)
const val SPEED_MIN = 0.25f
const val SPEED_MAX = 4f
private const val SPEED_STEP = 0.05f

/** "1×", "1.25×", "0.9×": no trailing zeros. */
fun formatSpeed(speed: Float): String {
    val hundredths = (speed * 100).roundToInt()
    val whole = hundredths / 100
    val frac = hundredths % 100
    return when {
        frac == 0 -> "$whole×"
        frac % 10 == 0 -> "$whole.${frac / 10}×"
        else -> "$whole.${frac.toString().padStart(2, '0')}×"
    }
}

private fun snapSpeed(raw: Float): Float = ((raw / SPEED_STEP).roundToInt() * SPEED_STEP).coerceIn(SPEED_MIN, SPEED_MAX).let { (it * 100).roundToInt() / 100f }

/** The speeds: a line with fine steps of 0.05 at both ends, and the usual ones as tiles. The speed itself stands in the title's line of the menu around it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedMenuContent(current: Float, onPick: (Float) -> Unit) {
    val haptics = rememberPlayerHaptics()
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: current
    val c = MaterialTheme.colorScheme
    val s = VelaTheme.styles.sheet
    val sliderColors = SliderDefaults.colors(thumbColor = c.primary, activeTrackColor = c.primary, inactiveTrackColor = c.onSurface.copy(alpha = 0.16f))
    Column(verticalArrangement = Arrangement.spacedBy(s.gap)) {
        Row(Modifier.fillMaxWidth().clip(s.groupShape).background(VelaTheme.surfaces.sheetGroup), verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", "Slower", enabled = shown > SPEED_MIN + 0.001f, tag = "player.speed.slower") { haptics.tick(); onPick(snapSpeed(shown - SPEED_STEP)) }
            Slider(
                value = shown,
                onValueChange = { raw ->
                    val snapped = snapSpeed(raw)
                    if (snapped != shown) { haptics.tick(); onPick(snapped) }
                    dragging = snapped
                },
                onValueChangeFinished = { dragging = null; haptics.confirm() },
                valueRange = SPEED_MIN..SPEED_MAX, modifier = Modifier.weight(1f).testTag("player.speed.slider").semantics { contentDescription = "Speed"; stateDescription = formatSpeed(shown) }, colors = sliderColors,
                thumb = { Box(Modifier.size(20.dp).clip(CircleShape).background(c.primary)) },
                track = { state -> SliderDefaults.Track(sliderState = state, modifier = Modifier.height(4.dp), colors = sliderColors, drawStopIndicator = null, thumbTrackGapSize = 0.dp) },
            )
            StepButton("+", "Faster", enabled = shown < SPEED_MAX - 0.001f, tag = "player.speed.faster") { haptics.tick(); onPick(snapSpeed(shown + SPEED_STEP)) }
        }
        VelaChoiceTiles(SpeedChoices.map { v -> VelaAction(formatSpeed(v), selected = kotlin.math.abs(shown - v) < 0.005f, tag = "player.speed.chip") { haptics.confirm(); onPick(v) } }, columns = 4)
    }
}

/** One fine step, at an end of the speed line. */
@Composable
private fun StepButton(sign: String, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) = PlayerIconButton(
    onClick, Modifier.testTag(tag).semantics { contentDescription = label }, enabled = enabled, size = VelaTheme.styles.sheet.rowHeight, haptic = HapticKind.TICK,
) { Text(sign, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f)) }

/** Slides up and fades in, [index] places after the first, so the parts of a sheet arrive one by one. Instant with Reduce motion. */
@Composable
fun Modifier.reveal(index: Int): Modifier {
    val motion = LocalMotion.current
    val enter = remember { Animatable(if (motion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!motion.reduced) { delay(VelaMotion.staggerDelayMs(motion, index).toLong()); enter.animateTo(1f, VelaMotion.tween(motion, VelaMotion.Level.STANDARD)) }
    }
    return this.graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 24.dp.toPx() }
}

/** The player's own button: a plain icon on the picture's shade, with no disc of its own. Only Play has one. */
@Composable
fun ControlButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = com.greenaltambe.vela.ui.theme.VelaTheme.styles.player.button,
    haptic: HapticKind = HapticKind.CLICK,
    onLongClick: (() -> Unit)? = null,
    onSecondaryClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) = PlayerIconButton(onClick, modifier, enabled, size, haptic, onLongClick = onLongClick, onSecondaryClick = onSecondaryClick, content = content)
