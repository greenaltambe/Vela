package com.greenaltambe.vela.player.mpv

import com.greenaltambe.vela.player.PlaybackStatus
import com.greenaltambe.vela.player.PlayerState
import com.sun.jna.NativeLibrary
import com.sun.jna.NativeLong
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Linux's C library keeps memory the process has freed: after some videos, a few hundred MB can sit there unused (measured, report 191). This hands it
 * back to the system shortly after a video is closed and every few minutes. One call took 3-7 ms during playback and dropped no frame.
 */
object FreeMemory {
    /** `malloc_trim`, where there is one (glibc); null on other systems. */
    private val trim: (() -> Unit)? by lazy {
        if (!System.getProperty("os.name").orEmpty().startsWith("Linux")) null
        else runCatching {
            val function = NativeLibrary.getInstance("c").getFunction("malloc_trim")
            val call: () -> Unit = { function.invokeInt(arrayOf<Any>(NativeLong(0))) }
            call
        }.getOrNull()
    }

    /** Gives free memory back now; does nothing where that is not possible. */
    fun release() { runCatching { trim?.invoke() } }

    /** Runs until cancelled: releases [afterClose] a video is closed (not when another follows at once) and [every] so often, also while playing. */
    suspend fun keepReleasing(player: Flow<PlayerState>, afterClose: Duration = 5.seconds, every: Duration = 5.minutes, release: () -> Unit = ::release): Unit = coroutineScope {
        launch {
            // The first value is the player before anything has played: nothing to give back yet.
            player.map { it.status == PlaybackStatus.IDLE }.distinctUntilChanged().drop(1).collectLatest { closed ->
                if (closed) { delay(afterClose); release() }
            }
        }
        while (true) { delay(every); release() }
    }
}
