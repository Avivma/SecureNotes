package com.example.securenotes.shared.data.richtext

/**
 * A voice recording placed inside a note's text.
 *
 * It is a line of its own holding a short token, `⟦rec:<uuid>⟧`. The token is
 * ordinary text, so saving, undo, backup and restore carry it like any other
 * text; the editor hides it and draws the recording over the line. The uuid is
 * the recording's, which stays the same across backup and restore.
 */
object RecordingToken {

    const val OPEN = '⟦'
    const val CLOSE = '⟧'

    /** What stands for a recording in the plain text used for search and previews. */
    const val PLAIN_TEXT = "(recording)"

    private val TOKEN = Regex("$OPEN" + "rec:([0-9a-fA-F-]{36})" + "$CLOSE")

    /** A token in a text: `[start, end)` are its characters. */
    data class Found(val uuid: String, val start: Int, val end: Int)

    fun of(uuid: String): String = "$OPEN" + "rec:" + uuid + "$CLOSE"

    fun findAll(text: CharSequence): List<Found> {
        // Almost every text has none; do not run the pattern over it then.
        if (text.indexOf(OPEN) < 0) return emptyList()
        return TOKEN.findAll(text).map { Found(it.groupValues[1], it.range.first, it.range.last + 1) }.toList()
    }

    fun uuidsIn(text: CharSequence): Set<String> = findAll(text).mapTo(mutableSetOf()) { it.uuid }

    /** True if the line `[lineStart, lineContentEnd)` is a recording line. */
    fun isLine(text: CharSequence, lineStart: Int, lineContentEnd: Int): Boolean =
        lineContentEnd > lineStart &&
            text[lineStart] == OPEN &&
            TOKEN.matches(text.subSequence(lineStart, lineContentEnd))

    /** The text as shown outside the editor: each token becomes [PLAIN_TEXT]. */
    fun toPlain(text: String): String = if (text.indexOf(OPEN) < 0) text else TOKEN.replace(text, PLAIN_TEXT)

    /**
     * The text of a copied note, pointing at the copies of its recordings.
     * [newUuidByOld] says which copy each original got. Works on the stored
     * form of the content too, since a uuid has the same length as another.
     */
    fun withUuidsReplaced(text: String, newUuidByOld: Map<String, String>): String {
        if (text.indexOf(OPEN) < 0 || newUuidByOld.isEmpty()) return text
        return TOKEN.replace(text) { match -> newUuidByOld[match.groupValues[1]]?.let(::of) ?: match.value }
    }

    /**
     * What has to be removed from [text] to take [token] out together with its
     * line: the token and the line break after it, or the one before it when it
     * is the last line.
     */
    fun lineRangeOf(text: CharSequence, token: Found): IntRange = when {
        token.end < text.length && text[token.end] == '\n' -> token.start until token.end + 1
        token.start > 0 && text[token.start - 1] == '\n' -> token.start - 1 until token.end
        else -> token.start until token.end
    }

    /** [content] without the lines of the recording [uuid]; `null` if it has none. */
    fun removedFrom(content: RichContent, uuid: String): RichContent? {
        var result = content
        var found = false
        while (true) {
            val token = findAll(result.text).firstOrNull { it.uuid == uuid } ?: break
            found = true
            result = result.without(lineRangeOf(result.text, token))
        }
        return if (found) result else null
    }

    private fun RichContent.without(range: IntRange): RichContent {
        val removed = range.last + 1 - range.first
        fun moved(position: Int): Int = when {
            position <= range.first -> position
            position > range.last -> position - removed
            else -> range.first
        }
        return copy(
            text = text.removeRange(range),
            spans = spans.mapNotNull { span ->
                val start = moved(span.start)
                val end = moved(span.end)
                // A range that was only inside the removed part is gone.
                if (end <= start && span.end > span.start) null else span.movedTo(start, end)
            },
        )
    }

    private fun SpanData.movedTo(start: Int, end: Int): SpanData = when (this) {
        is SpanData.Bold -> copy(start = start, end = end)
        is SpanData.Italic -> copy(start = start, end = end)
        is SpanData.Underline -> copy(start = start, end = end)
        is SpanData.Strike -> copy(start = start, end = end)
        is SpanData.Color -> copy(start = start, end = end)
        is SpanData.H1 -> copy(start = start, end = end)
        is SpanData.H2 -> copy(start = start, end = end)
        is SpanData.Bullet -> copy(start = start, end = end)
        is SpanData.Ordered -> copy(start = start, end = end)
    }
}
