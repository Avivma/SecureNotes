package com.example.securenotes.shared.data.richtext

import kotlinx.serialization.Serializable

/**
 * Serialized representation of a note's rich content. Stored as JSON in the
 * `notes.content` column. The plain [text] is mirrored into the
 * `notes.plainContent` column at save time so search can query it directly
 * without parsing JSON.
 *
 * Span offsets are character indices into [text]. Spans are metadata; they
 * never insert or shift characters, so offsets are 1:1 with the displayed
 * text in the editor.
 */
@Serializable
data class RichContent(
    val text: String,
    val spans: List<SpanData> = emptyList(),
    val version: Int = 1,
)
