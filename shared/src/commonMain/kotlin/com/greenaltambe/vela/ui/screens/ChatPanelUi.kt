@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.greenaltambe.vela.ui.screens

import com.greenaltambe.vela.ui.components.colorEmoji
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.greenaltambe.vela.extractor.ChatKind
import com.greenaltambe.vela.extractor.ChatMessage
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.ui.theme.Spacing
import com.greenaltambe.vela.ui.theme.VelaTheme

/**
 * The chat of a live video, or the replay of an ended one, as a part of the video page's panel: a line that says how it stands, then the messages. A message is a
 * coloured initial, the author's name and the text; a paid message is a raised card with the amount in a pill, a membership message another. The list follows the
 * newest message while you are at its end; scroll up to read and a "Latest" pill brings you back.
 */
@Composable
fun ChatPart(chat: LiveChatState, padding: PaddingValues, modifier: Modifier = Modifier) {
    val space = VelaTheme.spacing
    val side = padding.calculateStartPadding(LocalLayoutDirection.current)
    Column(modifier.fillMaxSize().padding(start = side, end = side, top = padding.calculateTopPadding()).testTag("video.chat"), verticalArrangement = Arrangement.spacedBy(space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.sm)) {
            val status = chat.status
            if (!chat.replay && status == null) LivePill()
            Text(
                status ?: "${chat.lines.size} message${if (chat.lines.size == 1) "" else "s"}", Modifier.weight(1f).testTag("video.chat.status").semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        MessageList(chat.lines, padding.calculateBottomPadding())
    }
}

/** A small red "LIVE" pill with a softly pulsing dot. */
@Composable
private fun LivePill() {
    val pulse by rememberInfiniteTransition(label = "livePulse").animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveDot")
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Row(Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Box(Modifier.size(8.dp).graphicsLayer { alpha = pulse }.clip(CircleShape).background(MaterialTheme.colorScheme.error))
            Text("LIVE", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MessageList(lines: List<ChatMessage>, bottom: Dp) {
    val state = rememberLazyListState()
    // Follow the newest message while the viewer is at the bottom; reading older ones (scrolled up) is left alone.
    val atBottom by remember { androidx.compose.runtime.derivedStateOf { !state.canScrollForward } }
    LaunchedEffect(lines.lastOrNull()?.id) { if (lines.isNotEmpty() && atBottom) state.animateScrollToItem(lines.lastIndex) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().testTag("video.chat.lines"), state, contentPadding = PaddingValues(bottom = bottom), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(lines, key = { it.id }) { m -> ChatBubble(m, Modifier.animateItem()) }
        }
        androidx.compose.animation.AnimatedVisibility(!atBottom && lines.isNotEmpty(), Modifier.align(Alignment.BottomCenter).padding(bottom = bottom), enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.7f), exit = fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.7f)) {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            Surface(
                onClick = { scope.launch { state.animateScrollToItem(lines.lastIndex) } }, shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shadowElevation = 3.dp,
                modifier = Modifier.testTag("video.chat.latest"),
            ) {
                Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Icon(AppIcons.arrowDown, null, Modifier.size(16.dp))
                    Text("Latest", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** The colour pairs an author's initial is drawn in: a name always gets the same one. */
@Composable
private fun authorColors(author: String): Pair<Color, Color> {
    val s = MaterialTheme.colorScheme
    val pairs = listOf(s.primaryContainer to s.onPrimaryContainer, s.secondaryContainer to s.onSecondaryContainer, s.tertiaryContainer to s.onTertiaryContainer)
    return pairs[(author.hashCode() and 0x7fffffff) % pairs.size]
}

@Composable
private fun ChatBubble(m: ChatMessage, modifier: Modifier = Modifier) {
    val (bg, fg) = authorColors(m.author)
    val initial = m.author.trimStart('@').firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    when (m.kind) {
        ChatKind.TEXT -> Row(modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Text(initial, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1) }
            Column(Modifier.weight(1f)) {
                Text(m.author.colorEmoji(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(m.text.colorEmoji(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        ChatKind.SUPERCHAT, ChatKind.MEMBER -> {
            val paid = m.kind == ChatKind.SUPERCHAT
            Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = if (paid) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer, contentColor = if (paid) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer) {
                Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(m.author.colorEmoji(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val pill = m.amount ?: if (paid) null else "Member"
                        if (pill != null) Surface(shape = CircleShape, color = if (paid) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary, contentColor = if (paid) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary) {
                            Text(pill, Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    if (m.text.isNotBlank()) Text(m.text.colorEmoji(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
