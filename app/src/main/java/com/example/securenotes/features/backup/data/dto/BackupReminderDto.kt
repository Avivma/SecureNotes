package com.example.securenotes.features.backup.data.dto

import com.example.securenotes.features.backup.domain.model.BackupReminder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The content of one reminder file in Drive. [type] is what tells it apart
 * from a note's file, which has no such field.
 */
@Serializable
internal data class BackupReminderDto(
    val formatVersion: Int = FORMAT_VERSION,
    val type: String = TYPE,
    val uuid: String,
    val text: String,
    val remindAt: Long,
    val createdAt: Long,
    val lastModified: Long,
) {
    companion object {
        const val FORMAT_VERSION = 1
        const val TYPE = "reminder"
    }
}

/** [BackupReminder] ↔ the bytes stored in Drive. */
object BackupReminderCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encode(reminder: BackupReminder): ByteArray {
        val dto = BackupReminderDto(
            uuid = reminder.uuid,
            text = reminder.text,
            remindAt = reminder.remindAt,
            createdAt = reminder.createdAt,
            lastModified = reminder.lastModified,
        )
        return json.encodeToString(BackupReminderDto.serializer(), dto).toByteArray(Charsets.UTF_8)
    }

    /** True if the file holds a reminder and not a note. `false` also for a file that is not JSON at all. */
    fun isReminder(bytes: ByteArray): Boolean {
        val parsed = runCatching { json.parseToJsonElement(bytes.toString(Charsets.UTF_8)) }.getOrNull()
        val type = ((parsed as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull
        return type == BackupReminderDto.TYPE
    }

    /** Throws [kotlinx.serialization.SerializationException] or [IllegalArgumentException] for a corrupt file. */
    fun decode(bytes: ByteArray): BackupReminder {
        val dto = json.decodeFromString(BackupReminderDto.serializer(), bytes.toString(Charsets.UTF_8))
        require(dto.uuid.isNotBlank()) { "Backup file has no uuid" }
        return BackupReminder(dto.uuid, dto.text, dto.remindAt, dto.createdAt, dto.lastModified)
    }
}
