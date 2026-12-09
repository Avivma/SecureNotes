package com.example.securenotes.features.modifynote.ui.editor.recording

import android.graphics.Paint
import android.text.Editable
import android.text.Spanned
import android.text.style.LineHeightSpan
import android.view.View
import com.example.securenotes.features.modifynote.ui.editor.fold.NoCaretSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerDerivedSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideColorSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideSizeSpan
import com.example.securenotes.shared.data.richtext.RecordingToken

/**
 * Marks a recording line and makes it [heightPx] tall: the room in which
 * [RecordingOverlayLayout] puts the recording's item. The line's own characters
 * (the token) are hidden by the same spans that hide list markers. It is put
 * again after every change of the text, like the list spans, so it is a
 * [MarkerDerivedSpan].
 */
class RecordingLineSpan internal constructor(
    val uuid: String,
    val heightPx: Int,
) : LineHeightSpan, MarkerDerivedSpan {

    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        fm: Paint.FontMetricsInt,
    ) {
        fm.top = -heightPx
        fm.ascent = -heightPx
        fm.descent = 0
        fm.bottom = 0
    }
}

/**
 * The recording lines of one editor: puts the spans on the token lines, each as
 * tall as its item turned out to be.
 */
class RecordingLines(view: View) {

    /** How tall each recording's line is, by uuid, once its item was measured. */
    private val heights = mutableMapOf<String, Int>()

    /** Until an item was measured: about the height of a closed item. */
    private val heightBeforeMeasuring = (HEIGHT_BEFORE_MEASURING_DP * view.resources.displayMetrics.density).toInt()

    /** Returns `true` if the height changed, so the spans have to be put again with [render]. */
    fun setHeight(uuid: String, heightPx: Int): Boolean = heights.put(uuid, heightPx) != heightPx

    /** Puts the spans on every recording line. Spans from an earlier call must have been stripped. */
    fun render(text: Editable, hidden: List<IntRange> = emptyList()) {
        for (token in RecordingToken.findAll(text)) {
            // Inside a closed fold: no room is kept and no item is shown.
            if (hidden.any { token.start in it }) continue
            val aloneOnItsLine = (token.start == 0 || text[token.start - 1] == '\n') &&
                (token.end == text.length || text[token.end] == '\n')
            if (!aloneOnItsLine) continue
            val flag = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            val height = heights[token.uuid] ?: heightBeforeMeasuring
            // The line span first: the size span after it makes Android lay the line out again.
            text.setSpan(RecordingLineSpan(token.uuid, height), token.start, token.end, flag)
            text.setSpan(NoCaretSpan(), token.start, token.end, flag)
            text.setSpan(MarkerHideSizeSpan(), token.start, token.end, flag)
            text.setSpan(MarkerHideColorSpan(), token.start, token.end, flag)
        }
    }

    private companion object {
        const val HEIGHT_BEFORE_MEASURING_DP = 116
    }
}
