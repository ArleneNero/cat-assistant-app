package com.example.ui.chat

import com.example.data.local.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotesCommandDisambiguationTest {
    @Test
    fun duplicateTitlesRequireDisambiguation() {
        val notes = listOf(
            Note(id = "one", title = "Rencana Proyek", content = "A"),
            Note(id = "two", title = "Rencana Proyek", content = "B")
        )

        val candidates = findNoteCandidates("hapus catatan Rencana Proyek", notes)
        assertEquals(setOf("one", "two"), candidates.map { it.id }.toSet())
        assertNull(findNoteByQuery("hapus catatan Rencana Proyek", notes))
    }

    @Test
    fun uniqueTitleCanBeResolved() {
        val notes = listOf(
            Note(id = "one", title = "Belanja Mingguan", content = "A"),
            Note(id = "two", title = "Rencana Proyek", content = "B")
        )

        assertEquals("two", findNoteByQuery("arsipkan Rencana Proyek", notes)?.id)
    }
}
