package com.example.securenotes.features.modifynote.ui.editor.recording

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Editable
import android.text.Spanned
import android.text.style.LineBackgroundSpan
import android.text.style.LineHeightSpan
import android.util.TypedValue
import android.view.View
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerDerivedSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideColorSpan
import com.example.securenotes.features.modifynote.ui.editor.marker.MarkerHideSizeSpan
import com.example.securenotes.shared.data.richtext.RecordingToken
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the editor shows for one recording placed in the text. */
data class InlineRecording(
    /** Epoch millis. */
    val createdAt: Long,
    val durationMs: Long,
    /** The AI's few words about it, if it has them. */
    val summary: String? = null,
    val isPlaying: Boolean = false,
    val playPositionMs: Long = 0L,
)

/**
 * Marks a recording line: makes the line as tall as the item and draws the item
 * across it. The line's own characters (the token) are hidden by the same spans
 * that hide list markers. It is put again after every change of the text, like
 * the list spans, so it is a [MarkerDerivedSpan].
 */
class RecordingLineSpan internal constructor(
    val uuid: String,
    private val lines: RecordingLines,
    private val heightPx: Int,
) : LineBackgroundSpan, LineHeightSpan, MarkerDerivedSpan {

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

    override fun drawBackground(
        canvas: Canvas,
        paint: Paint,
        left: Int,
        right: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        lineNumber: Int,
    ) = lines.draw(canvas, uuid, left.toFloat(), right.toFloat(), top.toFloat(), bottom.toFloat())
}

/**
 * The recording lines of one editor: knows the recordings to show, puts the
 * spans on the token lines, and draws the items.
 *
 * The item follows the design guide: a filled shape one step lighter than the
 * editor, no border, 12dp corners; play in the primary colour, the cyan only
 * for what is happening now (stop and the progress of playing).
 */
class RecordingLines(private val view: View) {

    private val metrics = view.resources.displayMetrics

    private var recordings: Map<String, InlineRecording> = emptyMap()

    /** Recordings just placed in the text whose details did not arrive yet: drawn as an empty item meanwhile. */
    private val awaited = mutableSetOf<String>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()

    /**
     * Takes the recordings to show, by uuid. Returns `true` if a line changes
     * its height (a summary came or went), so the spans have to be put again
     * with [render]; otherwise a redraw is enough.
     */
    fun show(newRecordings: Map<String, InlineRecording>): Boolean {
        val heightsChanged = (recordings.keys + newRecordings.keys).any { uuid ->
            heightOf(recordings[uuid]) != heightOf(newRecordings[uuid])
        }
        recordings = newRecordings
        awaited.removeAll(newRecordings.keys)
        view.invalidate()
        return heightsChanged
    }

    fun await(uuid: String) {
        if (uuid !in recordings) awaited += uuid
    }

    /** Puts the spans on every recording line. Spans from an earlier call must have been stripped. */
    fun render(text: Editable) {
        for (token in RecordingToken.findAll(text)) {
            val aloneOnItsLine = (token.start == 0 || text[token.start - 1] == '\n') &&
                (token.end == text.length || text[token.end] == '\n')
            if (!aloneOnItsLine) continue
            val flag = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            // The line span first: the size span after it makes Android lay the line out again.
            text.setSpan(RecordingLineSpan(token.uuid, this, heightOf(recordings[token.uuid])), token.start, token.end, flag)
            text.setSpan(MarkerHideSizeSpan(), token.start, token.end, flag)
            text.setSpan(MarkerHideColorSpan(), token.start, token.end, flag)
        }
    }

    private fun heightOf(recording: InlineRecording?): Int =
        dp(if (recording?.summary.isNullOrBlank()) ITEM_DP else ITEM_WITH_SUMMARY_DP) + 2 * dp(MARGIN_DP)

    internal fun draw(canvas: Canvas, uuid: String, left: Float, right: Float, top: Float, bottom: Float) {
        rect.set(left, top + dp(MARGIN_DP), right, bottom - dp(MARGIN_DP))
        fill.color = SURFACE_CONTAINER_HIGH
        canvas.drawRoundRect(rect, dpf(CORNER_DP), dpf(CORNER_DP), fill)

        val recording = recordings[uuid]
        if (recording == null) {
            if (uuid !in awaited) {
                text(13f, ON_SURFACE_VARIANT)
                canvas.drawText("Recording not available", rect.left + dpf(SIDE_DP), centeredBaseline(rect.centerY()), textPaint)
            }
            return
        }

        val summary = recording.summary?.takeIf { it.isNotBlank() }
        val rowCenterY = if (summary == null) rect.centerY() else rect.top + dpf(ITEM_DP) / 2f
        drawPlayOrStop(canvas, recording.isPlaying, rect.left + dpf(22f), rowCenterY)

        text(13f, ON_SURFACE)
        val date = DATE_FORMAT.format(Instant.ofEpochMilli(recording.createdAt).atZone(ZoneId.systemDefault()))
        val dateX = rect.left + dpf(44f)
        canvas.drawText(date, dateX, centeredBaseline(rowCenterY), textPaint)
        val afterDate = dateX + textPaint.measureText(date) + dpf(8f)

        text(12f, OUTLINE)
        val length = if (recording.isPlaying) {
            clock(recording.playPositionMs.coerceAtMost(recording.durationMs)) + " / " + clock(recording.durationMs)
        } else {
            clock(recording.durationMs)
        }
        canvas.drawText(length, afterDate, centeredBaseline(rowCenterY), textPaint)

        if (summary != null) drawSummary(canvas, summary)
        if (recording.isPlaying) drawProgress(canvas, recording)
    }

