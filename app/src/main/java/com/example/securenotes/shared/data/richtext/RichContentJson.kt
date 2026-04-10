package com.example.securenotes.shared.data.richtext

import kotlinx.serialization.json.Json

/**
 * Configured [Json] instance for [RichContent] serialization. Tolerates unknown
 * keys so future span types don't crash old builds reading newer notes.
 */
object RichContentJson {
    val json: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    /**
     * Encode a [RichContent] to its persistent JSON form.
     */
    fun encode(content: RichContent): String = json.encodeToString(RichContent.serializer(), content)

    /**
     * Try to decode a JSON string into [RichContent]. If parsing fails (e.g. a
     * legacy plain-text note from before the rich-text migration), wrap the raw
     * string as a `RichContent` with no spans.
     *
     * This is the lazy backfill: legacy notes load correctly and the next save
     * rewrites them as proper JSON.
     */
    fun decodeOrWrapPlain(raw: String): RichContent {
        if (raw.isEmpty()) return RichContent(text = "")
        return try {
            json.decodeFromString(RichContent.serializer(), raw)
        } catch (_: Throwable) {
            RichContent(text = raw)
        }
    }
}
