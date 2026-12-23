package com.greenaltambe.vela.ui

import androidx.compose.material3.MaterialTheme
import com.greenaltambe.vela.ui.designsystem.VelaAction
import com.greenaltambe.vela.ui.designsystem.VelaDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.greenaltambe.vela.AppServices
import com.greenaltambe.vela.core.settings.Strictness
import com.greenaltambe.vela.ui.nav.Navigator
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.ui.theme.AppIcons
import com.greenaltambe.vela.wellbeing.Hold
import com.greenaltambe.vela.wellbeing.LimitKind
import com.greenaltambe.vela.wellbeing.LocalClock

/**
 * The question when a wellbeing limit is reached (docs/GUIDE.md W12, W14). Remind: carry on at once. Delay: "carry on" counts down first.
 * Lock: only an explanation. After carrying on, what the limit paused plays again; [resume] plays this tab's player when that is not known (after a restart). Back or a tap outside always means the gentle answer (rest, leave Shorts, stop for tonight), so it is never a trap.
 */
@Composable
fun WellbeingDialog(hold: Hold, services: AppServices, navigator: Navigator, resume: () -> Unit) {
    val guard = services.wellbeing
    var now by remember { mutableStateOf(services.clock.now().toEpochMilliseconds()) }
    LaunchedEffect(hold) { while (true) { now = services.clock.now().toEpochMilliseconds(); kotlinx.coroutines.delay(250) } }
    val waitLeft = hold.waitUntil?.let { ((it - now) / 1000).coerceAtLeast(0) } ?: 0L
    val until = hold.lockedUntil?.let { at -> LocalClock.minuteOfDay(at, services.utcOffsetMinutes()).let { m -> "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}" } }
    val locked = hold.strictness == Strictness.LOCK
    fun carryOnLabel(text: String) = if (waitLeft > 0) "$text in ${waitLeft / 60}:${(waitLeft % 60).toString().padStart(2, '0')}" else text
    fun stop() { guard.stop(); if (hold.kind == LimitKind.SHORTS) navigator.selectTab(Route.Home) }
    fun saveForTomorrow() {
        navigator.nowPlaying?.let { v -> services.playlistService.launch { services.playlistService.add(services.playlists.watchLaterId(), listOf(v)) } }
        stop()
    }

    val (title, text) = when (hold.kind) {
        LimitKind.BREAK -> "Time for a break?" to when {
            locked -> "You have been watching for about ${hold.minutes} minutes. Vela is paused for a short break, until $until."
            else -> "You have been watching for about ${hold.minutes} minutes. Look away from the screen for a few minutes, stretch, drink some water."
        }
        LimitKind.SHORTS -> "Daily Shorts limit reached" to when {
            locked -> "You have watched ${hold.minutes} minutes of Shorts today, the limit you set. Shorts are closed until tomorrow."
            else -> "You have watched ${hold.minutes} minutes of Shorts today, the limit you set. Take a break, or have 5 more minutes."
        }
        LimitKind.BEDTIME -> "It's bedtime" to when {
            locked -> "Vela is paused until $until. Save what you are watching for tomorrow?"
            else -> "Time to wind down. Nothing plays by itself until morning. Save this video for tomorrow?"
        }
    }
    val icon = when (hold.kind) { LimitKind.BREAK -> AppIcons.timer; LimitKind.SHORTS -> AppIcons.shorts; LimitKind.BEDTIME -> AppIcons.history }

    val stop = when (hold.kind) {
        LimitKind.BREAK -> VelaAction(if (locked) "OK" else "Pause and rest", tag = "break.pause") { stop() }
        LimitKind.SHORTS -> VelaAction("Leave Shorts", tag = "shorts.leave") { stop() }
        LimitKind.BEDTIME -> VelaAction(if (locked) "OK" else "Stop for tonight", tag = "bedtime.stop") { stop() }
    }
    val others = buildList {
        if (hold.kind == LimitKind.BEDTIME && navigator.nowPlaying != null && !services.isPrivate) add(VelaAction("Save for tomorrow", tag = "bedtime.save") { saveForTomorrow() })
        if (!locked) {
            val (label, tag) = when (hold.kind) { LimitKind.BREAK -> "Keep watching" to "break.keep"; LimitKind.SHORTS -> "5 more minutes" to "shorts.more"; LimitKind.BEDTIME -> "Keep watching" to "bedtime.keep" }
            // Playback that the limit paused (the Shorts, a Delay) goes on; a reminder paused nothing.
            add(VelaAction(carryOnLabel(label), enabled = waitLeft == 0L, tag = tag) { if (guard.carryOn() && (hold.kind == LimitKind.SHORTS || hold.strictness == Strictness.DELAY) && !guard.resumePaused()) resume() })
        }
    }
    VelaDialog(title, { stop() }, stop, Modifier.testTag("wellbeing.dialog"), dismissLabel = null, others = others, icon = icon) {
        Text(text, Modifier.testTag("wellbeing.text"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
