package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {

    /** Newest first, like the two below. */
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC")
    fun observeForNote(noteId: Int): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE noteId = :noteId ORDER BY createdAt DESC, id DESC")
    suspend fun getForNote(noteId: Int): List<RecordingEntity>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun get(id: Int): RecordingEntity?

    @Insert
    suspend fun insert(recording: RecordingEntity): Long

    /** Only how it is shown: the recording does not need to be backed up again. */
    @Query("UPDATE recordings SET inlineState = :inlineState WHERE id = :id")
    suspend fun setInlineState(id: Int, inlineState: Int)

    /** Deletes the recording and leaves a tombstone so the next Drive backup deletes it there too. */
    @Transaction
    suspend fun delete(id: Int): Int {
        val recording = get(id) ?: return 0
        insertDeleted(listOf(DeletedNoteEntity(recording.uuid)))
        deleteTranscript(id)
        deleteSummary(id)
        return deleteRow(id)
    }

    /** Deletes every recording of the note, leaving a tombstone for each. */
    @Transaction
    suspend fun deleteForNote(noteId: Int): Int {
        insertDeleted(getForNote(noteId).map { DeletedNoteEntity(it.uuid) })
        deleteTranscriptsOfNote(noteId)
        deleteSummariesOfNote(noteId)
        return deleteRowsForNote(noteId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeleted(deleted: List<DeletedNoteEntity>)

    @Query("DELETE FROM transcripts WHERE recordingId = :recordingId")
    suspend fun deleteTranscript(recordingId: Int)

    @Query("DELETE FROM transcripts WHERE recordingId IN (SELECT id FROM recordings WHERE noteId = :noteId)")
    suspend fun deleteTranscriptsOfNote(noteId: Int)

    @Query("DELETE FROM recording_summaries WHERE recordingId = :recordingId")
    suspend fun deleteSummary(recordingId: Int)

    @Query("DELETE FROM recording_summaries WHERE recordingId IN (SELECT id FROM recordings WHERE noteId = :noteId)")
    suspend fun deleteSummariesOfNote(noteId: Int)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteRow(id: Int): Int

    @Query("DELETE FROM recordings WHERE noteId = :noteId")
    suspend fun deleteRowsForNote(noteId: Int): Int
}
