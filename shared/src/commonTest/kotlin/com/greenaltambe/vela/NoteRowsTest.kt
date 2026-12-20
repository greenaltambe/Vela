package com.greenaltambe.vela

import com.greenaltambe.vela.data.NotificationEntry
import com.greenaltambe.vela.data.NotificationKind
import com.greenaltambe.vela.ui.screens.NoteRow
import com.greenaltambe.vela.ui.screens.noteRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

class NoteRowsTest {
    private fun up(id: Long, channel: String) = NotificationEntry(id, NotificationKind.UPLOAD, "v$id", "", channel, channel, "v$id", null, Instant.fromEpochMilliseconds(1_000L - id), false)

    @Test fun threeFromOneChannelFoldWhereTheFirstStood() {
        val rows = noteRows(listOf(up(1, "A"), up(2, "B"), up(3, "A"), up(4, "A")), "Today")
        assertEquals(2, rows.size)
        val stack = assertIs<NoteRow.Stack>(rows[0])
        assertEquals(listOf(1L, 3L, 4L), stack.entries.map { it.id })
        assertIs<NoteRow.Single>(rows[1])
    }

    @Test fun twoStayTwo() = assertEquals(2, noteRows(listOf(up(1, "A"), up(2, "A")), "Today").count { it is NoteRow.Single })

    @Test fun otherKindsNeverFold() {
        val d = (1L..3L).map { NotificationEntry(it, NotificationKind.DOWNLOAD_DONE, "x", "", "", "", "", null, Instant.fromEpochMilliseconds(it), false) }
        assertEquals(3, noteRows(d, "Today").size)
    }
}
