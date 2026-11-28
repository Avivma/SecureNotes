package com.example.securenotes.features.recordings

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.features.recordings.data.RecordingFiles
import com.example.securenotes.features.recordings.data.RecordingRepositoryImp
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.shared.data.db.NoteDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Uses an in-memory database, never the app's notes. The sound files it makes
 * get new random names in the recordings folder and are removed at the end; no
 * existing recording is touched.
 */
@RunWith(AndroidJUnit4::class)
class RecordingRepositoryTest {

    private lateinit var db: NoteDatabase
    private lateinit var repository: RecordingRepositoryImp
    private val madeFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        repository = RecordingRepositoryImp(RecordingFiles(context), db.recordingDao())
    }

    @After
    fun tearDown() {
        runBlocking { (recordingsOf(NOTE) + recordingsOf(OTHER_NOTE)).forEach { it.file.delete() } }
        madeFiles.forEach { it.delete() }
        db.close()
    }

    @Test
    fun addedRecordings_areListedNewestFirst_onTheirNoteOnly() = runBlocking {
        add(NOTE, "first", durationMs = 1_000)
        add(NOTE, "second", durationMs = 2_000)
        add(OTHER_NOTE, "other", durationMs = 3_000)

        val recordings = recordingsOf(NOTE)

        assertEquals(listOf(2_000L, 1_000L), recordings.map { it.durationMs })
        assertEquals("second", recordings[0].file.readText())
        assertEquals(1, recordingsOf(OTHER_NOTE).size)
    }

    @Test
    fun deletingARecording_removesItsFile_andLeavesTheOthers() = runBlocking {
        add(NOTE, "first", durationMs = 1_000)
        add(NOTE, "second", durationMs = 2_000)
        val (second, first) = recordingsOf(NOTE)

        repository.delete(first.id)

        assertFalse(first.file.exists())
        assertTrue(second.file.exists())
        assertEquals(listOf(second.id), recordingsOf(NOTE).map { it.id })
    }

    @Test
    fun deletingANotesRecordings_removesAllItsFiles_andNoOtherNotes() = runBlocking {
        add(NOTE, "first", durationMs = 1_000)
        add(NOTE, "second", durationMs = 2_000)
        add(OTHER_NOTE, "other", durationMs = 3_000)
        val mine = recordingsOf(NOTE)

        repository.deleteAllOf(NOTE)

        assertTrue(recordingsOf(NOTE).isEmpty())
        assertTrue(mine.none { it.file.exists() })
        assertTrue(recordingsOf(OTHER_NOTE).single().file.exists())
    }

    @Test
    fun copyingRecordings_givesTheOtherNoteItsOwnFiles() = runBlocking {
        add(NOTE, "first", durationMs = 1_000)
        add(NOTE, "second", durationMs = 2_000)

        repository.copyAll(fromNoteId = NOTE, toNoteId = OTHER_NOTE)

        val originals = recordingsOf(NOTE)
        val copies = recordingsOf(OTHER_NOTE)
        assertEquals(originals.map { it.durationMs }, copies.map { it.durationMs })
        assertEquals(originals.map { it.createdAt }, copies.map { it.createdAt })
        originals.zip(copies).forEach { (original, copy) ->
            assertNotEquals(original.file, copy.file)
            assertArrayEquals(original.file.readBytes(), copy.file.readBytes())
        }

        // Deleting the original note's recordings leaves the copies playable.
        repository.deleteAllOf(NOTE)
        assertTrue(copies.all { it.file.exists() })
    }

    @Test
    fun discardedFile_isGone() {
        val file = repository.newFile().also { it.writeText("x") }
        madeFiles += file

        repository.discard(file)

        assertFalse(file.exists())
    }

    private suspend fun add(noteId: Int, content: String, durationMs: Long) {
        val file = repository.newFile().also { it.writeText(content) }
        madeFiles += file
        repository.add(noteId, file, durationMs)
    }

    private suspend fun recordingsOf(noteId: Int): List<Recording> = repository.observeRecordings(noteId).first()

    private companion object {
        const val NOTE = 1
        const val OTHER_NOTE = 2
    }
}
