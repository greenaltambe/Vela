package com.greenaltambe.vela.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * The question when a wellbeing limit is reached (docs/WELLBEING.md W12, W14). Remind: carry on at once. Delay: "carry on" counts down first.
 * Lock: only an explanation. [resume] plays this tab's player again after carrying on. Back or a tap outside always means the gentle answer (rest, leave Shorts, stop for tonight), so it is never a trap.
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

    AlertDialog(
        onDismissRequest = { stop() },
        icon = { Icon(icon, null) },
        title = { Text(title) },
        text = { Text(text, modifier = Modifier.testTag("wellbeing.text")) },
        confirmButton = {
            when (hold.kind) {
                LimitKind.BREAK -> TextButton(onClick = { stop() }, modifier = Modifier.testTag("break.pause")) { Text(if (locked) "OK" else "Pause and rest") }
                LimitKind.SHORTS -> TextButton(onClick = { stop() }, modifier = Modifier.testTag("shorts.leave")) { Text("Leave Shorts") }
                LimitKind.BEDTIME -> TextButton(onClick = { stop() }, modifier = Modifier.testTag("bedtime.stop")) { Text(if (locked) "OK" else "Stop for tonight") }
            }
        },
        dismissButton = {
            Row {
                if (hold.kind == LimitKind.BEDTIME && navigator.nowPlaying != null && !services.isPrivate)
                    TextButton(onClick = { saveForTomorrow() }, modifier = Modifier.testTag("bedtime.save")) { Text("Save for tomorrow") }
                if (!locked) {
                    val ready = waitLeft == 0L
                    val (label, tag) = when (hold.kind) { LimitKind.BREAK -> "Keep watching" to "break.keep"; LimitKind.SHORTS -> "5 more minutes" to "shorts.more"; LimitKind.BEDTIME -> "Keep watching" to "bedtime.keep" }
                    // Playback that the limit paused (the Shorts, a Delay) goes on; a reminder paused nothing.
                    TextButton(onClick = { if (guard.carryOn() && (hold.kind == LimitKind.SHORTS || hold.strictness == Strictness.DELAY)) resume() }, enabled = ready, modifier = Modifier.testTag(tag)) { Text(carryOnLabel(label)) }
                }
            }
        },
        modifier = Modifier.testTag("wellbeing.dialog"),
    )
}
