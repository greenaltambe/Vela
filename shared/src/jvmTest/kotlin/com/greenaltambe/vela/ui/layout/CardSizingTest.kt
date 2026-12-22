package com.greenaltambe.vela.ui.layout

import androidx.compose.ui.unit.dp
import com.greenaltambe.vela.core.settings.CardSize
import com.greenaltambe.vela.core.settings.LookSettings
import com.greenaltambe.vela.core.settings.UiScale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardSizingTest {
    @Test fun mediumKeepsTheOldWidths() {
        val c = CardSizing(CardSize.MEDIUM)
        assertEquals(224.dp, c.videoMin); assertEquals(280.dp, c.shelfCard); assertEquals(150.dp, c.shortCard)
        assertEquals(120.dp, c.shelfShort(phone = true)); assertEquals(150.dp, c.shelfShort(phone = false))
        assertEquals(128.dp, c.rowPicture)
    }

    @Test fun biggerSizesGiveFewerColumnsOnTheSameWindow() {
        val cols = CardSize.entries.map { gridColumns(1856f, CardSizing(it).videoMin.value, 16f) }
        assertEquals(cols.sortedDescending(), cols)
        assertTrue(cols.first() > cols.last())
    }

    @Test fun channelPageUsesAWideWindowButNeverShrinksBelowTheOldCap() {
        assertEquals(1280.dp, CardSizing(CardSize.SMALL).channelMax(32.dp))
        assertTrue(CardSizing(CardSize.XLARGE).channelMax(32.dp) > 1280.dp)
    }

    @Test fun settingsDefaultsAreTheOldLook() {
        assertEquals(CardSize.MEDIUM, LookSettings.cardSize.default)
        assertEquals(UiScale.P100, LookSettings.uiScale.default)
    }
}
