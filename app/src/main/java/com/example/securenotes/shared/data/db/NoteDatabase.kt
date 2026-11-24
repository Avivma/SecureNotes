package com.example.securenotes.shared.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

@Database(entities = [NoteEntity::class, DeletedNoteEntity::class], version = 5, exportSchema = false)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun backupDao(): BackupDao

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
    }
}
