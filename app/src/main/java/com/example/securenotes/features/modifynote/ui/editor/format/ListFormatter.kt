package com.example.securenotes.features.modifynote.ui.editor.format

import android.text.Editable
import com.example.securenotes.features.modifynote.ui.editor.direction.LineDirection
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerParser
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerRegion
import com.example.securenotes.features.modifynote.ui.editor.model.ListType
import com.example.securenotes.features.modifynote.ui.editor.span.TextLines
import com.example.securenotes.shared.data.richtext.RecordingToken

/**
 * Lists are text markers at line start (`- ` and `N. `), so every operation
 * here inserts, replaces or deletes characters. Lines are edited from the last
 * one up, so earlier offsets stay valid while later lines change length.
 */
internal object ListFormatter {

    fun typeAt(text: CharSequence, position: Int): ListType? =
        when (MarkerParser.lineMarkerAt(text, TextLines.lineStart(text, position))) {
            is MarkerRegion.BulletLine -> ListType.BULLET
            is MarkerRegion.OrderedLine -> ListType.ORDERED
            null -> null
        }

    /**
     * If every touched line is already a [type] list item, removes the markers.
     * Otherwise makes every touched line a [type] item, replacing the other list
     * kind where present. Numbering continues from an ordered line just above.
     */
    fun toggle(text: Editable, start: Int, end: Int, type: ListType) {
        // A recording placed in the text is not a list item.
        val lines = TextLines.paragraphsIn(text, start, end)
            .filterNot { RecordingToken.isLine(text, it.start, it.contentEnd) }
        if (lines.isEmpty()) return
        if (lines.all { typeAt(text, it.start) == type }) {
            lines.asReversed().forEach { removeMarker(text, it.start) }
            return
        }
        val firstNumber = numberAfterLineAbove(text, lines.first().start)
        lines.indices.reversed().forEach { index ->
            val marker = when (type) {
                ListType.BULLET -> MarkerParser.BULLET_MARKER
                ListType.ORDERED -> MarkerParser.orderedMarker(firstNumber + index)
            }
            replaceMarker(text, lines[index].start, marker)
        }
    }

    /**
     * Enter was pressed, inserting `\n` at [newlinePos]. If the line above is a
     * list item, continues the list on the new line; if that item was empty,
     * ends the list instead. Returns where the caret should go, or `null` when
     * the line above is not a list item.
     */
    fun onNewline(text: Editable, newlinePos: Int): Int? {
        val lineStart = TextLines.lineStart(text, newlinePos)
        val marker = MarkerParser.lineMarkerAt(text, lineStart) ?: return null
        if (LineDirection.isBlank(text, marker.markerEnd, newlinePos)) {
            text.delete(lineStart, newlinePos + 1)
            return lineStart
        }
        val nextMarker = when (marker) {
            is MarkerRegion.BulletLine -> MarkerParser.BULLET_MARKER
            is MarkerRegion.OrderedLine -> MarkerParser.orderedMarker(marker.number + 1)
        }
        text.insert(newlinePos + 1, nextMarker)
        return newlinePos + 1 + nextMarker.length
    }

    private fun removeMarker(text: Editable, lineStart: Int) {
        MarkerParser.lineMarkerAt(text, lineStart)?.let { text.delete(lineStart, it.markerEnd) }
    }

    private fun replaceMarker(text: Editable, lineStart: Int, marker: String) {
        val existingEnd = MarkerParser.lineMarkerAt(text, lineStart)?.markerEnd ?: lineStart
        text.replace(lineStart, existingEnd, marker)
    }

    private fun numberAfterLineAbove(text: CharSequence, lineStart: Int): Int {
        if (lineStart == 0) return 1
        val above = MarkerParser.lineMarkerAt(text, TextLines.lineStart(text, lineStart - 1))
        return ((above as? MarkerRegion.OrderedLine)?.number ?: 0) + 1
    }
}
