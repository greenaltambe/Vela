@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.greenaltambe.vela.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.greenaltambe.vela.ui.theme.LocalMotion
import com.greenaltambe.vela.ui.theme.AppIcons

/** True inside a sheet that is drawn as a side panel (landscape, wide windows): menu rows there are compact and need no entrance animation. */
val LocalSheetPanel = compositionLocalOf { false }

/** Whether a sheet is a side panel in a window of this size: when the window is wider than tall (a phone turned sideways, a desktop window). */
fun sheetIsPanel(widthPx: Int, heightPx: Int): Boolean = widthPx > heightPx

/** The most height a list inside a sheet should take: [max], and never more than about half of the window (a landscape phone is under 400 dp tall). */
@Composable
fun sheetListMaxHeight(max: Dp = 420.dp): Dp {
    val h = LocalWindowInfo.current.containerSize.height
    val half = with(LocalDensity.current) { (h * 0.55f).toDp() }
    return if (h <= 0) max else minOf(max, half.coerceAtLeast(160.dp))
}

/**
 * The app's one sheet. Portrait: Material's modal bottom sheet with the extra-large top corners, a tonal container, Material's drag handle and no
 * half-open stop (a half-height first stop hid the bottom of long sheets until dragged). Landscape and wide windows (wider than tall): a side panel on
 * the end edge, full height, 320-400 dp wide, with a visible Close button, so the video stays in view and the sheet never covers the whole screen.
 * Every sheet in the app goes through here so they look and move alike. [title] names the panel for screen readers.
 */
@Composable
fun VelaSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val size = LocalWindowInfo.current.containerSize
    if (!sheetIsPanel(size.width, size.height)) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            modifier = modifier,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            content = content,
        )
        return
    }
    val density = LocalDensity.current
    val panelWidth = with(density) { (size.width * 0.38f).toDp() }.coerceIn(320.dp, 400.dp)
    val motion = LocalMotion.current
    val visible = remember { MutableTransitionState(motion.reduced).apply { targetState = true } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        ) {
            AnimatedVisibility(
                visible, Modifier.align(Alignment.CenterEnd),
                enter = if (motion.reduced) fadeIn() else slideInHorizontally { it } + fadeIn(),
            ) {
                val panelShape = MaterialTheme.shapes.extraLarge.copy(topEnd = ZeroCornerSize, bottomEnd = ZeroCornerSize)
                Box(
                    modifier.width(panelWidth).fillMaxHeight()
                        .clip(panelShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End))
                        .imePadding()
                        .semantics { if (title != null) paneTitle = title },
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalSheetPanel provides true) {
                        // The rounded start corners clip what is drawn there, so the content keeps a corner's radius of room above and below.
                        Column(Modifier.fillMaxSize().padding(vertical = 16.dp), content = content)
                    }
                    IconButton(onDismiss, Modifier.align(Alignment.TopEnd).size(48.dp).testTag("sheet.close")) { Icon(AppIcons.close, "Close") }
                }
            }
        }
    }
}

/** Material's sheet drag handle, for the panels that sit inside a page instead of in a modal sheet. */
@Composable
fun SheetHandle() { BottomSheetDefaults.DragHandle() }
