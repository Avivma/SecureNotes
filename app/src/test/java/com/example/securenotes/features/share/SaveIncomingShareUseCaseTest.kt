package com.example.securenotes.features.share

import com.example.securenotes.features.recordings.domain.InlineState
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.domain.RecordingRepository
import com.example.securenotes.features.share.domain.IncomingShare
import com.example.securenotes.features.share.domain.IncomingShares
import com.example.securenotes.features.share.domain.SaveIncomingShareUseCase
import com.example.securenotes.shared.data.richtext.RichContentJson
import com.example.securenotes.shared.domain.model.NoteModel
import com.example.securenotes.shared.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SaveIncomingShareUseCaseTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class FakeNotes : NoteRepository {
        val saved = mutableListOf<NoteModel>()
        override suspend fun insertNote(noteModel: NoteModel): Long {
            saved += noteModel
            return saved.size.toLong()
        }
        override fun getNotesStream(): Flow<List<NoteModel>> = emptyFlow()
        override fun getRecentNotesStream(): Flow<List<NoteModel>> = emptyFlow()
        override suspend fun getNotes(): List<NoteModel> = saved
        override suspend fun getNote(noteId: Int): NoteModel? = saved.getOrNull(noteId - 1)
        override suspend fun updateNote(noteModel: NoteModel) = 0
        override suspend fun duplicateNote(noteId: Int, title: String, createdAt: Long): Int? = null
        override suspend fun renameNote(noteId: Int, title: String, updatedAt: Long) = 0
        override suspend fun deleteNote(id: Int) = 0
        override suspend fun searchNotes(query: String): List<NoteModel> = emptyList()
        override suspend fun reorderNotes(noteIds: List<Int>) = Unit
        override suspend fun updateIsFavorite(noteId: Int, isFavorite: Boolean) = Unit
        override suspend fun recordNoteOpened(noteId: Int) = Unit
    }

    private inner class FakeRecordings : RecordingRepository {
        /** Note id, file, duration. */
        val added = mutableListOf<Triple<Int, File, Long>>()
        override fun newFile(): File = File(folder.root, "recording-${added.size}.m4a")
        override suspend fun add(noteId: Int, file: File, durationMs: Long): String {
            added += Triple(noteId, file, durationMs)
            return "uuid"
        }
        override fun discard(file: File) { file.delete() }
        override fun observeRecordings(noteId: Int): Flow<List<Recording>> = emptyFlow()
        override fun observeAllRecordings(): Flow<List<Recording>> = emptyFlow()
        override suspend fun get(recordingId: Int): Recording? = null
        override suspend fun setInlineState(recordingId: Int, state: InlineState) = Unit
        override suspend fun delete(recordingId: Int) = Unit
        override suspend fun deleteAllOf(noteId: Int) = Unit
        override suspend fun copyAll(fromNoteId: Int, toNoteId: Int): Map<String, String> = emptyMap()
    }

    private val notes = FakeNotes()
    private val recordings = FakeRecordings()
    private val save = SaveIncomingShareUseCase(notes, recordings)

    @Test
    fun aSharedTextBecomesANewNote_titledByItsSubject() = runBlocking {
        val noteId = save(IncomingShare(subject = "A page", text = "https://example.com"), now = 5L)

        assertEquals(1, noteId)
        val note = notes.saved.single()
        assertEquals("A page", note.title)
        assertEquals("https://example.com", note.content)
        assertEquals("https://example.com", RichContentJson.decodeOrWrapPlain(note.richContentJson).text)
        assertEquals(5L, note.creationTime)
        assertTrue(recordings.added.isEmpty())
    }

    @Test
    fun aSharedSoundBecomesARecordingOfTheNewNote_andItsWaitingCopyIsDeleted() = runBlocking {
        val waiting = folder.newFile("waiting").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val noteId = save(IncomingShare(audio = waiting, audioName = "Voice 12.opus", audioDurationMs = 4_000))

        assertEquals("Voice 12", notes.saved.single().title)
        val (ofNote, file, duration) = recordings.added.single()
        assertEquals(noteId, ofNote)
        assertEquals(4_000L, duration)
        assertEquals(listOf<Byte>(1, 2, 3), file.readBytes().toList())
        assertFalse(waiting.exists())
    }

    @Test
    fun aSoundThatCannotBeReadLeavesNoNoteBehind() = runBlocking {
        val missing = File(folder.root, "missing")

        val result = runCatching { save(IncomingShare(audio = missing)) }

        assertTrue(result.isFailure)
        assertTrue(notes.saved.isEmpty())
        assertTrue(recordings.added.isEmpty())
    }

    @Test
    fun titles() {
        val sound = File(folder.root, "any")
        assertEquals("", SaveIncomingShareUseCase.titleOf(IncomingShare(text = "just a text")))
        assertEquals("First line", SaveIncomingShareUseCase.titleOf(IncomingShare(subject = " First line\nsecond", text = "x")))
        assertEquals("Shared recording", SaveIncomingShareUseCase.titleOf(IncomingShare(audio = sound)))
        assertEquals("With subject", SaveIncomingShareUseCase.titleOf(IncomingShare(subject = "With subject", audio = sound, audioName = "a.ogg")))
    }

    @Test
    fun aShareWaitsUntilItIsTaken_once() {
        val shares = IncomingShares()
        assertNull(shares.take())

        shares.put(IncomingShare(text = "first"))
        shares.put(IncomingShare(text = "second"))

        assertEquals("second", shares.take()?.text)
        assertNull(shares.take())
    }
}
