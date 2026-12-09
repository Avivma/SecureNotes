package com.example.securenotes.features.modifynote.ui.editor.recording

import android.annotation.SuppressLint
import android.content.Context
import android.text.Spanned
import android.view.MotionEvent
import android.view.ViewTreeObserver
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.example.securenotes.features.modifynote.ui.editor.FormatAwareEditText
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldHeader
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldLineSpan

/**
 * Holds the note's text box and, over each recording line in it, the real item
 * of that recording: the same item the recordings screens show, with all its
 * buttons. The text only keeps the room free ([RecordingLineSpan]); this puts
 * the item into that room and tells how tall the item is, so the room fits it
 * also when the item opens and closes.
 *
 * The short line of a folded part is shown the same way, over the fold's header line.
 */
@SuppressLint("ViewConstructor")
class RecordingOverlayLayout(
    context: Context,
    private val editText: FormatAwareEditText,
    /** The item of the recording with this uuid. */
    private val item: @Composable (uuid: String) -> Unit,
    /** The line of this recording has to be this tall, in pixels. */
    private val onItemHeight: (uuid: String, heightPx: Int) -> Unit,
    /** The short line of a fold, with its arrow. */
    private val foldItem: @Composable (FoldHeader) -> Unit = {},
    /** The header line of the fold with this short line has to be this tall, in pixels. */
    private val onFoldItemHeight: (title: String, heightPx: Int) -> Unit = { _, _ -> },
) : FrameLayout(context) {

    /** The short lines on screen, by the fold's place among the folds. */
    private val foldItems = mutableMapOf<Int, Pair<ComposeView, MutableState<FoldHeader>>>()

    /** The items on screen. A recording shown twice has two, so the key is the uuid and which time it is. */
    private val items = mutableMapOf<String, ComposeView>()

    private val gapPx = (GAP_DP * resources.displayMetrics.density).toInt()

    /** Heights that are on their way to be told, so each is told once at a time. */
    private val heightsBeingTold = mutableSetOf<String>()

    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        placeItems()
        true
    }

    init {
        // As tall as its text, so it grows with it and the page scrolls, not the text box inside itself.
        addView(editText, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /**
     * A touch on the empty page below a short text: writing goes on at the end
     * of the text, as if the text box reached down to there.
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            editText.requestFocus()
            editText.setSelection(editText.text?.length ?: 0)
            context.getSystemService(InputMethodManager::class.java)?.showSoftInput(editText, 0)
        }
        return true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(beforeDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        super.onDetachedFromWindow()
    }

    /** One item over every recording line, where the line is now. */
    private fun placeItems() {
        val text = editText.text as? Spanned ?: return
        val layout = editText.layout ?: return
        val lines = text.getSpans(0, text.length, RecordingLineSpan::class.java).sortedBy { text.getSpanStart(it) }

        val wanted = LinkedHashMap<String, RecordingLineSpan>()
        val timesSeen = HashMap<String, Int>()
        for (line in lines) {
            val time = timesSeen.getOrDefault(line.uuid, 0)
            timesSeen[line.uuid] = time + 1
            wanted["${line.uuid}#$time"] = line
        }

        (items.keys - wanted.keys).forEach { key -> removeView(items.remove(key)) }

        for ((key, line) in wanted) {
            val view = items.getOrPut(key) { newItem(line.uuid) }
            place(view, layout.getLineTop(layout.getLineForOffset(text.getSpanStart(line))))
            tellHeight(view, line.heightPx, "${line.uuid}:") { onItemHeight(line.uuid, it) }
        }

        val folds = text.getSpans(0, text.length, FoldLineSpan::class.java)
        (foldItems.keys - folds.map { it.header.index }.toSet()).forEach { index -> removeView(foldItems.remove(index)?.first) }
        for (fold in folds) {
            val (view, shown) = foldItems.getOrPut(fold.header.index) { newFoldItem(fold.header) }
            shown.value = fold.header
            place(view, layout.getLineTop(layout.getLineForOffset(text.getSpanStart(fold))))
            val title = fold.header.title
            tellHeight(view, fold.heightPx, "fold:$title:") { onFoldItemHeight(title, it) }
        }
    }

    /** Puts [view] over the line whose top is [lineTop], as wide as the text. */
    private fun place(view: ComposeView, lineTop: Int) {
        val side = editText.left + editText.totalPaddingLeft
        val otherSide = (width - editText.right) + editText.totalPaddingRight
        val params = view.layoutParams as LayoutParams
        if (params.leftMargin != side || params.rightMargin != otherSide) {
            params.leftMargin = side
            params.rightMargin = otherSide
            view.layoutParams = params
        }
        view.translationY = (editText.top + editText.totalPaddingTop + lineTop + gapPx).toFloat()
    }

    /** Tells, once at a time, that the line under [view] has to be as tall as the view with its gaps. */
    private fun tellHeight(view: ComposeView, lineHeightPx: Int, key: String, tell: (Int) -> Unit) {
        val needed = view.height + 2 * gapPx
        val telling = key + needed
        if (view.height > 0 && needed != lineHeightPx && heightsBeingTold.add(telling)) {
            // Not now: the text must not be changed while the screen is being drawn.
            post {
                heightsBeingTold.remove(telling)
                tell(needed)
            }
        }
    }

    private fun newFoldItem(header: FoldHeader): Pair<ComposeView, MutableState<FoldHeader>> {
        val shown = mutableStateOf(header)
        val view = ComposeView(context).apply {
            setContent { foldItem(shown.value) }
            this@RecordingOverlayLayout.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        return view to shown
    }

    private fun newItem(uuid: String): ComposeView =
        ComposeView(context).apply {
            setContent { item(uuid) }
            this@RecordingOverlayLayout.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }

    private companion object {
        /** Free room above and below an item, so it does not touch the lines of text around it. */
        const val GAP_DP = 4
    }
}
