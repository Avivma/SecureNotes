package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY remindAt ASC, id ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Int): ReminderEntity?

    /** Reminders whose notification was not shown yet. */
    @Query("SELECT * FROM reminders WHERE isNotified = 0")
    suspend fun getNotNotified(): List<ReminderEntity>

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    /** A changed reminder is due again, so its "already shown" mark is cleared when the time changed. */
    @Query(
        """
        UPDATE reminders
        SET text = :text,
            isNotified = CASE WHEN remindAt = :remindAt THEN isNotified ELSE 0 END,
            remindAt = :remindAt,
            lastModified = :lastModified,
            needsBackup = 1
        WHERE id = :id
        """
    )
    suspend fun update(id: Int, text: String, remindAt: Long, lastModified: Long): Int

    /** Not a change for the backup: whether the phone already showed it is this phone's business. */
    @Query("UPDATE reminders SET isNotified = 1 WHERE id = :id")
    suspend fun markNotified(id: Int)

    /** Deletes the reminder and leaves a tombstone so the next Drive backup deletes it there too. */
    @Transaction
    suspend fun delete(id: Int): Int {
        val uuid = getUuid(id) ?: return 0
        insertDeleted(DeletedNoteEntity(uuid))
        return deleteRow(id)
    }

    @Query("SELECT uuid FROM reminders WHERE id = :id")
    suspend fun getUuid(id: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeleted(deleted: DeletedNoteEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteRow(id: Int): Int
}
