package com.greenaltambe.vela.ui

import com.greenaltambe.vela.library.SleepTimerMode
import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerHost
import com.greenaltambe.vela.ui.nav.Route
import com.greenaltambe.vela.wellbeing.PlayState
import kotlin.time.Duration.Companion.minutes

/** Whether what plays on this page counts as Shorts for the daily limit. */
val Route.playsShorts: Boolean get() = this == Route.Shorts || this is Route.ShortsPlayer

/** What this player (null: none yet) tells the wellbeing limits: the page in front reports its own, and on desktop every tab's is reported. */
fun PlayerHost?.playState(inShorts: Boolean, private: Boolean): PlayState {
    val session = this?.session
    return PlayState(
        playing = this?.controllerState?.value?.status == PlaybackStatus.PLAYING, inShorts = inShorts, private = private,
        pause = { session?.pause() },
        startSleepTimer = { m -> session?.let { s -> if (s.sleepTimer.value == null) s.setSleepTimer(SleepTimerMode.After(m.minutes)) } },
        resume = session?.let { s -> { s.play() } },
    )
}
