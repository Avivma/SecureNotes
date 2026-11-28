package com.example.securenotes.shared.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securenotes.features.backup.data.local.RoomLocalBackupStore
import com.example.securenotes.features.backup.domain.model.NO_NOTE_UUID
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.data.RecordingFiles
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Uses its own database file, never the app's `notes.db`.
 */
@RunWith(AndroidJUnit4::class)
class BackupDatabaseTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: NoteDatabase

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migration4to5_keepsNotes_andGivesEachAUniqueUuid() = runBlocking {
        createVersion4Database(notes = listOf("first", "second"))
        db = openWithAllMigrations()

        val notes = db.backupDao().getAllNotes()
        assertEquals(listOf("first", "second"), notes.map { it.title })
        assertEquals(2, notes.map { it.uuid }.filter { it.isNotBlank() }.toSet().size)
        assertTrue(notes.all { it.needsBackup })
    }

    @Test
    fun edits_markTheNote_andDelete_leavesATombstone() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val noteDao = db.noteDao()
        val backupDao = db.backupDao()
        val id = noteDao.insertNote(NoteEntity(title = "t", content = "c", needsBackup = false)).toInt()
        assertFalse(backupDao.getAllNotes().single().needsBackup)

        noteDao.updateNote(id, "t2", "c2", "c2", lastModified = 5)
        val uuid = backupDao.getNotesNeedingBackup().single().uuid
        backupDao.markBackedUp(listOf(uuid))
        assertTrue(backupDao.getNotesNeedingBackup().isEmpty())

        noteDao.updateLastOpenedAt(id, 9)
        assertTrue("opening a note is not a change", backupDao.getNotesNeedingBackup().isEmpty())

        assertEquals(1, noteDao.deleteNote(id))
        assertEquals(listOf(uuid), backupDao.getDeletedNotes().map { it.uuid })
    }

    @Test
    fun recordings_waitUntilUploaded_andDeletingThemLeavesTombstones() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val backupDao = db.backupDao()
        val recordingDao = db.recordingDao()
        val noteId = db.noteDao().insertNote(NoteEntity(title = "t", content = "c", needsBackup = false)).toInt()
        val first = recordingDao.insert(RecordingEntity(noteId = noteId, fileName = "a.m4a", durationMs = 1)).toInt()
        recordingDao.insert(RecordingEntity(noteId = noteId, fileName = "b.m4a", durationMs = 2))
        recordingDao.insert(RecordingEntity(noteId = noteId + 100, fileName = "no-note.m4a", durationMs = 3))

        val waiting = backupDao.getRecordingsNeedingBackup()
        assertEquals("the one without a note is left out", listOf("a.m4a", "b.m4a"), waiting.map { it.recording.fileName })
        assertEquals("t", waiting.first().noteTitle)

        backupDao.markRecordingsBackedUp(listOf(waiting.first().recording.uuid))
        assertEquals(listOf("b.m4a"), backupDao.getRecordingsNeedingBackup().map { it.recording.fileName })

        backupDao.markAllNeedingBackup()
        assertEquals(2, backupDao.getRecordingsNeedingBackup().size)

        recordingDao.delete(first)
        recordingDao.deleteForNote(noteId)
        assertEquals(
            waiting.map { it.recording.uuid }.toSet(),
            backupDao.getDeletedNotes().map { it.uuid }.toSet(),
        )
        assertTrue(recordingDao.getForNote(noteId).isEmpty())
    }

    @Test
    fun recordingThatBelongsToNoNote_isBackedUp_andRestoredWithoutANote() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val store = RoomLocalBackupStore(db.backupDao(), RecordingFiles(context))
        db.recordingDao().insert(RecordingEntity(noteId = Recording.NO_NOTE, fileName = "free.m4a", durationMs = 1))

        val waiting = db.backupDao().getRecordingsNeedingBackup().single()
        assertEquals("free.m4a", waiting.recording.fileName)
        assertEquals(NO_NOTE_UUID, waiting.noteUuid)

        val download = store.newRecordingDownloadFile().apply { writeText("sound") }
        val added = store.addRestoredRecording(RemoteRecording("rec-free", NO_NOTE_UUID, 1_500, 7, 5), download)
        val restored = db.recordingDao().getForNote(Recording.NO_NOTE).first { it.uuid == "rec-free" }
        try {
            assertTrue(added)
            assertEquals(1_500L, restored.durationMs)
        } finally {
            RecordingFiles(context).fileNamed(restored.fileName).delete()
        }
    }

    @Test
    fun restoredRecording_isAttachedToItsNote_andCountsAsBackedUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val store = RoomLocalBackupStore(db.backupDao(), RecordingFiles(context))
        val noteId = db.noteDao().insertNote(NoteEntity(title = "t", content = "c")).toInt()
        val noteUuid = db.backupDao().getAllNotes().single().uuid

        val download = store.newRecordingDownloadFile().apply { writeText("sound") }
        val added = store.addRestoredRecording(RemoteRecording("rec-1", noteUuid, 1_500, 7, 5), download)
        val recording = db.recordingDao().getForNote(noteId).single()
        val file = RecordingFiles(context).fileNamed(recording.fileName)
        try {
            assertTrue(added)
            assertFalse("the temporary file became the recording", download.exists())
            assertEquals("sound", file.readText())
            assertEquals("rec-1", recording.uuid)
            assertEquals(1_500L, recording.durationMs)
            assertEquals(setOf("rec-1"), store.recordingUuids())
            assertTrue("nothing to upload", store.recordingsNeedingBackup().isEmpty())

            val orphan = store.newRecordingDownloadFile().apply { writeText("sound") }
            assertFalse(store.addRestoredRecording(RemoteRecording("rec-2", "no-such-note", 1, 1, 5), orphan))
            assertFalse("nothing is left behind", orphan.exists())
        } finally {
            file.delete()
        }
    }

    @Test
    fun recordingWithoutItsSoundFile_isNotOfferedForUpload() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        val files = RecordingFiles(context)
        val store = RoomLocalBackupStore(db.backupDao(), files)
        val noteId = db.noteDao().insertNote(NoteEntity(title = "t", content = "c")).toInt()
        val real = files.newFile().apply { writeText("sound") }
        try {
            db.recordingDao().insert(RecordingEntity(noteId = noteId, fileName = real.name, durationMs = 1))
            db.recordingDao().insert(RecordingEntity(noteId = noteId, fileName = "missing-file.m4a", durationMs = 1))

            assertEquals(listOf(real.name), store.recordingsNeedingBackup().map { it.file.name })
        } finally {
            real.delete()
        }
    }

    private fun createVersion4Database(notes: List<String>) {
        val file = context.getDatabasePath(TEST_DB).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sql ->
            sql.execSQL(
                "CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                    "content TEXT NOT NULL, lastModified INTEGER NOT NULL, createdAt INTEGER NOT NULL, " +
                    "sortOrder INTEGER NOT NULL DEFAULT 0, isFavorite INTEGER NOT NULL DEFAULT 0, " +
                    "lastOpenedAt INTEGER NOT NULL DEFAULT 0, plainContent TEXT NOT NULL DEFAULT '')"
            )
            notes.forEach { title ->
                sql.execSQL(
                    "INSERT INTO notes (title, content, lastModified, createdAt, plainContent) VALUES (?, 'c', 1, 1, 'c')",
                    arrayOf(title),
                )
            }
            sql.version = 4
        }
    }

    private fun openWithAllMigrations(): NoteDatabase =
        Room.databaseBuilder(context, NoteDatabase::class.java, TEST_DB)
            .addMigrations(*NoteDatabase.ALL_MIGRATIONS)
            .build()

    private companion object {
        const val TEST_DB = "backup-migration-test.db"
    }
}
