package com.greenaltambe.vela

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.core.view.inputmethod.EditorInfoCompat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IncognitoAndroidTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun theShareSheetHasASecondEntryThatAsksForIncognito() {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").addCategory(Intent.CATEGORY_DEFAULT).setPackage(context.packageName)
        val found = context.packageManager.queryIntentActivities(send, 0).map { it.activityInfo }
        assertEquals(setOf("com.greenaltambe.vela.MainActivity", INCOGNITO_SHARE), found.map { it.name }.toSet())
        assertEquals("com.greenaltambe.vela.MainActivity", found.single { it.name == INCOGNITO_SHARE }.targetActivity)
        assertTrue(Intent(send).setClassName(context.packageName, INCOGNITO_SHARE).asksForIncognito())
        assertFalse(Intent(send).setClassName(context.packageName, "com.greenaltambe.vela.MainActivity").asksForIncognito())
        assertFalse(send.asksForIncognito())
    }

    @Test fun theKeyboardIsAskedNotToLearnAndKeepsItsOtherOptions() {
        val info = EditorInfo().apply { imeOptions = EditorInfo.IME_ACTION_SEARCH }
        info.doNotLearn()
        assertEquals(EditorInfo.IME_ACTION_SEARCH or EditorInfoCompat.IME_FLAG_NO_PERSONALIZED_LEARNING, info.imeOptions)
    }

    @Test fun beforeAndroid13TheWindowIsMadeSecureWhileHidden() {
        val real = Build.VERSION.SDK_INT
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        fun secure() = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        try {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 32)
            activity.hideFromRecents(true); assertTrue(secure())
            activity.hideFromRecents(false); assertFalse(secure())
        } finally { ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", real) }
        // Android 13 on: only the preview is left out, screenshots stay possible.
        activity.hideFromRecents(true); assertFalse(secure())
    }
}
