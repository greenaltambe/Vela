package com.greenaltambe.vela

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.core.view.inputmethod.EditorInfoCompat

/** The share sheet's second entry (an alias of [MainActivity] in the manifest). */
internal const val INCOGNITO_SHARE = "com.greenaltambe.vela.IncognitoShare"

internal fun Intent.asksForIncognito(): Boolean = component?.className == INCOGNITO_SHARE

/**
 * Keeps the screen out of the recent-apps view while [hidden]. Android 13 and later can leave out just that preview; before it, the only way is the secure
 * window flag, which also blocks screenshots and screen recording.
 */
internal fun Activity.hideFromRecents(hidden: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hidden)
    else if (hidden) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}

/** Asks the keyboard not to learn from what is typed. A request: it is up to the keyboard to honour it. */
internal fun EditorInfo.doNotLearn() { imeOptions = imeOptions or EditorInfoCompat.IME_FLAG_NO_PERSONALIZED_LEARNING }

/** Every text field below asks the keyboard not to learn while [on]. A change restarts the keyboard's session, so an open field follows at once. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun NoLearningKeyboard(on: Boolean, content: @Composable () -> Unit) {
    val interceptor = remember(on) {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod(if (!on) request else PlatformTextInputMethodRequest { info -> request.createInputConnection(info).also { info.doNotLearn() } })
        }
    }
    InterceptPlatformTextInput(interceptor, content)
}
