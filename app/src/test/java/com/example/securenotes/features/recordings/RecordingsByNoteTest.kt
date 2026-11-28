package com.example.securenotes.features.recordings

import com.example.securenotes.features.recordings.domain.ObserveRecordingsByNoteUseCase
import com.example.securenotes.features.recordings.domain.Recording
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class RecordingsByNoteTest {

    @Test
    fun recordingsAreGroupedUnderTheirNote_theNoteWithTheNewestRecordingFirst() {
        val recordings = listOf(
            recording(id = 1, noteId = 10, createdAt = 100),
            recording(id = 2, noteId = 20, createdAt = 200),
            recording(id = 3, noteId = 10, createdAt = 300),
        )

        val groups = ObserveRecordingsByNoteUseCase.groupByNote(recordings, mapOf(10 to "ten", 20 to "twenty"))

        assertEquals(listOf("ten", "twenty"), groups.map { it.noteTitle })
        assertEquals(listOf(1, 3), groups[0].recordings.map { it.id })
        assertEquals(listOf(2), groups[1].recordings.map { it.id })
    }

    @Test
    fun recordingsOfANoteThatIsGone_areLeftOut() {
        val recordings = listOf(recording(id = 1, noteId = 10, createdAt = 100))

        assertEquals(emptyList<Any>(), ObserveRecordingsByNoteUseCase.groupByNote(recordings, emptyMap()))
    }

    @Test
    fun recordingsThatBelongToNoNote_areAGroupOfTheirOwn() {
        val recordings = listOf(
            recording(id = 1, noteId = 10, createdAt = 100),
            recording(id = 2, noteId = Recording.NO_NOTE, createdAt = 200),
        )

        val groups = ObserveRecordingsByNoteUseCase.groupByNote(recordings, mapOf(10 to "ten"))

        assertEquals(listOf(Recording.NO_NOTE, 10), groups.map { it.noteId })
        assertEquals(listOf(2), groups[0].recordings.map { it.id })
    }

    private fun recording(id: Int, noteId: Int, createdAt: Long) =
        Recording(id, noteId, File("r$id.m4a"), durationMs = 1_000, createdAt = createdAt)
}
