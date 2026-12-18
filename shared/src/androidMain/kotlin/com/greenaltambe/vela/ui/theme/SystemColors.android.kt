package com.greenaltambe.vela.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme

/** The colours Android 12 and later make from the wallpaper (Material You); null on older phones. */
fun systemColors(context: Context): DynamicColors? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) DynamicColors(dynamicLightColorScheme(context), dynamicDarkColorScheme(context)) else null
