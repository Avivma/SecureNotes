package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.securenotes.shared.utils.SPKeys.NOTE_TABLE_NAME
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY isFavorite DESC, sortOrder ASC")
    fun getNotesStream(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM $NOTE_TABLE_NAME ORDER BY isFavorite DESC, sortOrder ASC")
    suspend fun getNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE lastOpenedAt > 0 ORDER BY lastOpenedAt DESC LIMIT 5")
    fun getRecentNotesStream(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM $NOTE_TABLE_NAME WHERE id = :noteId")
    suspend fun getNote(noteId: Int): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Query(
        """
        UPDATE notes
        SET title = :title,
            content = :content,
            plainContent = :plainContent,
            lastModified = :lastModified,
            needsBackup = 1
        WHERE id = :id
        """
    )
    suspend fun updateNote(id: Int, title: String, content: String, plainContent: String, lastModified: Long): Int

    @Query("UPDATE notes SET title = :title, lastModified = :lastModified, needsBackup = 1 WHERE id = :id")
    suspend fun updateTitle(id: Int, title: String, lastModified: Long): Int

    /**
     * Inserts a copy of the note right beneath it, in the same section
     * (favorites or others). The section is renumbered so the order is exact
     * even where two notes shared a sort order. Returns the copy's id, or
     * `null` if the note no longer exists.
     */
    @Transaction
    suspend fun duplicateNote(noteId: Int, title: String, now: Long): Long? {
        val original = getNote(noteId) ?: return null
        val copyId = insertNote(
            NoteEntity(
                title = title,
                content = original.content,
                plainContent = original.plainContent,
                lastModified = now,
                createdAt = now,
                isFavorite = original.isFavorite,
            )
        )
        val section = getNotesByFavoriteStatus(original.isFavorite).map { it.id }.filter { it != copyId.toInt() }
        val ordered = section.toMutableList().apply { add(indexOf(noteId) + 1, copyId.toInt()) }
        ordered.forEachIndexed { index, id -> updateSortOrder(id, index) }
        return copyId
    }

    /** Deletes the note and leaves a tombstone so the next Drive backup deletes it there too. */
    @Transaction
    suspend fun deleteNote(noteId: Int): Int {
        val uuid = getUuid(noteId) ?: return 0
        insertDeletedNote(DeletedNoteEntity(uuid))
        return deleteNoteRow(noteId)
    }

    @Query("SELECT uuid FROM notes WHERE id = :noteId")
    suspend fun getUuid(noteId: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedNote(deleted: DeletedNoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteRow(noteId: Int): Int

    @Query("UPDATE $NOTE_TABLE_NAME SET sortOrder = :sortOrder, needsBackup = 1 WHERE id = :id AND sortOrder != :sortOrder")
    suspend fun updateSortOrder(id: Int, sortOrder: Int)

    @Query("UPDATE $NOTE_TABLE_NAME SET isFavorite = :isFavorite, sortOrder = :sortOrder, needsBackup = 1 WHERE id = :id")
    suspend fun updateIsFavoriteAndSortOrder(id: Int, isFavorite: Boolean, sortOrder: Int)

    @Query("UPDATE $NOTE_TABLE_NAME SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun updateLastOpenedAt(id: Int, timestamp: Long)

    @Query("SELECT * FROM $NOTE_TABLE_NAME WHERE isFavorite = :isFavorite ORDER BY sortOrder ASC")
    suspend fun getNotesByFavoriteStatus(isFavorite: Boolean): List<NoteEntity>

    @Query("UPDATE $NOTE_TABLE_NAME SET sortOrder = sortOrder + 1, needsBackup = 1 WHERE isFavorite = :isFavorite")
    suspend fun incrementSortOrders(isFavorite: Boolean)

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR plainContent LIKE '%' || :query || '%' ORDER BY lastModified DESC")
    suspend fun searchNotes(query: String): List<NoteEntity>
}
