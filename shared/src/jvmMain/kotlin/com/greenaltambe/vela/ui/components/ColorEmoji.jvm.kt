@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.greenaltambe.vela.ui.components

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.SystemFont
import org.jetbrains.skia.FontMgr

private const val LINUX_EMOJI_FONT = "Noto Color Emoji"

/** Linux, when the colour emoji font is installed; Windows is left to itself (not looked into). */
internal actual val colorEmojiFamily: FontFamily? by lazy {
    val linux = System.getProperty("os.name").orEmpty().startsWith("Linux")
    val installed = linux && runCatching { FontMgr.default.matchFamily(LINUX_EMOJI_FONT).count() > 0 }.getOrDefault(false)
    if (installed) FontFamily(SystemFont(LINUX_EMOJI_FONT)) else null
}
