package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.domain.model.RecordingRestorePlan
import com.example.securenotes.features.backup.domain.model.RemoteRecording
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingRestorePlanTest {

    @Test
    fun onlyMissingRecordings_whoseNoteIsHere_areDownloaded() {
        val plan = RecordingRestorePlan.of(
            backup = listOf(
                recording("here", note = "n1"),
                recording("deleted", note = "n1"),
                recording("wanted", note = "n1"),
                recording("orphan", note = "gone"),
            ),
            onPhone = setOf("here"),
            deletedLocally = setOf("deleted"),
            noteUuidsOnPhone = setOf("n1"),
        )

        assertEquals(listOf("wanted"), plan.toDownload.map { it.uuid })
        assertEquals(1, plan.skipped)
    }

    @Test
    fun theSameRecordingTwiceInDrive_isDownloadedOnce() {
        val plan = RecordingRestorePlan.of(
            backup = listOf(recording("twice", note = "n"), recording("twice", note = "n")),
            onPhone = emptySet(),
            deletedLocally = emptySet(),
            noteUuidsOnPhone = setOf("n"),
        )

        assertEquals(1, plan.toDownload.size)
    }

    @Test
    fun emptyBackup_meansNothingToDo() {
        val plan = RecordingRestorePlan.of(emptyList(), setOf("a"), emptySet(), setOf("n"))

        assertEquals(0, plan.toDownload.size)
        assertEquals(0, plan.skipped)
    }

    private fun recording(uuid: String, note: String) =
        RemoteRecording(uuid, noteUuid = note, durationMs = 1, createdAt = 1, sizeBytes = 1)
}
