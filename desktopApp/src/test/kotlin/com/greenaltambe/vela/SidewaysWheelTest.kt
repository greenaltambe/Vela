package com.greenaltambe.vela

import java.awt.event.InputEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseWheelEvent
import javax.swing.JPanel
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The events are the ones Java 21 sent for touchpad-style swipes under GNOME (XWayland). */
class SidewaysWheelTest {
    private val wheel = SidewaysWheel()
    private val source = JPanel()

    /** Only Linux installs it, and Java on Windows refuses to make an event for buttons 6 and 7. */
    @Before fun onLinux() = assumeTrue(System.getProperty("os.name").orEmpty().startsWith("Linux"))

    private fun button(button: Int, at: Long, id: Int = MouseEvent.MOUSE_PRESSED) =
        MouseEvent(source, id, at, InputEvent.getMaskForButton(button), 60, 40, 60, 40, 1, false, button)
    private fun down(at: Long) = MouseWheelEvent(source, MouseEvent.MOUSE_WHEEL, at, 0, 60, 40, 60, 40, 1, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1)

    @Test fun aSidewaysSwipeBecomesSidewaysScrolling() {
        val right = wheel.translate(button(5, 1000)) as MouseWheelEvent
        assertEquals(1, right.wheelRotation); assertTrue(right.isShiftDown); assertEquals(60, right.x)
        assertEquals(0, right.modifiersEx and InputEvent.getMaskForButton(5), "no button is held")
        assertEquals(-1, (wheel.translate(button(4, 1010)) as MouseWheelEvent).wheelRotation)
        assertNull(wheel.translate(button(5, 1010, MouseEvent.MOUSE_RELEASED)))
        assertNull(wheel.translate(button(5, 1010, MouseEvent.MOUSE_CLICKED)))
    }

    @Test fun aMostlyVerticalSwipeOnlyScrollsVertically() {
        var at = 1000L
        repeat(5) {
            repeat(3) { val e = down(at); assertSame(e, wheel.translate(e)); at += 12 }
            assertNull(wheel.translate(button(5, at))); at += 12
        }
        assertTrue(wheel.translate(button(5, at + 400)) is MouseWheelEvent, "the next swipe may go sideways")
    }

    @Test fun realMouseButtonsAreLeftAlone() {
        for (b in listOf(1, 2, 3, 6, 7)) { val e = button(b, 1000); assertSame(e, wheel.translate(e)) }
    }
}
