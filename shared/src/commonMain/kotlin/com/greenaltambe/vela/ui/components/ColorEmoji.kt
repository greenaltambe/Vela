package com.greenaltambe.vela.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily

/**
 * The font emoji have to be asked for by name, or null where the system draws them in colour by itself. On Linux, text fonts that carry black and white
 * versions of many emoji (DejaVu Sans, Symbola) are otherwise picked before the colour font, so some emoji come out as outlines and others in colour.
 */
internal expect val colorEmojiFamily: FontFamily?

/** This text with its emoji in the colour emoji font; the rest of it, and any links, as they were. Use it on text that comes from YouTube. */
fun String.colorEmoji(family: FontFamily? = colorEmojiFamily): AnnotatedString = AnnotatedString(this).colorEmoji(family)

fun AnnotatedString.colorEmoji(family: FontFamily? = colorEmojiFamily): AnnotatedString {
    if (family == null) return this
    val found = emojiRanges(text)
    if (found.isEmpty()) return this
    return buildAnnotatedString {
        append(this@colorEmoji)
        for (r in found) addStyle(SpanStyle(fontFamily = family), r.first, r.last + 1)
    }
}

/**
 * The parts of [text] that are to be drawn as emoji, by Unicode's rules: characters that are emoji by default, and others only when the text asks for
 * it (U+FE0F, a skin tone, a keycap). A character followed by U+FE0E, or a plain digit, heart or copyright sign, stays text. Joined sequences, skin
 * tones, flags and keycaps are kept whole; neighbouring ones are one range.
 */
fun emojiRanges(text: String): List<IntRange> {
    fun at(i: Int): Int {
        if (i >= text.length) return -1
        val c = text[i]
        if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) return 0x10000 + ((c.code - 0xD800) shl 10) + (text[i + 1].code - 0xDC00)
        return c.code
    }
    fun width(cp: Int) = if (cp >= 0x10000) 2 else 1
    val out = ArrayList<IntRange>()
    var i = 0
    while (i < text.length) {
        val cp = at(i)
        val after = i + width(cp)
        val next = at(after)
        val keycap = next == KEYCAP || (next == EMOJI_STYLE && at(after + 1) == KEYCAP)
        val emoji = next != TEXT_STYLE && (isEmojiByDefault(cp) || (next == EMOJI_STYLE && (cp >= 0x2000 || cp == 0xA9 || cp == 0xAE)) || next in SKIN_TONES || (keycap && isKeycapBase(cp)))
        if (!emoji) { i = after; continue }
        var end = after
        // A flag is a pair of regional letters.
        if (cp in REGIONAL && next in REGIONAL) end += width(next)
        while (true) {
            val c = at(end)
            if (c == EMOJI_STYLE || c in SKIN_TONES || c == KEYCAP || c in TAGS) end += width(c)
            else if (c == JOINER && at(end + 1) >= 0) end += 1 + width(at(end + 1))
            else break
        }
        val last = out.lastOrNull()
        if (last != null && last.last + 1 == i) out[out.lastIndex] = last.first until end else out += i until end
        i = end
    }
    return out
}

private const val TEXT_STYLE = 0xFE0E
private const val EMOJI_STYLE = 0xFE0F
private const val JOINER = 0x200D
private const val KEYCAP = 0x20E3
private val SKIN_TONES = 0x1F3FB..0x1F3FF
private val REGIONAL = 0x1F1E6..0x1F1FF
private val TAGS = 0xE0020..0xE007F

private fun isKeycapBase(cp: Int) = cp == '#'.code || cp == '*'.code || cp in '0'.code..'9'.code

/** Unicode's Emoji_Presentation characters (emoji-data.txt), as ranges in pairs. */
private val BY_DEFAULT = intArrayOf(
    0x231A, 0x231B, 0x23E9, 0x23EC, 0x23F0, 0x23F0, 0x23F3, 0x23F3, 0x25FD, 0x25FE, 0x2614, 0x2615, 0x2648, 0x2653, 0x267F, 0x267F, 0x2693, 0x2693,
    0x26A1, 0x26A1, 0x26AA, 0x26AB, 0x26BD, 0x26BE, 0x26C4, 0x26C5, 0x26CE, 0x26CE, 0x26D4, 0x26D4, 0x26EA, 0x26EA, 0x26F2, 0x26F3, 0x26F5, 0x26F5,
    0x26FA, 0x26FA, 0x26FD, 0x26FD, 0x2705, 0x2705, 0x270A, 0x270B, 0x2728, 0x2728, 0x274C, 0x274C, 0x274E, 0x274E, 0x2753, 0x2755, 0x2757, 0x2757,
    0x2795, 0x2797, 0x27B0, 0x27B0, 0x27BF, 0x27BF, 0x2B1B, 0x2B1C, 0x2B50, 0x2B50, 0x2B55, 0x2B55,
    0x1F004, 0x1F004, 0x1F0CF, 0x1F0CF, 0x1F18E, 0x1F18E, 0x1F191, 0x1F19A, 0x1F1E6, 0x1F1FF, 0x1F201, 0x1F201, 0x1F21A, 0x1F21A, 0x1F22F, 0x1F22F,
    0x1F232, 0x1F236, 0x1F238, 0x1F23A, 0x1F250, 0x1F251, 0x1F300, 0x1F320, 0x1F32D, 0x1F335, 0x1F337, 0x1F37C, 0x1F37E, 0x1F393, 0x1F3A0, 0x1F3CA,
    0x1F3CF, 0x1F3D3, 0x1F3E0, 0x1F3F0, 0x1F3F4, 0x1F3F4, 0x1F3F8, 0x1F43E, 0x1F440, 0x1F440, 0x1F442, 0x1F4FC, 0x1F4FF, 0x1F53D, 0x1F54B, 0x1F54E,
    0x1F550, 0x1F567, 0x1F57A, 0x1F57A, 0x1F595, 0x1F596, 0x1F5A4, 0x1F5A4, 0x1F5FB, 0x1F64F, 0x1F680, 0x1F6C5, 0x1F6CC, 0x1F6CC, 0x1F6D0, 0x1F6D2,
    0x1F6D5, 0x1F6D8, 0x1F6DC, 0x1F6DF, 0x1F6EB, 0x1F6EC, 0x1F6F4, 0x1F6FC, 0x1F7E0, 0x1F7EB, 0x1F7F0, 0x1F7F0, 0x1F90C, 0x1F93A, 0x1F93C, 0x1F945,
    0x1F947, 0x1F9FF, 0x1FA70, 0x1FAFF,
)

private fun isEmojiByDefault(cp: Int): Boolean {
    if (cp < BY_DEFAULT[0]) return false
    var i = 0
    while (i < BY_DEFAULT.size) { if (cp in BY_DEFAULT[i]..BY_DEFAULT[i + 1]) return true; i += 2 }
    return false
}
