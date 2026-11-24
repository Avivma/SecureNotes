package com.example.securenotes.features.backup.data.dto

import com.example.securenotes.features.backup.domain.model.BackupNote
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The content of one `.note` file in Drive. [formatVersion] lets a later app
 * version (for example with encryption) recognise older files.
 *
 * [content] is the note's rich content (`{"text": ..., "spans": [...]}`) as a
 * nested JSON object, not an escaped string, so the file is readable as is.
 * The plain text is not stored separately: it is `content.text`.
 */
@Serializable
internal data class BackupNoteDto(
    val formatVersion: Int = FORMAT_VERSION,
    val uuid: String,
    val title: String,
    val content: JsonObject,
    val lastModified: Long,
    val createdAt: Long,
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0,
    val lastOpenedAt: Long = 0L,
) {
    companion object {
        const val FORMAT_VERSION = 1
    }
}

/** [BackupNote] ↔ the bytes stored in Drive. */
object BackupNoteCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encode(note: BackupNote): ByteArray =
        json.encodeToString(BackupNoteDto.serializer(), note.toDto()).toByteArray(Charsets.UTF_8)

    /** Throws [kotlinx.serialization.SerializationException] or [IllegalArgumentException] for a corrupt file. */
    fun decode(bytes: ByteArray): BackupNote =
        json.decodeFromString(BackupNoteDto.serializer(), bytes.toString(Charsets.UTF_8)).toDomain()

    /**
     * The `notes.content` column as a JSON object, copied as is (not read into
     * the app's span classes) so span types this version doesn't know survive.
     * Notes saved before the rich editor hold plain text there; it is wrapped
     * as `{"text": ...}`, the shape the editor already loads.
     */
    private fun contentAsObject(column: String): JsonObject {
        val parsed = runCatching { json.parseToJsonElement(column) }.getOrNull()
        return if (parsed is JsonObject && parsed["text"] is JsonPrimitive) {
            parsed
        } else {
            JsonObject(mapOf(TEXT_KEY to JsonPrimitive(column)))
        }
    }

    private fun BackupNote.toDto() = BackupNoteDto(
        uuid = uuid,
        title = title,
        content = contentAsObject(content),
        lastModified = lastModified,
        createdAt = createdAt,
        isFavorite = isFavorite,
        sortOrder = sortOrder,
        lastOpenedAt = lastOpenedAt,
    )

    private fun BackupNoteDto.toDomain(): BackupNote {
        require(uuid.isNotBlank()) { "Backup file has no uuid" }
        val text = content[TEXT_KEY]?.jsonPrimitive?.contentOrNull
        requireNotNull(text) { "Backup file content has no text" }
        return BackupNote(
            uuid = uuid,
            title = title,
            content = Json.encodeToString(JsonElement.serializer(), content),
            plainContent = text,
            lastModified = lastModified,
            createdAt = createdAt,
            isFavorite = isFavorite,
            sortOrder = sortOrder,
            lastOpenedAt = lastOpenedAt,
        )
    }

    private const val TEXT_KEY = "text"
}
