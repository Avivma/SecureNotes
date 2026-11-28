package com.example.securenotes.features.modifynote.ui.editor

import android.content.Context
import android.text.Spanned
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.appcompat.widget.AppCompatEditText
import com.example.securenotes.features.modifynote.ui.editor.recording.RecordingLineSpan

/**
 * AppCompatEditText subclass that exposes selection-change events via a public
 * callback. Required because [AppCompatEditText.onSelectionChanged] is `protected`
 * and cannot be observed from outside the class without subclassing.
 *
 * It also tells when a recording placed in the text is touched: such a touch
 * belongs to the recording (play, or open the recordings), not to the text.
 */
class FormatAwareEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle,
) : AppCompatEditText(context, attrs, defStyleAttr) {

    /**
     * Invoked whenever the selection (cursor or selection range) changes.
     * Receives `(selStart, selEnd)`. Set this to observe selection changes.
     */
    var onSelectionChangedListener: ((Int, Int) -> Unit)? = null

    /** A recording in the text was tapped; receives its uuid. */
    var onRecordingTap: ((String) -> Unit)? = null

    /** A recording in the text was pressed for long; receives its uuid. */
    var onRecordingLongPress: ((String) -> Unit)? = null

    /** The recording the running touch started on, or `null`. */
    private var touchedRecording: String? = null

    private val recordingGestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                touchedRecording?.let { onRecordingTap?.invoke(it) }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                touchedRecording?.let { onRecordingLongPress?.invoke(it) }
            }
        },
    )

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onSelectionChangedListener?.invoke(selStart, selEnd)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) touchedRecording = recordingAt(event.y)
        if (touchedRecording == null) return super.onTouchEvent(event)

        // The text does not get this touch: no caret is put on the line, no selection starts.
        recordingGestures.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            touchedRecording = null
        }
        return true
    }

    /** The uuid of the recording whose line is at the height [y] of this view, or `null`. */
    private fun recordingAt(y: Float): String? {
        val layout = layout ?: return null
        val spanned = text as? Spanned ?: return null
        val textY = (y - totalPaddingTop + scrollY).toInt()
        if (textY < 0 || textY >= layout.height) return null
        val lineStart = layout.getLineStart(layout.getLineForVertical(textY))
        return spanned.getSpans(lineStart, lineStart, RecordingLineSpan::class.java)
            .firstOrNull { spanned.getSpanStart(it) == lineStart }
            ?.uuid
    }
}
