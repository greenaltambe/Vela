package com.greenaltambe.vela.feed

/** [text] taken apart into letters and the marks on them (Unicode's decomposed form), where the platform can. */
internal expect fun decomposed(text: String): String

/** The marks of Latin, Greek and Cyrillic writing. Others stay: in Japanese a mark makes a different letter. */
private val ACCENTS = '\u0300'..'\u036F'

/** [text] without accents, so "pokemon" finds "Pok\u00E9mon". Letters that do not come apart (such as o with a stroke) are replaced by hand. */
fun foldAccents(text: String): String {
    if (text.all { it.code < 128 }) return text
    return buildString {
        for (c in decomposed(text)) if (c !in ACCENTS) append(when (c) { '\u00F8' -> 'o'; '\u00D8' -> 'O'; '\u0142' -> 'l'; '\u0141' -> 'L'; '\u0111' -> 'd'; '\u0110' -> 'D'; else -> c })
    }
}
