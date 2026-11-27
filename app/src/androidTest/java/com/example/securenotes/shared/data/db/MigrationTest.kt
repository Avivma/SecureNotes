package com.example.securenotes.shared.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Upgrades a database as the previous app version left it. Uses its own
 * database file, never the app's notes. Room refuses to open the upgraded
 * database unless it matches the entities exactly, so opening it is the check.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private var db: NoteDatabase? = null

    @Before
    fun setUp() {
        context.deleteDatabase(DB_NAME)
    }

    @After
    fun tearDown() {
        db?.close()
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun version5Database_isUpgraded_keepingItsNotes() = runBlocking {
        createVersion5Database()

        val upgraded = Room.databaseBuilder(context, NoteDatabase::class.java, DB_NAME)
            .addMigrations(*NoteDatabase.ALL_MIGRATIONS)
            .build()
            .also { db = it }

        val note = upgraded.noteDao().getNotes().single()
        assertEquals("old title", note.title)
        assertEquals("old text", note.plainContent)
        assertEquals("uuid-1", note.uuid)
        assertFalse(note.needsBackup)
        assertTrue(upgraded.recordingDao().getForNote(note.id).isEmpty())
        assertTrue(upgraded.reminderDao().getNotNotified().isEmpty())

        // The new tables work after the upgrade.
        upgraded.recordingDao().insert(RecordingEntity(noteId = note.id, fileName = "a.m4a", durationMs = 1500))
        val reminderId = upgraded.reminderDao().insert(ReminderEntity(text = "call", remindAt = 777L)).toInt()
        assertEquals(1500L, upgraded.recordingDao().getForNote(note.id).single().durationMs)
        assertEquals(777L, upgraded.reminderDao().get(reminderId)?.remindAt)
    }

    @Test
    fun version6Database_withAReminderOnANote_keepsEverything_andTheReminderStandsOnItsOwn() = runBlocking {
        createVersion5Database()
        upgradeToVersion6WithData()

        val upgraded = Room.databaseBuilder(context, NoteDatabase::class.java, DB_NAME)
            .addMigrations(*NoteDatabase.ALL_MIGRATIONS)
            .build()
            .also { db = it }

        val note = upgraded.noteDao().getNotes().single()
        assertEquals("old title", note.title)
        assertEquals("old text", note.plainContent)
        assertEquals("uuid-1", note.uuid)
        assertEquals(10L, note.lastModified)
        assertEquals(listOf("rec.m4a"), upgraded.recordingDao().getForNote(note.id).map { it.fileName })
        // Version 8: a recording made before recordings were backed up still has to be uploaded.
        val waiting = upgraded.backupDao().getRecordingsNeedingBackup().single()
        assertEquals("r-1", waiting.recording.uuid)
        assertEquals("uuid-1", waiting.noteUuid)
        assertEquals("old title", waiting.noteTitle)
        // Versions 9 and 10: a recording can get a transcript and a summary, and they go when it goes.
        upgraded.transcriptDao().save(TranscriptEntity(waiting.recording.id, "the text"))
        upgraded.transcriptDao().saveSummary(RecordingSummaryEntity(waiting.recording.id, "short"))
        assertEquals("the text", upgraded.transcriptDao().get(waiting.recording.id)?.text)
        assertEquals("short", upgraded.transcriptDao().observeAllSummaries().first().single().text)
        upgraded.recordingDao().delete(waiting.recording.id)
        assertTrue(upgraded.transcriptDao().observeAll().first().isEmpty())
        assertTrue(upgraded.transcriptDao().observeAllSummaries().first().isEmpty())

        val reminder = upgraded.reminderDao().getNotNotified().single()
        assertEquals("old title", reminder.text)
        assertEquals(4_000L, reminder.remindAt)
        assertTrue(reminder.uuid.isNotBlank())
        assertTrue(reminder.needsBackup)

        // Notes still get new ids after the table was rebuilt.
        val newId = upgraded.noteDao().insertNote(NoteEntity(title = "new", content = "c")).toInt()
        assertTrue(newId > note.id)
    }

    /** What the test build of version 6 did, plus a reminder on the note and a recording. */
    private fun upgradeToVersion6WithData() {
        val file = context.getDatabasePath(DB_NAME)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { sql ->
            sql.execSQL("ALTER TABLE notes ADD COLUMN reminderAt INTEGER")
            sql.execSQL(
                "CREATE TABLE recordings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uuid TEXT NOT NULL, " +
                    "noteId INTEGER NOT NULL, fileName TEXT NOT NULL, durationMs INTEGER NOT NULL, " +
                    "createdAt INTEGER NOT NULL)"
            )
            sql.execSQL("CREATE INDEX index_recordings_noteId ON recordings (noteId)")
            sql.execSQL("CREATE UNIQUE INDEX index_recordings_uuid ON recordings (uuid)")
            sql.execSQL("UPDATE notes SET reminderAt = 4000")
            sql.execSQL(
                "INSERT INTO recordings (uuid, noteId, fileName, durationMs, createdAt) " +
                    "VALUES ('r-1', 1, 'rec.m4a', 1500, 7)"
            )
            sql.version = 6
        }
    }

    /** The tables exactly as app version 5 (Drive backup) created them, with one note. */
    private fun createVersion5Database() {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(DB_NAME)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE notes (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "title TEXT NOT NULL, " +
                            "content TEXT NOT NULL, " +
                            "plainContent TEXT NOT NULL, " +
                            "lastModified INTEGER NOT NULL, " +
                            "createdAt INTEGER NOT NULL, " +
                            "sortOrder INTEGER NOT NULL, " +
                            "isFavorite INTEGER NOT NULL, " +
                            "lastOpenedAt INTEGER NOT NULL, " +
                            "uuid TEXT NOT NULL, " +
                            "needsBackup INTEGER NOT NULL)"
                    )
                    db.execSQL("CREATE UNIQUE INDEX index_notes_uuid ON notes (uuid)")
                    db.execSQL("CREATE TABLE deleted_notes (uuid TEXT NOT NULL PRIMARY KEY, deletedAt INTEGER NOT NULL)")
                    db.execSQL(
                        "INSERT INTO notes (title, content, plainContent, lastModified, createdAt, sortOrder, " +
                            "isFavorite, lastOpenedAt, uuid, needsBackup) " +
                            "VALUES ('old title', 'old text', 'old text', 10, 5, 0, 0, 0, 'uuid-1', 0)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(configuration).apply {
            writableDatabase
            close()
        }
    }

    private companion object {
        const val DB_NAME = "migration_test.db"
    }
}
