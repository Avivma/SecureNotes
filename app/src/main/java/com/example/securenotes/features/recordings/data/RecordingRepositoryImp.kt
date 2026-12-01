package com.example.securenotes.features.recordings.data

import com.example.securenotes.core.utils.L
import com.example.securenotes.features.recordings.domain.InlineState
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.domain.RecordingRepository
import com.example.securenotes.shared.data.db.RecordingDao
import com.example.securenotes.shared.data.db.RecordingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Sound files live in the folder `recordings` of the app's private storage, which
 * other apps cannot read; the `recordings` table says which note each belongs to.
 */
class RecordingRepositoryImp @Inject constructor(
    private val files: RecordingFiles,
    private val dao: RecordingDao,
) : RecordingRepository {

    override fun observeRecordings(noteId: Int): Flow<List<Recording>> =
        dao.observeForNote(noteId).map { recordings -> recordings.map { it.toDomain() } }

    override fun observeAllRecordings(): Flow<List<Recording>> =
        dao.observeAll().map { recordings -> recordings.map { it.toDomain() } }

    override fun newFile(): File = files.newFile()

    override suspend fun add(noteId: Int, file: File, durationMs: Long): String {
        val recording = RecordingEntity(noteId = noteId, fileName = file.name, durationMs = durationMs)
        dao.insert(recording)
        return recording.uuid
    }

    override suspend fun get(recordingId: Int): Recording? = dao.get(recordingId)?.toDomain()

    override suspend fun setInlineState(recordingId: Int, state: InlineState) =
        dao.setInlineState(recordingId, state.toInt())

    override fun discard(file: File) {
        file.delete()
    }

    override suspend fun delete(recordingId: Int) {
        val recording = dao.get(recordingId) ?: return
        dao.delete(recordingId)
        fileOf(recording).delete()
    }

    override suspend fun deleteAllOf(noteId: Int) {
        val recordings = dao.getForNote(noteId)
        dao.deleteForNote(noteId)
        recordings.forEach { fileOf(it).delete() }
    }

    override suspend fun copyAll(fromNoteId: Int, toNoteId: Int): Map<String, String> {
        val copyUuidByOriginal = mutableMapOf<String, String>()
        dao.getForNote(fromNoteId).forEach { original ->
            val copy = newFile()
            try {
                fileOf(original).copyTo(copy)
                val copied = RecordingEntity(
                    noteId = toNoteId,
                    fileName = copy.name,
                    durationMs = original.durationMs,
                    createdAt = original.createdAt,
                    inlineState = original.inlineState,
                )
                dao.insert(copied)
                copyUuidByOriginal[original.uuid] = copied.uuid
            } catch (e: IOException) {
                // One recording that cannot be copied does not stop the others.
                L.e("$TAG - could not copy recording ${original.id}: ${e.message}")
                copy.delete()
            }
        }
        return copyUuidByOriginal
    }

    private fun fileOf(recording: RecordingEntity) = files.fileNamed(recording.fileName)

    private fun RecordingEntity.toDomain() = Recording(id, noteId, fileOf(this), durationMs, createdAt, uuid, InlineState.fromInt(inlineState))

    private companion object {
        const val TAG = "RecordingRepositoryImp"
    }
}
