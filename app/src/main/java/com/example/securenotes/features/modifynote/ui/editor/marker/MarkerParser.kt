package com.example.securenotes.features.modifynote.ui.editor.marker

import com.example.securenotes.features.modifynote.ui.editor.span.TextLines

/**
 * A list marker found at the start of a line. The marker characters are part of
 * the text; [MarkerRenderer] hides them and draws a bullet or number instead.
 * [markerEnd] is the position right after the marker's trailing space.
 */
sealed class MarkerRegion {
    abstract val lineStart: Int
    abstract val markerEnd: Int

    /** `- ` */
    data class BulletLine(override val lineStart: Int, override val markerEnd: Int) : MarkerRegion()

    /** `N. ` */
    data class OrderedLine(
        override val lineStart: Int,
        override val markerEnd: Int,
        val number: Int,
    ) : MarkerRegion()
}

/**
 * Finds list markers. A marker only counts when it is complete, including its
 * trailing space: `- item` is a bullet, `-item` is plain text.
 */
object MarkerParser {

    const val BULLET_MARKER = "- "

    fun orderedMarker(number: Int): String = "$number. "

    /** Every list marker in [text], in order. */
    fun parse(text: CharSequence): List<MarkerRegion> {
        val regions = mutableListOf<MarkerRegion>()
        var lineStart = 0
        while (lineStart < text.length) {
            lineMarkerAt(text, lineStart)?.let(regions::add)
            lineStart = TextLines.lineContentEnd(text, lineStart) + 1
        }
        return regions
    }

    /** The marker at the start of the line beginning at [lineStart], if any. */
    fun lineMarkerAt(text: CharSequence, lineStart: Int): MarkerRegion? {
        val lineEnd = TextLines.lineContentEnd(text, lineStart)
        if (text.startsWithAt(lineStart, lineEnd, BULLET_MARKER)) {
            return MarkerRegion.BulletLine(lineStart, lineStart + BULLET_MARKER.length)
        }
        var digitsEnd = lineStart
        while (digitsEnd < lineEnd && text[digitsEnd].isDigit()) digitsEnd++
        if (digitsEnd == lineStart || !text.startsWithAt(digitsEnd, lineEnd, ". ")) return null
        val number = text.subSequence(lineStart, digitsEnd).toString().toIntOrNull() ?: return null
        return MarkerRegion.OrderedLine(lineStart, digitsEnd + 2, number)
    }

    private fun CharSequence.startsWithAt(index: Int, limit: Int, prefix: String): Boolean =
        index + prefix.length <= limit && prefix.indices.all { this[index + it] == prefix[it] }
}
