package com.example.securenotes.shared.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

@Database(entities = [NoteEntity::class, DeletedNoteEntity::class, RecordingEntity::class, ReminderEntity::class, TranscriptEntity::class, RecordingSummaryEntity::class], version = 11, exportSchema = false)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun backupDao(): BackupDao
    abstract fun recordingDao(): RecordingDao
    abstract fun reminderDao(): ReminderDao
    abstract fun transcriptDao(): TranscriptDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE notes ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                database.execSQL("UPDATE notes SET sortOrder = id")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE notes ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE notes ADD COLUMN lastOpenedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE notes ADD COLUMN plainContent TEXT NOT NULL DEFAULT ''")
                database.execSQL("UPDATE notes SET plainContent = content")
            }
        }

        /** Drive backup: a stable uuid per note, a "changed since backup" flag, and delete tombstones. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE notes ADD COLUMN uuid TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE notes ADD COLUMN needsBackup INTEGER NOT NULL DEFAULT 1")
                val ids = mutableListOf<Int>()
                database.query("SELECT id FROM notes").use { cursor ->
                    while (cursor.moveToNext()) ids += cursor.getInt(0)
                }
                ids.forEach { id ->
                    database.execSQL("UPDATE notes SET uuid = ? WHERE id = ?", arrayOf<Any>(UUID.randomUUID().toString(), id))
                }
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notes_uuid ON notes (uuid)")
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS deleted_notes (uuid TEXT NOT NULL PRIMARY KEY, deletedAt INTEGER NOT NULL)"
                )
            }
        }

        /**
         * Voice recordings attached to notes, and a reminder time per note. The
         * per-note reminder lived only in test builds; [MIGRATION_6_7] replaces it.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE notes ADD COLUMN reminderAt INTEGER")
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS recordings (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "uuid TEXT NOT NULL, " +
                        "noteId INTEGER NOT NULL, " +
                        "fileName TEXT NOT NULL, " +
                        "durationMs INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL)"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_noteId ON recordings (noteId)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_recordings_uuid ON recordings (uuid)")
            }
        }

        /**
         * Reminders stand on their own, in their own table. A reminder that was
         * set on a note becomes a reminder with the note's title as its text, and
         * the note loses its `reminderAt` column (the table is rebuilt, because
         * older phones cannot drop a column).
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS reminders (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "uuid TEXT NOT NULL, " +
                        "text TEXT NOT NULL, " +
                        "remindAt INTEGER NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "lastModified INTEGER NOT NULL, " +
                        "isNotified INTEGER NOT NULL, " +
                        "needsBackup INTEGER NOT NULL)"
                )
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reminders_uuid ON reminders (uuid)")
                val now = System.currentTimeMillis()
                database.execSQL(
                    "INSERT INTO reminders (uuid, text, remindAt, createdAt, lastModified, isNotified, needsBackup) " +
                        "SELECT lower(hex(randomblob(16))), " +
                        "CASE WHEN trim(title) = '' THEN 'Reminder' ELSE title END, " +
                        "reminderAt, ?, ?, 0, 1 FROM notes WHERE reminderAt IS NOT NULL",
                    arrayOf<Any>(now, now),
                )

                val noteColumns = "id, title, content, plainContent, lastModified, createdAt, sortOrder, " +
                    "isFavorite, lastOpenedAt, uuid, needsBackup"
                database.execSQL(
                    "CREATE TABLE notes_new (" +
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
                database.execSQL("INSERT INTO notes_new ($noteColumns) SELECT $noteColumns FROM notes")
                database.execSQL("DROP TABLE notes")
                database.execSQL("ALTER TABLE notes_new RENAME TO notes")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notes_uuid ON notes (uuid)")
            }
        }

        /** Recordings join the Drive backup: each one remembers whether it was uploaded. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE recordings ADD COLUMN needsBackup INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * The text of a transcribed recording. The same table as the branch that
         * gets transcripts through Chrome made in its version 9, so a phone that
         * ran either branch can run the other.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS transcripts (recordingId INTEGER NOT NULL PRIMARY KEY, " +
                        "text TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                )
            }
        }

        /** One very short sentence about a recording. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS recording_summaries (recordingId INTEGER NOT NULL PRIMARY KEY, " +
                        "text TEXT NOT NULL, createdAt INTEGER NOT NULL)"
                )
            }
        }

        /** How each recording is shown inside a note's text; every one starts small. */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE recordings ADD COLUMN inlineState INTEGER NOT NULL DEFAULT 0")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
            MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
        )
    }
}
