package com.example.securenotes.shared.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * The text of a voice recording. Kept apart from the recording itself, which
 * never changes after it was made.
 */
@Entity(tableName = TranscriptEntity.TABLE_NAME)
data class TranscriptEntity(
    /** The `recordings.id` it belongs to. */
    @PrimaryKey
    val recordingId: Int,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val TABLE_NAME = "transcripts"
    }
}

/** One very short sentence about a voice recording. */
@Entity(tableName = RecordingSummaryEntity.TABLE_NAME)
data class RecordingSummaryEntity(
    /** The `recordings.id` it belongs to. */
    @PrimaryKey
    val recordingId: Int,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val TABLE_NAME = "recording_summaries"
    }
}

@Dao
interface TranscriptDao {

    @Query("SELECT * FROM transcripts")
    fun observeAll(): Flow<List<TranscriptEntity>>

    @Query("SELECT * FROM transcripts WHERE recordingId = :recordingId")
    suspend fun get(recordingId: Int): TranscriptEntity?

    /** A new transcript of the same recording replaces the old one. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(transcript: TranscriptEntity)

    @Query("SELECT * FROM recording_summaries")
    fun observeAllSummaries(): Flow<List<RecordingSummaryEntity>>

    /** A new summary of the same recording replaces the old one. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSummary(summary: RecordingSummaryEntity)
}
