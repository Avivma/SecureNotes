package com.example.securenotes.features.transcript.data

import com.example.securenotes.features.transcript.domain.RecordingTextRepository
import com.example.securenotes.features.transcript.domain.RecordingTexts
import com.example.securenotes.shared.data.db.RecordingSummaryEntity
import com.example.securenotes.shared.data.db.TranscriptDao
import com.example.securenotes.shared.data.db.TranscriptEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class RoomRecordingTextRepository @Inject constructor(
    private val dao: TranscriptDao,
) : RecordingTextRepository {

    override fun observeAll(): Flow<Map<Int, RecordingTexts>> =
        combine(dao.observeAll(), dao.observeAllSummaries()) { transcripts, summaries ->
            val transcriptById = transcripts.associate { it.recordingId to it.text }
            val summaryById = summaries.associate { it.recordingId to it.text }
            (transcriptById.keys + summaryById.keys).associateWith {
                RecordingTexts(transcript = transcriptById[it], summary = summaryById[it])
            }
        }

    override suspend fun transcriptOf(recordingId: Int): String? = dao.get(recordingId)?.text

    override suspend fun saveTranscript(recordingId: Int, text: String) = dao.save(TranscriptEntity(recordingId, text))

    override suspend fun saveSummary(recordingId: Int, text: String) =
        dao.saveSummary(RecordingSummaryEntity(recordingId, text))
}
