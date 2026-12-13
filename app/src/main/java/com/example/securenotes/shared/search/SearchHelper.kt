package com.example.securenotes.shared.search

import android.text.Spannable
import android.text.style.BackgroundColorSpan
import android.view.View
import android.view.ViewTreeObserver
import android.widget.EditText
import androidx.core.content.ContextCompat
import com.example.securenotes.R
import com.example.securenotes.shared.data.richtext.FoldToken
import com.example.securenotes.shared.data.richtext.RecordingToken

data class TextMatch(val start: Int, val end: Int)

class SearchHelper (
    private val context: android.content.Context,
    private val titleEditText: EditText,
    private val contentEditText: EditText,
    private val onMatchChanged: (String) -> Unit
) {

    private var matchPositions: List<TextMatch> = emptyList()
    private var currentMatchIndex = 0
    private var currentQuery = ""

    fun performSearch(query: String) {
        currentQuery = query
        if (query.isBlank()) return

        val titleText = titleEditText.text.toString()
        val contentText = contentEditText.text.toString()

        matchPositions = findAllMatches(titleText, query) +
                findAllMatches(contentText, query, offset = titleText.length + 1, hidden = hiddenRanges(contentText))

        if (matchPositions.isEmpty()) {
            onMatchChanged(getMatchIndexText())
            return
        }

        currentMatchIndex = 0
        applyHighlights()
        scrollToMatch(forceScroll = true)
        onMatchChanged(getMatchIndexText())
    }

    /**
     * @param reveal called before the result is shown, with its place in the
     * content's text, when the result is in the content: what hides it can be opened.
     */
    fun goToNextMatch(reveal: (contentOffset: Int) -> Unit = {}) {
        if (matchPositions.isEmpty()) return
        currentMatchIndex = (currentMatchIndex + 1) % matchPositions.size
        revealCurrent(reveal)
        applyHighlights()
        scrollToMatch()
        onMatchChanged(getMatchIndexText())
    }

    fun goToPreviousMatch(reveal: (contentOffset: Int) -> Unit = {}) {
        if (matchPositions.isEmpty()) return
        currentMatchIndex = (currentMatchIndex - 1 + matchPositions.size) % matchPositions.size
        revealCurrent(reveal)
        applyHighlights()
        scrollToMatch()
        onMatchChanged(getMatchIndexText())
    }

    private fun revealCurrent(reveal: (contentOffset: Int) -> Unit) {
        val match = matchPositions.getOrNull(currentMatchIndex) ?: return
        val contentStart = match.start - (titleEditText.text.length + 1)
        if (contentStart >= 0) reveal(contentStart)
    }

    fun clearSearch() {
        removeAllHighlights(titleEditText)
        removeAllHighlights(contentEditText)

        matchPositions = emptyList()
        currentMatchIndex = 0
        currentQuery = ""
    }

    fun hasMatches(): Boolean = matchPositions.isNotEmpty()

    fun getMatchIndexText(): String {
        return if (matchPositions.isEmpty()) ""
        else "${currentMatchIndex + 1}/${matchPositions.size}"
    }

    private fun scrollToMatch(forceScroll: Boolean = false) {
        val match = matchPositions.getOrNull(currentMatchIndex) ?: return
        val start = match.start

        if (start < titleEditText.text.length) {
            titleEditText.clearFocus()
            animateScroll(titleEditText, start, forceScroll)
        } else {
            val offset = titleEditText.text.length + 1
            val contentStart = start - offset
            contentEditText.clearFocus()
            animateScroll(contentEditText, contentStart, forceScroll)
        }
    }

    /**
     * Runs [action] once the page has its size. After a change of the text,
     * such as a folded part that opened, the page is as tall as before until
     * it is laid out again, and a scroll would stop short.
     */
    private fun whenLaidOut(view: View, action: () -> Unit) {
        view.post {
            if (!view.isLayoutRequested) {
                action()
                return@post
            }
            view.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    view.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    action()
                }
            })
        }
    }

    private fun animateScroll(editText: EditText, position: Int, forceScroll: Boolean = false) {
        whenLaidOut(editText) {
            val layout = editText.layout ?: return@whenLaidOut
            val line = layout.getLineForOffset(position)
            val matchTop = layout.getLineTop(line) + editText.top
            val matchBottom = layout.getLineBottom(line) + editText.top

            // Use parent ScrollView if present, otherwise fall back to EditText internal scroll
            val scrollView = generateSequence(editText.parent) { it.parent }
                .filterIsInstance<android.widget.ScrollView>()
                .firstOrNull()
            val scrollY = scrollView?.scrollY ?: editText.scrollY
            val viewHeight = scrollView?.height ?: editText.height

            val visibleTop = scrollY
            val visibleBottom = scrollY + viewHeight

            // Shrink the viewport by 20% on each side to define the
            // "user active visible part" (uavp). The active search result
            // must sit inside this inner zone to be considered noticeable.
            val buffer = (viewHeight * 0.2f).toInt()
            val uTop = visibleTop + buffer
            val uBottom = visibleBottom - buffer
            if (!forceScroll && matchTop >= uTop && matchBottom <= uBottom) return@whenLaidOut

            // Scroll to center the match in the viewport
            val matchCenter = (matchTop + matchBottom) / 2
            val idealTarget = matchCenter - viewHeight / 2
            val totalScrollable = if (scrollView != null) {
                val child = scrollView.getChildAt(0)
                (child?.height ?: 0) - viewHeight
            } else {
                (layout.height + (viewHeight * 0.2f).toInt() - viewHeight)
            }.coerceAtLeast(0)
            val targetY = idealTarget.coerceIn(0, totalScrollable)

            if (scrollView != null) {
                android.animation.ObjectAnimator.ofInt(scrollView, "scrollY", scrollY, targetY).apply {
                    duration = 200
                    start()
                }
            } else {
                android.animation.ObjectAnimator.ofInt(editText, "scrollY", scrollY, targetY).apply {
                    duration = 200
                    start()
                }
            }
        }
    }

    private fun applyHighlights() {
        val titleText = titleEditText.text.toString()
        val contentText = contentEditText.text.toString()
        highlightMatches(titleEditText, titleText, currentQuery)
        highlightMatches(
            contentEditText, contentText, currentQuery, offset = titleText.length + 1, hidden = hiddenRanges(contentText),
        )
    }

    private fun highlightMatches(
        editText: EditText,
        text: String,
        query: String,
        offset: Int = 0,
        hidden: List<IntRange> = emptyList(),
    ) {
        val editable = editText.text ?: return
        removeAllHighlights(editText)

        val regex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        regex.findAll(text).filterNot { it.range.touchesAny(hidden) }.forEach { match ->
            val globalMatch = TextMatch(match.range.first + offset, match.range.last + offset + 1)
            val isCurrent = globalMatch == matchPositions.getOrNull(currentMatchIndex)

            val highlightColor = if (isCurrent)
                ContextCompat.getColor(context, R.color.search_current_match_highlight)
            else
                ContextCompat.getColor(context, R.color.search_other_match_highlight)

            editable.setSpan(
                BackgroundColorSpan(highlightColor),
                match.range.first,
                match.range.last + 1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun removeAllHighlights(editText: EditText) {
        val editable = editText.text ?: return
        editable.getSpans(0, editable.length, BackgroundColorSpan::class.java)
            .forEach { editable.removeSpan(it) }
    }

    /** The hidden text that stands for a recording placed in the note, or marks a folded part; it is not searched. */
    private fun hiddenRanges(text: String): List<IntRange> =
        RecordingToken.findAll(text).map { it.start until it.end } + FoldToken.tokenRanges(text)

    private fun IntRange.touchesAny(ranges: List<IntRange>): Boolean =
        ranges.any { first <= it.last && last >= it.first }

    private fun findAllMatches(
        text: String,
        query: String,
        offset: Int = 0,
        hidden: List<IntRange> = emptyList(),
    ): List<TextMatch> {
        val regex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        return regex.findAll(text).filterNot { it.range.touchesAny(hidden) }.map {
            TextMatch(it.range.first + offset, it.range.last + offset + 1)
        }.toList()
    }
}
