package com.greenaltambe.vela

import java.awt.AWTEvent
import java.awt.EventQueue
import java.awt.Toolkit
import java.awt.event.InputEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import kotlin.math.abs

/**
 * Two-finger sideways swipes (and tilting wheels) on Linux. X11 reports them as buttons 6 and 7, and Java passes those on as presses of mouse button 4
 * and 5 instead of as scrolling, so no row in the app ever saw a sideways swipe. Here each press becomes a wheel event with Shift held, which is how AWT
 * and Compose write sideways scrolling, and its release and click are dropped. The back and forward buttons of a mouse are 6 and 7 in Java on Linux and are
 * left alone. Not for Windows, where 4 and 5 are those buttons.
 */
internal class SidewaysWheel {
    private val vertical = ArrayDeque<Long>()
    private val sideways = ArrayDeque<Long>()

    /** What to dispatch in place of [event]: itself, a sideways wheel event, or null for nothing. */
    fun translate(event: AWTEvent): AWTEvent? {
        if (event is MouseWheelEvent) {
            if (!event.isShiftDown) vertical.note(event.`when`)
            return event
        }
        if (event !is MouseEvent || (event.button != LEFT && event.button != RIGHT)) return event
        if (event.id != MouseEvent.MOUSE_PRESSED) return null
        val now = event.`when`
        sideways.note(now)
        vertical.forgetBefore(now)
        // Fingers never move exactly up or down: a few sideways steps within a vertical swipe do not move the row under the pointer.
        if (sideways.size <= vertical.size) return null
        return MouseWheelEvent(
            event.component, MouseEvent.MOUSE_WHEEL, now, (event.modifiersEx and KEPT_MODIFIERS) or InputEvent.SHIFT_DOWN_MASK,
            event.x, event.y, event.xOnScreen, event.yOnScreen, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, if (event.button == LEFT) -1 else 1,
        )
    }

    private fun ArrayDeque<Long>.note(now: Long) { addLast(now); forgetBefore(now) }
    private fun ArrayDeque<Long>.forgetBefore(now: Long) { while (isNotEmpty() && abs(now - first()) > SAME_SWIPE_MS) removeFirst() }

    companion object {
        private const val LEFT = 4
        private const val RIGHT = 5
        private const val SAME_SWIPE_MS = 250L
        private const val KEPT_MODIFIERS = InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK or InputEvent.ALT_GRAPH_DOWN_MASK or
            InputEvent.BUTTON1_DOWN_MASK or InputEvent.BUTTON2_DOWN_MASK or InputEvent.BUTTON3_DOWN_MASK

        /** For every window of the app; call once, before the first one opens. */
        fun install() {
            val wheel = SidewaysWheel()
            Toolkit.getDefaultToolkit().systemEventQueue.push(object : EventQueue() {
                override fun dispatchEvent(event: AWTEvent) { wheel.translate(event)?.let { super.dispatchEvent(it) } }
            })
        }
    }
}
