package com.greenaltambe.vela.ui.designsystem

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.ui.platform.VelaPlatform
import com.greenaltambe.vela.ui.theme.VelaStyles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ItemMenuPlaceTest {
    private val window = IntSize(1000, 700)
    private val menu = IntSize(260, 440)

    @Test fun theMenuOpensBesideTheDotsAndStaysInTheWindow() {
        assertEquals(IntOffset(340, 100), menuPlace(IntRect(300, 100, 336, 136), menu, window, 4), "to the right, level with the dots")
        assertEquals(IntOffset(636, 100), menuPlace(IntRect(900, 100, 936, 136), menu, window, 4), "to the left where there is no room")
        assertEquals(256, menuPlace(IntRect(300, 650, 336, 686), menu, window, 4).y, "moved up from the bottom edge")
        assertEquals(IntOffset(4, 4), menuPlace(IntRect(90, 0, 126, 36), IntSize(260, 900), IntSize(200, 300), 4), "a window smaller than the menu")
    }

    /** The sheet is as far from the bottom edge as from the sides, and its content clears the gesture bar; the row of buttons is kept free altogether. */
    @Test fun theSheetKeepsOneDistanceFromEveryEdge() {
        val s = VelaStyles.of(VelaPlatform.ANDROID).sheet
        assertEquals(s.margin to s.padding, sheetBottom(0.dp, s))
        assertEquals(s.margin to s.padding, sheetBottom(16.dp, s))
        assertEquals(s.margin to 16.dp, sheetBottom(24.dp, s))
        assertEquals(56.dp to s.padding, sheetBottom(48.dp, s))
        for (inset in 0..60) sheetBottom(inset.dp, s).let { (o, i) -> assertTrue(o >= s.margin && i >= s.padding && o + i >= inset.dp, "$inset") }
    }
}
