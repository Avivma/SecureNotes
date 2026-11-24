package com.example.securenotes.shared.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
            .addMigrations(
                NoteDatabase.MIGRATION_1_2,
                NoteDatabase.MIGRATION_2_3,
                NoteDatabase.MIGRATION_3_4,
                NoteDatabase.MIGRATION_4_5,
            )
            .build()

    private companion object {
        const val TEST_DB = "backup-migration-test.db"
    }
}
