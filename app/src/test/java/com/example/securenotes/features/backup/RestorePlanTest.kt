package com.example.securenotes.features.backup

import com.example.securenotes.features.backup.data.dto.BackupNoteCodec
import com.example.securenotes.features.backup.domain.model.BackupNote
import com.example.securenotes.features.backup.domain.model.RestorePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlanTest {

    @Test
    fun backupOnlyNote_isInserted_andLocalOnlyNote_isKept() {
        val plan = RestorePlan.of(local = listOf(note("a")), backup = listOf(note("b")), deletedLocally = emptySet())
        assertEquals(listOf(note("b")), plan.toInsert)
        assertEquals(emptyList<BackupNote>(), plan.toUpdate)
    }

    @Test
    fun newerCopyWins() {
        val plan = RestorePlan.of(
            local = listOf(note("old-here", modified = 1), note("new-here", modified = 9)),
            backup = listOf(note("old-here", modified = 5), note("new-here", modified = 5)),
            deletedLocally = emptySet(),
        )
        assertEquals(listOf("old-here"), plan.toUpdate.map { it.uuid })
        assertEquals(1, plan.keptLocal)
    }

    @Test
    fun noteDeletedOnThePhone_isNotBroughtBack() {
        val plan = RestorePlan.of(local = emptyList(), backup = listOf(note("gone")), deletedLocally = setOf("gone"))
        assertEquals(0, plan.changesCount)
    }

    @Test
    fun codec_roundTrip_keepsEveryField() {
        val original = note("x", modified = 42).copy(
            title = "שלום \"quoted\"",
            content = """{"text":"Groceries\n- milk","spans":[{"type":"h1","start":0,"end":10},""" +
                """{"type":"color","start":12,"end":16,"argb":-11415706}],"version":1}""",
            plainContent = "Groceries\n- milk",
            isFavorite = true,
            sortOrder = 3,
            lastOpenedAt = 7,
        )
        assertEquals(original, BackupNoteCodec.decode(BackupNoteCodec.encode(original)))
    }

    @Test
    fun codec_writesContentAsNestedObject_notAnEscapedString() {
        val file = BackupNoteCodec.encode(note("x").copy(content = """{"text":"hi","spans":[]}""")).decodeToString()
        assertTrue(file, Regex(""""content":\s*\{""").containsMatchIn(file))
        assertFalse("plain text is not stored twice", file.contains("plainContent"))
    }

    @Test
    fun codec_keepsSpanTypesThisVersionDoesNotKnow() {
        val content = """{"text":"hi","spans":[{"type":"highlight","start":0,"end":2}]}"""
        assertEquals(content, BackupNoteCodec.decode(BackupNoteCodec.encode(note("x").copy(content = content))).content)
    }

    @Test
    fun codec_wrapsPlainTextOfOldNotes() {
        val restored = BackupNoteCodec.decode(BackupNoteCodec.encode(note("x").copy(content = "just text")))
        assertEquals("""{"text":"just text"}""", restored.content)
        assertEquals("just text", restored.plainContent)
    }

    @Test
    fun codec_ignoresFieldsAddedByNewerVersions() {
        val json = """{"formatVersion":2,"uuid":"u","title":"t","content":{"text":"c"},
            "lastModified":1,"createdAt":1,"somethingNew":true}"""
        assertEquals("u", BackupNoteCodec.decode(json.toByteArray()).uuid)
    }

    private fun note(uuid: String, modified: Long = 1) = BackupNote(
        uuid = uuid, title = uuid, content = uuid, plainContent = uuid,
        lastModified = modified, createdAt = 0, isFavorite = false, sortOrder = 0, lastOpenedAt = 0,
    )
}
