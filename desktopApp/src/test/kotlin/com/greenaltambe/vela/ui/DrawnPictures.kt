package com.greenaltambe.vela.ui

import java.awt.Color
import java.awt.Polygon
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Pictures for invented videos and channels, drawn here, so that a page can be looked at without loading anything. */
object DrawnPictures {
    private val pictures = File("build/tmp/drawn-pictures").also { it.mkdirs() }
    /** The picture of a video, one of four. */
    fun video(i: Int): String = File(pictures, "p${i % 4}.png").also { f ->
        if (!f.exists()) ImageIO.write(BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB).also { img ->
            val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.scale(4.0, 4.0)
            fun fill(c: Int, x: Int, y: Int, w: Int, h: Int) { g.color = Color(c); g.fillRect(x, y, w, h) }
            fun round(c: Int, x: Int, y: Int, w: Int, h: Int) { g.color = Color(c); g.fillOval(x, y, w, h) }
            fun shape(c: Int, vararg p: Int) { g.color = Color(c); g.fillPolygon(Polygon(p.filterIndexed { n, _ -> n % 2 == 0 }.toIntArray(), p.filterIndexed { n, _ -> n % 2 == 1 }.toIntArray(), p.size / 2)) }
            when (i % 4) {
                0 -> { fill(0xF4B183, 0, 0, 160, 90); round(0xFFF0CF, 97, 23, 30, 30); shape(0xA8543F, 0, 56, 34, 34, 64, 54, 98, 28, 160, 62, 160, 90, 0, 90); fill(0x5A2A35, 0, 68, 160, 22) }
                1 -> { fill(0x9FD0DC, 0, 0, 160, 90); fill(0x2F7F93, 0, 54, 160, 36); shape(0xFFFFFF, 78, 14, 78, 56, 48, 56); shape(0xE9564A, 83, 22, 83, 56, 109, 56); shape(0x17323D, 42, 60, 118, 60, 107, 73, 54, 73) }
                2 -> { fill(0xE8D3B0, 0, 0, 160, 90); fill(0x9A6A44, 0, 62, 160, 28); round(0xF7F2EA, 38, 45, 84, 30); round(0xC9502E, 50, 48, 60, 18) }
                else -> { fill(0x26315C, 0, 0, 160, 90); round(0xF7E9B8, 30, 16, 20, 20); fill(0x11183A, 92, 36, 22, 54); fill(0x11183A, 120, 24, 26, 66); fill(0x11183A, 64, 50, 22, 40); fill(0xFFD36B, 98, 44, 4, 5); fill(0xFFD36B, 126, 34, 5, 6); fill(0xFFD36B, 70, 60, 5, 5) }
            }
            g.dispose()
        }, "png", f)
    }.toURI().toString()

    private val colours = listOf(0x2F7F93, 0x8A5A34, 0x5B4A8A, 0xA8543F, 0xB07A1E, 0x7A3B4E, 0x2E6B52, 0x3F5F9A, 0x6E7F2A, 0x33506B)

    /** The round picture of a channel: its first letter on a colour. */
    fun channel(name: String, i: Int): String = File(pictures, "c${i % 10}-${name.take(1)}.png").also { f ->
        if (!f.exists()) ImageIO.write(BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB).also { img ->
            val g = img.createGraphics(); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color(colours[i % colours.size]); g.fillRect(0, 0, 160, 160)
            g.color = Color.WHITE; g.font = g.font.deriveFont(java.awt.Font.BOLD, 68f)
            g.drawString(name.take(1), 80 - g.fontMetrics.stringWidth(name.take(1)) / 2, 104); g.dispose()
        }, "png", f)
    }.toURI().toString()
}
