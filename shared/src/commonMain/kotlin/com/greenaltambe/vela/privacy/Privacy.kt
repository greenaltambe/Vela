package com.greenaltambe.vela.privacy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.greenaltambe.vela.core.settings.SettingLayer
import com.greenaltambe.vela.core.settings.SettingsStore
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.currentCoroutineContext

/**
 * Incognito, in one sentence: nothing about what is watched or searched is recorded, and no request made for it carries the account.
 * It does not hide the device from the network: YouTube and the feature modules' servers still see the requests.
 */
const val INCOGNITO_TITLE = "Incognito"

/**
 * The app-wide switch ("full incognito"). It is kept across restarts, because a process the system killed must not come back recording.
 * [on] is observable state, so a screen that reads it follows it.
 */
class IncognitoSwitch(private val store: SettingsStore) {
    /** What reacts to the switch. Both run BEFORE the flag flips, on the caller's thread. */
    interface Listener {
        /** Still recording: save and report what is being watched now, for the last time. */
        fun beforeOn() {}
        /** Still incognito: stop what must not carry on into recording, and drop what was gathered meanwhile. */
        fun beforeOff() {}
    }

    var on by mutableStateOf(store.get(KEY, SettingLayer.Global) == "1")
        private set

    /** Set when the viewer comes back after a long while with incognito still on: the app asks whether to stay. It never switches by itself. */
    var askStay by mutableStateOf(false)
        private set

    private val listeners = ArrayList<Listener>()

    /** Registers [listener]; the returned function removes it. */
    fun listen(listener: Listener): () -> Unit {
        listeners += listener
        return { listeners.remove(listener) }
    }

    fun set(value: Boolean) {
        if (value == on) return
        listeners.toList().forEach { l -> runCatching { if (value) l.beforeOn() else l.beforeOff() } }
        store.put(KEY, SettingLayer.Global, if (value) "1" else "0")
        on = value
        askStay = false
    }

    /**
     * The viewer asks for incognito from outside the app (a link shared into it): on, and the question about still being in incognito is not asked,
     * however long ago the app was left, because they have only just chosen it.
     */
    fun choose() {
        set(true)
        store.put(LEFT_KEY, SettingLayer.Global, "")
        askStay = false
    }

    /** The app went off screen. */
    fun leftApp(nowMs: Long) = store.put(LEFT_KEY, SettingLayer.Global, nowMs.toString())

    /** The app is on screen again; [playing] when something is playing (the viewer never left, in that sense). It is only asked when it matters. */
    fun returned(nowMs: Long, playing: () -> Boolean) {
        val left = store.get(LEFT_KEY, SettingLayer.Global)?.toLongOrNull() ?: return
        store.put(LEFT_KEY, SettingLayer.Global, "")
        if (on && nowMs - left >= AWAY.inWholeMilliseconds && !playing()) askStay = true
    }

    fun stay() { askStay = false }

    companion object {
        /** Neither key is part of a backup or of sync. */
        const val KEY = "incognito.on"
        const val LEFT_KEY = "incognito.leftAt"
        val AWAY = 30.minutes
    }
}

/** Whether one place is incognito: [always] for a desktop incognito tab, otherwise whatever the app-wide [switch] says now. */
class Privacy(val switch: IncognitoSwitch? = null, val always: Boolean = false) {
    val isPrivate: Boolean get() = always || switch?.on == true
}

/**
 * Marks the coroutine of a request made while incognito. The fallback chain reads it: the account is not asked, and the diagnostics
 * log gets neither the query nor the video.
 */
object PrivateRequest : AbstractCoroutineContextElement(Key) {
    object Key : CoroutineContext.Key<PrivateRequest>
}

suspend fun isPrivateRequest(): Boolean = currentCoroutineContext()[PrivateRequest.Key] != null
