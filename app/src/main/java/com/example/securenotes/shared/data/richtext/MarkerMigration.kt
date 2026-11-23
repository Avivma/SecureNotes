package com.example.securenotes.shared.data.richtext

/**
 * Converts legacy span-based Bullet and Ordered entries in a [RichContent]
 * into text-embedded markers (`- `, `N. `). The returned [RichContent] has
 * the marker characters inserted into the text and the legacy SpanData
 * entries removed; remaining overlay spans have their offsets adjusted.
 *
 * Bold and Underline are overlay-based and do NOT need migration.
 */
object MarkerMigration {

    fun migrate(content: RichContent): RichContent {
        val legacyBullet = content.spans.filterIsInstance<SpanData.Bullet>()
        val legacyOrdered = content.spans.filterIsInstance<SpanData.Ordered>()

        if (legacyBullet.isEmpty() && legacyOrdered.isEmpty()) {
            return content // nothing to migrate
        }

        data class Insertion(val pos: Int, val text: String)

        val insertions = mutableListOf<Insertion>()
        val text = content.text

        for (span in legacyBullet) {
            val lineStart = findLineStart(text, span.start)
            if (!text.substring(lineStart).startsWith("- ")) {
                insertions.add(Insertion(lineStart, "- "))
            }
        }
        for (span in legacyOrdered) {
            val lineStart = findLineStart(text, span.start)
            insertions.add(Insertion(lineStart, "${span.number}. "))
        }

        val sorted = insertions.sortedByDescending { it.pos }

        val sb = StringBuilder(text)
        val shifts = mutableListOf<Pair<Int, Int>>()
        for (ins in sorted) {
            val pos = ins.pos.coerceIn(0, sb.length)
            sb.insert(pos, ins.text)
            shifts.add(pos to ins.text.length)
        }

        val remainingSpans = content.spans.filter { span ->
            span !is SpanData.Bullet && span !is SpanData.Ordered
        }.map { span ->
            adjustSpan(span, shifts)
        }

        return RichContent(
            text = sb.toString(),
            spans = remainingSpans,
            version = content.version,
        )
    }

    private fun adjustSpan(span: SpanData, shifts: List<Pair<Int, Int>>): SpanData {
        var newStart = span.start
        var newEnd = span.end
        for ((pos, amount) in shifts.reversed()) {
            if (pos <= newStart) newStart += amount
            if (pos <= newEnd) newEnd += amount
        }
        return when (span) {
            is SpanData.Bold -> span.copy(start = newStart, end = newEnd)
            is SpanData.Italic -> span.copy(start = newStart, end = newEnd)
            is SpanData.Underline -> span.copy(start = newStart, end = newEnd)
            is SpanData.Strike -> span.copy(start = newStart, end = newEnd)
            is SpanData.Color -> span.copy(start = newStart, end = newEnd)
            is SpanData.H1 -> span.copy(start = newStart, end = newEnd)
            is SpanData.H2 -> span.copy(start = newStart, end = newEnd)
            is SpanData.Bullet -> span.copy(start = newStart, end = newEnd)
            is SpanData.Ordered -> span.copy(start = newStart, end = newEnd)
        }
    }

    private fun findLineStart(text: String, position: Int): Int {
        var i = position.coerceIn(0, text.length)
        while (i > 0 && text[i - 1] != '\n') i--
        return i
    }
}