    private fun drawPlayOrStop(canvas: Canvas, isPlaying: Boolean, centerX: Float, centerY: Float) {
        if (isPlaying) {
            fill.color = TERTIARY
            val half = dpf(6f)
            canvas.drawRoundRect(centerX - half, centerY - half, centerX + half, centerY + half, dpf(2f), dpf(2f), fill)
        } else {
            fill.color = PRIMARY
            val half = dpf(7f)
            path.rewind()
            path.moveTo(centerX - half * 0.7f, centerY - half)
            path.lineTo(centerX + half, centerY)
            path.lineTo(centerX - half * 0.7f, centerY + half)
            path.close()
            canvas.drawPath(path, fill)
        }
    }

    /** One line, never cut with "…": the letters get smaller until it fits. */
    private fun drawSummary(canvas: Canvas, summary: String) {
        val room = rect.width() - 2 * dpf(SIDE_DP)
        var size = 13f
        text(size, ON_SURFACE_VARIANT)
        while (textPaint.measureText(summary) > room && size > MIN_SUMMARY_SP) {
            size -= 1f
            text(size, ON_SURFACE_VARIANT)
        }
        val baseline = centeredBaseline(rect.top + dpf(ITEM_DP) + dpf(ITEM_WITH_SUMMARY_DP - ITEM_DP) / 2f - dpf(4f))
        canvas.save()
        canvas.clipRect(rect.left + dpf(SIDE_DP), rect.top, rect.right - dpf(SIDE_DP), rect.bottom)
        // Hebrew starts from the right, English from the left.
        if (startsRightToLeft(summary)) {
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(summary, rect.right - dpf(SIDE_DP), baseline, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        } else {
            canvas.drawText(summary, rect.left + dpf(SIDE_DP), baseline, textPaint)
        }
        canvas.restore()
    }

    private fun drawProgress(canvas: Canvas, recording: InlineRecording) {
        val fraction = if (recording.durationMs <= 0L) 0f
        else (recording.playPositionMs.toFloat() / recording.durationMs).coerceIn(0f, 1f)
        val barLeft = rect.left + dpf(SIDE_DP)
        val barRight = rect.right - dpf(SIDE_DP)
        val barBottom = rect.bottom - dpf(4f)
        val barTop = barBottom - dpf(2f)
        fill.color = OUTLINE_VARIANT
        canvas.drawRoundRect(barLeft, barTop, barRight, barBottom, dpf(1f), dpf(1f), fill)
        fill.color = TERTIARY
        canvas.drawRoundRect(barLeft, barTop, barLeft + (barRight - barLeft) * fraction, barBottom, dpf(1f), dpf(1f), fill)
    }

    private fun text(sizeSp: Float, color: Int) {
        textPaint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, metrics)
        textPaint.color = color
    }

    /** The baseline that puts the current text's middle at [centerY]. */
    private fun centeredBaseline(centerY: Float): Float = centerY - (textPaint.ascent() + textPaint.descent()) / 2f

    private fun dpf(dp: Float): Float = dp * metrics.density
    private fun dpf(dp: Int): Float = dp * metrics.density
    private fun dp(dp: Int): Int = (dp * metrics.density + 0.5f).toInt()

    private companion object {
        const val ITEM_DP = 44
        const val ITEM_WITH_SUMMARY_DP = 66
        const val MARGIN_DP = 4
        const val CORNER_DP = 12
        const val SIDE_DP = 14
        const val MIN_SUMMARY_SP = 9f

        // Nocturne, as plain colour numbers for android.graphics.
        const val SURFACE_CONTAINER_HIGH = 0xFF28283D.toInt()
        const val PRIMARY = 0xFFCDBDFF.toInt()
        const val TERTIARY = 0xFF00DAF3.toInt()
        const val ON_SURFACE = 0xFFE2E0FC.toInt()
        const val ON_SURFACE_VARIANT = 0xFFC9C4D5.toInt()
        const val OUTLINE = 0xFF928F9E.toInt()
        const val OUTLINE_VARIANT = 0xFF474553.toInt()

        val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

        fun clock(ms: Long): String {
            val totalSeconds = ms / 1000
            return "%d:%02d".format(Locale.ENGLISH, totalSeconds / 60, totalSeconds % 60)
        }

        fun startsRightToLeft(text: String): Boolean {
            for (c in text) {
                when (Character.getDirectionality(c)) {
                    Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
                    Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
                }
            }
            return false
        }
    }
}
