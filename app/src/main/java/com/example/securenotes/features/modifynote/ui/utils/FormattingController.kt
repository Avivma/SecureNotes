package com.example.securenotes.features.modifynote.ui.utils

import android.graphics.Typeface
import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.BulletSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.example.securenotes.features.modifynote.ui.components.FormatAwareEditText
import com.example.securenotes.features.modifynote.ui.components.OrderedListSpan
import com.example.securenotes.shared.data.richtext.SpanData

/**
 * Owns the content [FormatAwareEditText] and handles all programmatic edits +
 * the debounced snapshot-capture loop. Phase 3: inline formatting (bold,
 * italic, underline, strikethrough, color). Headings/lists/markdown shortcuts
 * arrive in Phase 4 and 5.
 *
 * ## Sync model
 *
 * - The `Editable` is the source of truth while editing.
 * - A debounced [TextWatcher] (300ms) captures snapshots and pushes them via
 *   [onSnapshotCaptured]. The VM stores them in `UndoableField<EditorSnapshot>`.
 * - When the VM pushes a snapshot back (initial load, undo, redo), call
 *   [applySnapshot]. It cancels any pending capture, sets the suppress flag,
 *   replaces text + spans, restores cursor, and clears the flag.
 *
 * ## Suppress flag
 *
 * Every code path that mutates the [Editable] from inside the controller goes
 * through code that toggles `suppressWatcher`. The watcher checks the flag at
 * the top of `afterTextChanged` and bails out — preventing re-entry.
 *
 * ## Span flags
 *
 * Inline formatting spans use [Spanned.SPAN_EXCLUSIVE_INCLUSIVE]. The right
 * edge is inclusive so typing immediately after a bold word continues the
 * bold (matches Google Docs). The left edge is exclusive so typing before a
 * bold word does NOT retroactively bold the new text.
 *
 * ## Search highlight preservation
 *
 * `applySnapshot` and span operations explicitly target only the formatting
 * span types (StyleSpan / UnderlineSpan / StrikethroughSpan / ForegroundColorSpan).
 * `BackgroundColorSpan` (used by SearchHelper for match highlights) is left
 * untouched and survives undo/redo and format actions.
 */
class FormattingController(
    private val editText: FormatAwareEditText,
    private val onSnapshotCaptured: (EditorSnapshot, Int) -> Unit,
    private val onActiveStateChanged: (FormattingActiveState) -> Unit = {},
) {
    private var suppressWatcher: Boolean = false

    // Diff tracking from the watcher: where the last edit happened.
    // Used by `afterTextChanged` to detect single-char inserts (e.g. `\n`)
    // for list-continuation handling.
    private var lastChangeStart: Int = -1
    private var lastChangeBefore: Int = 0
    private var lastChangeCount: Int = 0

    // Cursor position at the START of the current typing burst. Captured in
    // `beforeTextChanged` on the first edit since the last commit and reset
    // when the runnable fires (or a flush/captureNow consumes it). Passed to
    // `onSnapshotCaptured` so the VM can stamp it onto the previous snapshot
    // before pushing the new one — this is what makes "undo all the way back"
    // restore the cursor where the user actually started typing instead of (0,0).
    private var burstStartCursor: Int = -1

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            if (suppressWatcher) return
            // First edit in a new burst → record the live cursor before the
            // text mutation. Subsequent keystrokes in the same burst leave
            // it alone (the live cursor will have advanced past the burst
            // start by then, and we want the burst-start anchor).
            if (burstStartCursor < 0) {
                burstStartCursor = editText.selectionStart.coerceAtLeast(0)
            }
        }
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            lastChangeStart = start
            lastChangeBefore = before
            lastChangeCount = count
        }
        override fun afterTextChanged(s: Editable?) {
            if (suppressWatcher) return
            val editable = s ?: return
            // Only react to single-char inserts (not paste, not deletion).
            if (lastChangeBefore == 0 && lastChangeCount == 1 && lastChangeStart >= 0) {
                val insertedPos = lastChangeStart
                if (insertedPos < editable.length) {
                    val c = editable[insertedPos]
                    when {
                        c == '\n' -> handleNewlineInList(editable, insertedPos)
                        c == '*' || c == '_' -> handleInlineShortcut(editable, insertedPos, c)
                        c == ' ' -> handleHeadingShortcut(editable, insertedPos)
                    }
                }
            }
            // Per-keystroke capture (no debounce). Each character is its own
            // undo entry, matching the behavior of the cleaned (pre-rich-editor)
            // version. The shortcut handlers above call captureNow() themselves
            // when they mutate the editable, so this redundant capture either
            // short-circuits in update() (oldValue == newValue with the
            // content-only equals override) or does nothing.
            captureImmediately()
        }
    }

    /**
     * Capture the current editor state and push it to the VM. Called from the
     * watcher's afterTextChanged on every text mutation. Consumes the
     * burst-start cursor anchor.
     */
    private fun captureImmediately() {
        val anchor = consumeBurstStartCursor()
        val snapshot = captureSnapshot()
        onSnapshotCaptured(snapshot, anchor)
    }

    private fun consumeBurstStartCursor(): Int {
        val v = burstStartCursor
        burstStartCursor = -1
        return v
    }

    private val selectionListener: (Int, Int) -> Unit = { _, _ ->
        // Selection moved — re-query active state for the toolbar.
        // Don't capture or push to VM here; selection changes are not edits.
        notifyActiveState()
    }

    /**
     * Install the text watcher and selection listener.
     */
    fun attach() {
        editText.addTextChangedListener(watcher)
        editText.onSelectionChangedListener = selectionListener
    }

    /**
     * Remove the text watcher and selection listener.
     */
    fun detach() {
        editText.removeTextChangedListener(watcher)
        editText.onSelectionChangedListener = null
    }

    // ─────────────────────────────────────────────────────────────────────
    // Snapshot capture / apply
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Build a snapshot from the current EditText state — text, all formatting
     * spans, and cursor position.
     */
    fun captureSnapshot(): EditorSnapshot {
        val editable = editText.text
        return EditorSnapshot(
            text = editable?.toString().orEmpty(),
            spans = if (editable != null) extractSpans(editable) else emptyList(),
            cursorStart = editText.selectionStart.coerceAtLeast(0),
            cursorEnd = editText.selectionEnd.coerceAtLeast(0),
        )
    }

    /**
     * Apply a snapshot to the EditText.
     *
     * Short-circuits if the live text AND span list both already match — this
     * is the common path during normal typing (the VM round-trips the snapshot
     * back to the screen, but no changes are needed).
     *
     * Otherwise: cancel pending debounce, set suppress, replace text, clear
     * formatting spans (preserving search highlights), apply snapshot spans,
     * restore cursor, clear suppress.
     */
    fun applySnapshot(snapshot: EditorSnapshot) {
        val currentText = editText.text?.toString().orEmpty()
        val currentSpans = editText.text?.let { extractSpans(it) } ?: emptyList()
        if (currentText == snapshot.text && currentSpans == snapshot.spans) {
            // Fully in sync; don't touch cursor.
            return
        }
        suppressWatcher = true
        try {
            if (currentText != snapshot.text) {
                editText.setText(snapshot.text)
            }
            val editable = editText.text
            if (editable != null) {
                clearFormattingSpans(editable)
                applySpansFromList(editable, snapshot.spans)
            }
            val safeStart = snapshot.cursorStart.coerceIn(0, snapshot.text.length)
            val safeEnd = snapshot.cursorEnd.coerceIn(0, snapshot.text.length)
            editText.setSelection(safeStart, safeEnd)
        } finally {
            suppressWatcher = false
        }
        notifyActiveState()
    }

    /**
     * No-op now that captures are synchronous per-keystroke. Kept so that
     * callers (the screen's tap handlers for save/undo/redo) don't need to
     * change shape and so the contract — "make sure all in-flight typing
     * has reached the VM before this action runs" — is still expressible.
     */
    fun flushPendingCaptures() {
        // Nothing to flush — every keystroke is captured synchronously.
    }

    // ─────────────────────────────────────────────────────────────────────
    // Format toggles (toolbar entry points)
    // ─────────────────────────────────────────────────────────────────────

    fun toggleBold() = toggleStyleSpan(Typeface.BOLD)
    fun toggleItalic() = toggleStyleSpan(Typeface.ITALIC)

    fun toggleH1() = toggleHeading(H1_SIZE_FACTOR)
    fun toggleH2() = toggleHeading(H2_SIZE_FACTOR)
    fun toggleBulletList() = toggleParagraphList(isOrdered = false)
    fun toggleOrderedList() = toggleParagraphList(isOrdered = true)

    fun toggleUnderline() {
        toggleSimpleSpan(
            spanClass = UnderlineSpan::class.java,
            factory = { UnderlineSpan() },
        )
    }

    fun toggleStrikethrough() {
        toggleSimpleSpan(
            spanClass = StrikethroughSpan::class.java,
            factory = { StrikethroughSpan() },
        )
    }

    /**
     * Apply (or replace) a foreground color over the current selection.
     * No-op if there's no selection. To remove a color, pass `null`.
     */
    fun applyColor(argb: Int?) {
        val editable = editText.text ?: return
        val start = editText.selectionStart
        val end = editText.selectionEnd
        if (start == end) return // require a selection
        val (lo, hi) = if (start < end) start to end else end to start

        flushPendingCaptures()
        suppressWatcher = true
        try {
            // Always strip existing color spans intersecting the range first.
            removeSpansInRange(
                editable, lo, hi,
                spanClass = ForegroundColorSpan::class.java,
                matches = { true },
                factory = { existing -> ForegroundColorSpan(existing.foregroundColor) },
            )
            if (argb != null) {
                editable.setSpan(ForegroundColorSpan(argb), lo, hi, INLINE_FLAG)
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    /**
     * Remove all inline formatting from the current selection (bold, italic,
     * underline, strikethrough, color). Search highlights are preserved.
     */
    fun clearFormatting() {
        val editable = editText.text ?: return
        val start = editText.selectionStart
        val end = editText.selectionEnd
        if (start == end) return
        val (lo, hi) = if (start < end) start to end else end to start

        flushPendingCaptures()
        suppressWatcher = true
        try {
            removeSpansInRange(editable, lo, hi, StyleSpan::class.java, matches = { true }) { existing ->
                StyleSpan(existing.style)
            }
            removeSpansInRange(editable, lo, hi, UnderlineSpan::class.java, matches = { true }) { UnderlineSpan() }
            removeSpansInRange(editable, lo, hi, StrikethroughSpan::class.java, matches = { true }) { StrikethroughSpan() }
            removeSpansInRange(editable, lo, hi, ForegroundColorSpan::class.java, matches = { true }) { existing ->
                ForegroundColorSpan(existing.foregroundColor)
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    private fun toggleStyleSpan(style: Int) {
        val editable = editText.text ?: return
        val start = editText.selectionStart
        val end = editText.selectionEnd
        if (start == end) return // require a selection
        val (lo, hi) = if (start < end) start to end else end to start

        flushPendingCaptures()
        suppressWatcher = true
        try {
            val matchesStyle: (Any) -> Boolean = { it is StyleSpan && it.style == style }
            val active = isFullyCoveredByMatching(editable, lo, hi, StyleSpan::class.java, matchesStyle)
            if (active) {
                // Remove the matching style across the range, splitting if necessary.
                removeSpansInRange(
                    editable, lo, hi,
                    spanClass = StyleSpan::class.java,
                    matches = matchesStyle,
                    factory = { existing -> StyleSpan(existing.style) },
                )
            } else {
                // Find the union of any same-style spans intersecting the range,
                // remove them, then re-add a single merged span.
                val merged = unionOfMatchingSpans(editable, lo, hi, StyleSpan::class.java, matchesStyle)
                editable.getSpans(merged.first, merged.second, StyleSpan::class.java)
                    .filter(matchesStyle)
                    .forEach { editable.removeSpan(it) }
                editable.setSpan(StyleSpan(style), merged.first, merged.second, INLINE_FLAG)
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    private fun <T : Any> toggleSimpleSpan(spanClass: Class<T>, factory: () -> T) {
        val editable = editText.text ?: return
        val start = editText.selectionStart
        val end = editText.selectionEnd
        if (start == end) return
        val (lo, hi) = if (start < end) start to end else end to start

        flushPendingCaptures()
        suppressWatcher = true
        try {
            val active = isFullyCoveredByMatching(editable, lo, hi, spanClass) { true }
            if (active) {
                removeSpansInRange(editable, lo, hi, spanClass, matches = { true }, factory = { factory() })
            } else {
                val merged = unionOfMatchingSpans(editable, lo, hi, spanClass) { true }
                editable.getSpans(merged.first, merged.second, spanClass).forEach { editable.removeSpan(it) }
                editable.setSpan(factory(), merged.first, merged.second, INLINE_FLAG)
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    /**
     * Capture immediately and push to the VM. Used after every format action
     * so the undo stack records the post-format state as a discrete entry.
     * Consumes the burst-start anchor (a format action ends any in-progress
     * typing burst).
     */
    private fun captureNow() {
        val anchor = consumeBurstStartCursor()
        onSnapshotCaptured(captureSnapshot(), anchor)
    }

    // ─────────────────────────────────────────────────────────────────────
    // Active state query
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Read the current formatting active state from the editor. Pushed to the
     * UI via [onActiveStateChanged] after format actions and selection changes.
     */
    fun queryActiveState(): FormattingActiveState {
        val editable = editText.text ?: return FormattingActiveState()
        val rawStart = editText.selectionStart
        val rawEnd = editText.selectionEnd
        if (rawStart < 0 || rawEnd < 0) return FormattingActiveState()

        // Range to inspect:
        // - non-empty selection → the selection itself
        // - caret only → the char immediately before the caret (continuation rule)
        val (lo, hi) = if (rawStart != rawEnd) {
            (if (rawStart < rawEnd) rawStart to rawEnd else rawEnd to rawStart)
        } else if (rawStart > 0) {
            (rawStart - 1) to rawStart
        } else {
            0 to 0
        }

        if (hi <= lo) return FormattingActiveState()

        // For paragraph-level queries (heading/list), check the entire line
        // containing the cursor — not just the [lo, hi] char range.
        val lineStart = findLineStart(editable, lo)
        val lineEnd = findLineEnd(editable, lo)

        return FormattingActiveState(
            bold = isFullyCoveredByMatching(editable, lo, hi, StyleSpan::class.java) {
                it is StyleSpan && it.style == Typeface.BOLD
            },
            italic = isFullyCoveredByMatching(editable, lo, hi, StyleSpan::class.java) {
                it is StyleSpan && it.style == Typeface.ITALIC
            },
            underline = isFullyCoveredByMatching(editable, lo, hi, UnderlineSpan::class.java) { true },
            strikethrough = isFullyCoveredByMatching(editable, lo, hi, StrikethroughSpan::class.java) { true },
            color = firstColorIn(editable, lo, hi),
            h1 = userSpansIn(editable, lineStart, lineEnd, RelativeSizeSpan::class.java)
                .any { it.sizeChange == H1_SIZE_FACTOR },
            h2 = userSpansIn(editable, lineStart, lineEnd, RelativeSizeSpan::class.java)
                .any { it.sizeChange == H2_SIZE_FACTOR },
            bullet = userSpansIn(editable, lineStart, lineEnd, BulletSpan::class.java).isNotEmpty(),
            ordered = userSpansIn(editable, lineStart, lineEnd, OrderedListSpan::class.java).isNotEmpty(),
        )
    }

    private fun notifyActiveState() {
        onActiveStateChanged(queryActiveState())
    }

    private fun firstColorIn(editable: Editable, lo: Int, hi: Int): Int? {
        val spans = userSpansIn(editable, lo, hi, ForegroundColorSpan::class.java)
        if (spans.isEmpty()) return null
        // Return the first color whose range covers lo (the "starting" color).
        return spans
            .firstOrNull { editable.getSpanStart(it) <= lo && editable.getSpanEnd(it) >= hi }
            ?.foregroundColor
            ?: spans.firstOrNull()?.foregroundColor
    }

    // ─────────────────────────────────────────────────────────────────────
    // Span <-> SpanData conversion
    // ─────────────────────────────────────────────────────────────────────

    /**
     * IMEs (Gboard, SwiftKey, etc.) attach `UnderlineSpan` and other spans
     * with the [Spanned.SPAN_COMPOSING] flag to in-progress text for
     * autocomplete previews. These are transient — owned by the IME, not the
     * user — and must be invisible to our formatting logic. Otherwise the
     * toolbar would show "underline" as active while typing AND the underline
     * would be persisted into the snapshot/JSON on save.
     */
    private fun isUserSpan(editable: Editable, span: Any): Boolean {
        return editable.getSpanFlags(span) and Spanned.SPAN_COMPOSING == 0
    }

    private fun <T : Any> userSpansIn(
        editable: Editable,
        start: Int,
        end: Int,
        spanClass: Class<T>,
    ): List<T> {
        return editable.getSpans(start, end, spanClass).filter { isUserSpan(editable, it) }
    }

    private fun extractSpans(editable: Editable): List<SpanData> {
        val result = mutableListOf<SpanData>()
        val len = editable.length

        // Inline spans (composing-flagged spans from the IME are filtered out
        // so they don't get persisted as user formatting).
        userSpansIn(editable, 0, len, StyleSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span)
            val e = editable.getSpanEnd(span)
            if (s < 0 || e <= s) return@forEach
            when (span.style) {
                Typeface.BOLD -> result.add(SpanData.Bold(s, e))
                Typeface.ITALIC -> result.add(SpanData.Italic(s, e))
            }
        }
        userSpansIn(editable, 0, len, UnderlineSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e <= s) return@forEach
            result.add(SpanData.Underline(s, e))
        }
        userSpansIn(editable, 0, len, StrikethroughSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e <= s) return@forEach
            result.add(SpanData.Strike(s, e))
        }
        userSpansIn(editable, 0, len, ForegroundColorSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e <= s) return@forEach
            result.add(SpanData.Color(s, e, span.foregroundColor))
        }

        // Paragraph spans — headings
        userSpansIn(editable, 0, len, RelativeSizeSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e < s) return@forEach
            when (span.sizeChange) {
                H1_SIZE_FACTOR -> result.add(SpanData.H1(s, e))
                H2_SIZE_FACTOR -> result.add(SpanData.H2(s, e))
            }
        }
        // Lists
        userSpansIn(editable, 0, len, BulletSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e < s) return@forEach
            result.add(SpanData.Bullet(s, e))
        }
        userSpansIn(editable, 0, len, OrderedListSpan::class.java).forEach { span ->
            val s = editable.getSpanStart(span); val e = editable.getSpanEnd(span)
            if (s < 0 || e < s) return@forEach
            result.add(SpanData.Ordered(s, e, span.number))
        }

        // Sort for deterministic equality — getSpans() order is not guaranteed.
        result.sortWith(compareBy({ it.start }, { it.end }, { it::class.simpleName }))
        return result
    }

    /**
     * Apply a list of [SpanData] to an editable. Assumes formatting spans
     * have already been cleared via [clearFormattingSpans]. Phase 3 handles
     * inline span types; heading/list types are skipped (Phase 4 will handle).
     */
    private fun applySpansFromList(editable: Editable, spans: List<SpanData>) {
        val len = editable.length
        spans.forEach { span ->
            val safeStart = span.start.coerceIn(0, len)
            val safeEnd = span.end.coerceIn(0, len)
            if (safeEnd < safeStart) return@forEach
            when (span) {
                is SpanData.Bold -> editable.setSpan(StyleSpan(Typeface.BOLD), safeStart, safeEnd, INLINE_FLAG)
                is SpanData.Italic -> editable.setSpan(StyleSpan(Typeface.ITALIC), safeStart, safeEnd, INLINE_FLAG)
                is SpanData.Underline -> editable.setSpan(UnderlineSpan(), safeStart, safeEnd, INLINE_FLAG)
                is SpanData.Strike -> editable.setSpan(StrikethroughSpan(), safeStart, safeEnd, INLINE_FLAG)
                is SpanData.Color -> editable.setSpan(ForegroundColorSpan(span.argb), safeStart, safeEnd, INLINE_FLAG)
                is SpanData.H1 -> {
                    editable.setSpan(RelativeSizeSpan(H1_SIZE_FACTOR), safeStart, safeEnd, PARAGRAPH_FLAG)
                    editable.setSpan(StyleSpan(Typeface.BOLD), safeStart, safeEnd, PARAGRAPH_FLAG)
                }
                is SpanData.H2 -> {
                    editable.setSpan(RelativeSizeSpan(H2_SIZE_FACTOR), safeStart, safeEnd, PARAGRAPH_FLAG)
                    editable.setSpan(StyleSpan(Typeface.BOLD), safeStart, safeEnd, PARAGRAPH_FLAG)
                }
                is SpanData.Bullet -> {
                    editable.setSpan(BulletSpan(BULLET_GAP_PX), safeStart, safeEnd, PARAGRAPH_FLAG)
                }
                is SpanData.Ordered -> {
                    editable.setSpan(OrderedListSpan(span.number), safeStart, safeEnd, PARAGRAPH_FLAG)
                }
            }
        }
    }

    /**
     * Remove all formatting spans (whitelist) from the entire editable.
     * **Does NOT touch [android.text.style.BackgroundColorSpan]** — that's
     * used by SearchHelper for match highlights and must survive snapshot
     * apply / undo / redo.
     */
    private fun clearFormattingSpans(editable: Editable) {
        val len = editable.length
        // Inline spans
        editable.getSpans(0, len, StyleSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(0, len, UnderlineSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(0, len, StrikethroughSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(0, len, ForegroundColorSpan::class.java).forEach { editable.removeSpan(it) }
        // Paragraph spans
        editable.getSpans(0, len, RelativeSizeSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(0, len, BulletSpan::class.java).forEach { editable.removeSpan(it) }
        editable.getSpans(0, len, OrderedListSpan::class.java).forEach { editable.removeSpan(it) }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Span range helpers
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Returns true if the entire `[lo, hi)` range is covered by at least one
     * span of [spanClass] that matches [predicate]. Used to decide whether a
     * toggle should ADD or REMOVE.
     */
    private fun <T : Any> isFullyCoveredByMatching(
        editable: Editable,
        lo: Int,
        hi: Int,
        spanClass: Class<T>,
        predicate: (Any) -> Boolean,
    ): Boolean {
        if (hi <= lo) return false
        val matches = userSpansIn(editable, lo, hi, spanClass).filter(predicate)
        if (matches.isEmpty()) return false
        // Build a list of (start, end) and check that they collectively cover [lo, hi].
        val ranges = matches
            .map { editable.getSpanStart(it).coerceAtLeast(0) to editable.getSpanEnd(it).coerceAtMost(editable.length) }
            .sortedBy { it.first }
        var cursor = lo
        for ((s, e) in ranges) {
            if (s > cursor) return false
            if (e > cursor) cursor = e
            if (cursor >= hi) return true
        }
        return cursor >= hi
    }

    /**
     * Compute the union of `[lo, hi)` and any matching spans intersecting it.
     * Used to merge a new toggle-add with adjacent same-type spans so the span
     * list doesn't accumulate fragments after repeated toggles.
     */
    private fun <T : Any> unionOfMatchingSpans(
        editable: Editable,
        lo: Int,
        hi: Int,
        spanClass: Class<T>,
        predicate: (Any) -> Boolean,
    ): Pair<Int, Int> {
        var minStart = lo
        var maxEnd = hi
        editable.getSpans(lo, hi, spanClass).filter(predicate).forEach { sp ->
            val s = editable.getSpanStart(sp)
            val e = editable.getSpanEnd(sp)
            if (s in 0..minStart) minStart = s
            if (e > maxEnd) maxEnd = e
        }
        return minStart to maxEnd
    }

    /**
     * Remove (or split) all matching spans of [spanClass] inside `[lo, hi)`.
     * If a span extends outside the range, the parts outside are re-added so
     * formatting outside the toggle range is preserved.
     *
     * [factory] is called with the existing span (so the caller can preserve
     * any per-span data such as color) to construct the replacement parts.
     */
    private fun <T : Any> removeSpansInRange(
        editable: Editable,
        lo: Int,
        hi: Int,
        spanClass: Class<T>,
        matches: (T) -> Boolean,
        factory: (T) -> T,
    ) {
        val toProcess = editable.getSpans(lo, hi, spanClass).filter(matches)
        toProcess.forEach { sp ->
            val s = editable.getSpanStart(sp)
            val e = editable.getSpanEnd(sp)
            editable.removeSpan(sp)
            if (s < lo) {
                editable.setSpan(factory(sp), s, lo, INLINE_FLAG)
            }
            if (e > hi) {
                editable.setSpan(factory(sp), hi, e, INLINE_FLAG)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Headings (paragraph-scoped composite span: RelativeSizeSpan + bold)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Toggle a heading style on the paragraph(s) intersecting the current
     * selection or caret. A heading is a composite of [RelativeSizeSpan] (for
     * the size) and [StyleSpan] BOLD (for the weight).
     *
     * Toggle behavior: if every line in the range already has the matching
     * size, remove. Otherwise, add (and replace any other heading size).
     */
    private fun toggleHeading(sizeFactor: Float) {
        val editable = editText.text ?: return
        val rawStart = editText.selectionStart
        val rawEnd = editText.selectionEnd
        if (rawStart < 0) return
        val (lo, hi) = if (rawStart <= rawEnd) rawStart to rawEnd else rawEnd to rawStart

        flushPendingCaptures()
        suppressWatcher = true
        try {
            val lines = collectLineRanges(editable, lo, hi)
            if (lines.isEmpty()) return

            val allMatching = lines.all { (s, e) ->
                editable.getSpans(s, e, RelativeSizeSpan::class.java)
                    .any { it.sizeChange == sizeFactor }
            }

            if (allMatching) {
                // Remove heading from all lines
                lines.forEach { (s, e) ->
                    removeHeadingFromLine(editable, s, e, sizeFactor)
                }
            } else {
                // Apply heading to all lines: first strip ANY existing heading
                // (other size factor or same), then apply this size + bold
                lines.forEach { (s, e) ->
                    removeHeadingFromLine(editable, s, e, sizeFactor = null /* any */)
                    if (e >= s) {
                        editable.setSpan(RelativeSizeSpan(sizeFactor), s, e, PARAGRAPH_FLAG)
                        editable.setSpan(StyleSpan(Typeface.BOLD), s, e, PARAGRAPH_FLAG)
                    }
                }
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    /**
     * Remove heading components from a single line range.
     * If [sizeFactor] is non-null, only removes RelativeSizeSpans matching that
     * factor. If null, removes any RelativeSizeSpan. Always removes the
     * companion bold StyleSpan that fully covers the line.
     */
    private fun removeHeadingFromLine(
        editable: Editable,
        lineStart: Int,
        lineEnd: Int,
        sizeFactor: Float?,
    ) {
        editable.getSpans(lineStart, lineEnd, RelativeSizeSpan::class.java)
            .filter { sizeFactor == null || it.sizeChange == sizeFactor }
            .forEach { editable.removeSpan(it) }
        // Remove the companion bold that exactly covers the line
        editable.getSpans(lineStart, lineEnd, StyleSpan::class.java)
            .filter { sp ->
                sp.style == Typeface.BOLD &&
                    editable.getSpanStart(sp) == lineStart &&
                    editable.getSpanEnd(sp) == lineEnd
            }
            .forEach { editable.removeSpan(it) }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Lists (paragraph-scoped: BulletSpan / OrderedListSpan)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Toggle a list style on the paragraph(s) intersecting the current
     * selection or caret. Bullet and ordered lists are mutually exclusive —
     * applying one strips the other.
     */
    private fun toggleParagraphList(isOrdered: Boolean) {
        val editable = editText.text ?: return
        val rawStart = editText.selectionStart
        val rawEnd = editText.selectionEnd
        if (rawStart < 0) return
        val (lo, hi) = if (rawStart <= rawEnd) rawStart to rawEnd else rawEnd to rawStart

        flushPendingCaptures()
        suppressWatcher = true
        try {
            val lines = collectLineRanges(editable, lo, hi)
            if (lines.isEmpty()) return

            val targetClass = if (isOrdered) OrderedListSpan::class.java else BulletSpan::class.java
            val otherClass = if (isOrdered) BulletSpan::class.java else OrderedListSpan::class.java
            val allListed = lines.all { (s, e) ->
                editable.getSpans(s, e, targetClass).isNotEmpty()
            }

            if (allListed) {
                // Remove the list from all lines
                lines.forEach { (s, e) ->
                    editable.getSpans(s, e, targetClass).forEach { editable.removeSpan(it) }
                }
            } else {
                // Strip the OTHER list type first (mutual exclusion)
                lines.forEach { (s, e) ->
                    editable.getSpans(s, e, otherClass).forEach { editable.removeSpan(it) }
                }
                // Apply target list type
                if (isOrdered) {
                    var n = 1
                    lines.forEach { (s, e) ->
                        // Don't double-apply
                        if (editable.getSpans(s, e, OrderedListSpan::class.java).isEmpty()) {
                            editable.setSpan(OrderedListSpan(n), s, e, PARAGRAPH_FLAG)
                        }
                        n++
                    }
                    // Renumber the entire list (in case the selection was inside an existing list)
                    if (lines.isNotEmpty()) {
                        renumberOrderedList(editable, lines.first().first)
                    }
                } else {
                    lines.forEach { (s, e) ->
                        if (editable.getSpans(s, e, BulletSpan::class.java).isEmpty()) {
                            editable.setSpan(BulletSpan(BULLET_GAP_PX), s, e, PARAGRAPH_FLAG)
                        }
                    }
                }
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    /**
     * Walk the consecutive run of ordered-list lines containing [anchorOffset]
     * and rewrite each [OrderedListSpan]'s `number` field starting from 1.
     *
     * The span objects are mutated in place — no remove/add cycle on the
     * editable's span list, no `TextWatcher` re-entry. Calls
     * [editText.invalidate] to force a redraw.
     */
    private fun renumberOrderedList(editable: Editable, anchorOffset: Int) {
        // Walk backward to find the first ordered line in the run
        var firstLineStart = findLineStart(editable, anchorOffset.coerceIn(0, editable.length))
        while (firstLineStart > 0) {
            val prevLineEnd = firstLineStart - 1 // the \n
            val prevLineStart = findLineStart(editable, prevLineEnd)
            val hasOrdered = editable.getSpans(prevLineStart, prevLineEnd, OrderedListSpan::class.java).isNotEmpty()
            if (!hasOrdered) break
            firstLineStart = prevLineStart
        }

        // Walk forward, renumbering each consecutive ordered line
        var lineStart = firstLineStart
        var n = 1
        while (lineStart <= editable.length) {
            val lineEnd = findLineEnd(editable, lineStart)
            val span = editable.getSpans(lineStart, lineEnd, OrderedListSpan::class.java).firstOrNull()
                ?: break
            span.number = n
            n++
            if (lineEnd >= editable.length) break
            lineStart = lineEnd + 1
        }
        editText.invalidate()
    }

    // ─────────────────────────────────────────────────────────────────────
    // Newline-in-list handling (Enter key continuation / exit)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Called from `afterTextChanged` when a single `\n` was just inserted at
     * [newlinePos]. If the previous line was a list item:
     *
     *  - **Empty previous line** → exit the list. Remove the bullet/number
     *    from the previous line AND delete the just-inserted `\n` so the
     *    cursor stays put on the now-plain line.
     *  - **Non-empty previous line** → continue the list. Apply the same
     *    list span to the new line. For ordered lists, renumber.
     */
    private fun handleNewlineInList(editable: Editable, newlinePos: Int) {
        val prevLineStart = findLineStart(editable, newlinePos)
        val prevLineEnd = newlinePos // exclusive of the \n
        val prevLineText = if (prevLineEnd > prevLineStart) {
            editable.subSequence(prevLineStart, prevLineEnd).toString()
        } else ""

        val bulletSpan = editable.getSpans(prevLineStart, prevLineEnd, BulletSpan::class.java).firstOrNull()
        val orderedSpan = editable.getSpans(prevLineStart, prevLineEnd, OrderedListSpan::class.java).firstOrNull()

        if (bulletSpan == null && orderedSpan == null) return // not in a list

        suppressWatcher = true
        try {
            if (prevLineText.isEmpty()) {
                // Empty list item → exit list
                bulletSpan?.let { editable.removeSpan(it) }
                orderedSpan?.let {
                    editable.removeSpan(it)
                }
                // Remove the just-inserted \n so the cursor stays on the prev line
                if (newlinePos < editable.length && editable[newlinePos] == '\n') {
                    editable.delete(newlinePos, newlinePos + 1)
                }
                // If we removed an ordered span, renumber the surrounding list
                if (orderedSpan != null) {
                    renumberOrderedList(editable, prevLineStart)
                }
            } else {
                // Continue the list on the new line
                val newLineStart = newlinePos + 1
                val newLineEnd = findLineEnd(editable, newLineStart)
                if (newLineEnd >= newLineStart) {
                    when {
                        bulletSpan != null -> {
                            editable.setSpan(BulletSpan(BULLET_GAP_PX), newLineStart, newLineEnd, PARAGRAPH_FLAG)
                        }
                        orderedSpan != null -> {
                            editable.setSpan(
                                OrderedListSpan(orderedSpan.number + 1),
                                newLineStart, newLineEnd, PARAGRAPH_FLAG,
                            )
                            renumberOrderedList(editable, newLineStart)
                        }
                    }
                }
            }
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    // ─────────────────────────────────────────────────────────────────────
    // Markdown shortcuts
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Handles `*text*` → bold and `_text_` → italic shortcuts.
     *
     * Called when a single `*` or `_` is typed at [closingPos]. Scans backward
     * on the same line for a matching opening delimiter with text between.
     *
     * **Skip rules** (no conversion):
     * - Empty match (`**`, `__`)
     * - Opening delimiter preceded by an alphanumeric char (`a*b*` stays literal)
     * - Opening delimiter escaped by `\`
     * - Cross-line match (delimiter search doesn't cross `\n`)
     */
    private fun handleInlineShortcut(editable: Editable, closingPos: Int, delimiter: Char) {
        // Escape check: if char before closing is `\`, strip the `\` and leave literal
        if (closingPos > 0 && editable[closingPos - 1] == '\\') {
            suppressWatcher = true
            try { editable.delete(closingPos - 1, closingPos) } finally { suppressWatcher = false }
            return
        }

        // Scan backward for the matching opening delimiter on the same line
        var openPos = closingPos - 1
        while (openPos >= 0 && editable[openPos] != '\n') {
            if (editable[openPos] == delimiter) break
            openPos--
        }

        // Validate
        if (openPos < 0 || editable[openPos] != delimiter) return           // no match
        if (openPos == closingPos - 1) return                                // empty (**)
        // Skip if char before opening is alphanumeric (avoid a*b*c conversion)
        if (openPos > 0 && editable[openPos - 1].isLetterOrDigit()) return
        // Skip if opening is escaped
        if (openPos > 0 && editable[openPos - 1] == '\\') return

        val innerStart = openPos + 1
        val innerEnd = closingPos

        // Apply: delete delimiters, apply span
        suppressWatcher = true
        try {
            // Delete closing delimiter first (so positions before it stay valid)
            editable.delete(closingPos, closingPos + 1)
            // Delete opening delimiter
            editable.delete(openPos, openPos + 1)
            // The inner text is now at [openPos, openPos + (innerEnd - innerStart))
            val spanEnd = openPos + (innerEnd - innerStart)
            val spanStyle = if (delimiter == '*') Typeface.BOLD else Typeface.ITALIC
            editable.setSpan(StyleSpan(spanStyle), openPos, spanEnd, INLINE_FLAG)
            // Place cursor after the formatted text
            editText.setSelection(spanEnd)
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    /**
     * Handles `# ` → H1 and `## ` → H2 at line start.
     *
     * Called when a space is typed at [spacePos]. Checks whether the line
     * starts with `# ` or `## ` and converts to the appropriate heading.
     */
    private fun handleHeadingShortcut(editable: Editable, spacePos: Int) {
        val lineStart = findLineStart(editable, spacePos)
        val prefix = editable.subSequence(lineStart, spacePos + 1).toString()

        val (hashLen, sizeFactor) = when {
            prefix == "# " -> 2 to H1_SIZE_FACTOR
            prefix == "## " -> 3 to H2_SIZE_FACTOR
            else -> return
        }

        // Escape check: `\#` at line start → strip the `\`, leave `# ` as literal
        if (lineStart > 0 && editable[lineStart] == '#' && editable[lineStart - 1] == '\\') {
            suppressWatcher = true
            try { editable.delete(lineStart - 1, lineStart) } finally { suppressWatcher = false }
            return
        }

        suppressWatcher = true
        try {
            // Delete the "# " or "## " prefix
            editable.delete(lineStart, lineStart + hashLen)
            // Apply heading to the line (recalculate after deletion)
            val newLineEnd = findLineEnd(editable, lineStart)
            editable.setSpan(RelativeSizeSpan(sizeFactor), lineStart, newLineEnd, PARAGRAPH_FLAG)
            editable.setSpan(StyleSpan(Typeface.BOLD), lineStart, newLineEnd, PARAGRAPH_FLAG)
        } finally {
            suppressWatcher = false
        }
        captureNow()
        notifyActiveState()
    }

    // ─────────────────────────────────────────────────────────────────────
    // Line range helpers
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Returns the start offset of the line containing [position] (i.e. just
     * after the previous `\n`, or 0 if at the start of the document).
     */
    private fun findLineStart(editable: CharSequence, position: Int): Int {
        var i = position.coerceIn(0, editable.length)
        while (i > 0 && editable[i - 1] != '\n') i--
        return i
    }

    /**
     * Returns the end offset of the line containing [position] (i.e. the
     * position of the next `\n`, or `editable.length` if at the end).
     */
    private fun findLineEnd(editable: CharSequence, position: Int): Int {
        var i = position.coerceIn(0, editable.length)
        while (i < editable.length && editable[i] != '\n') i++
        return i
    }

    /**
     * Returns the (start, endExclusive) ranges of all lines (paragraphs) that
     * any part of `[start, end]` overlaps. Each range excludes the trailing
     * `\n`. Suitable for use with `SPAN_PARAGRAPH` setSpan calls.
     */
    private fun collectLineRanges(editable: CharSequence, start: Int, end: Int): List<Pair<Int, Int>> {
        if (editable.isEmpty()) return emptyList()
        val safeStart = start.coerceIn(0, editable.length)
        val safeEnd = end.coerceIn(0, editable.length)
        val result = mutableListOf<Pair<Int, Int>>()
        var lineStart = findLineStart(editable, safeStart)
        while (true) {
            val lineEnd = findLineEnd(editable, lineStart)
            result.add(lineStart to lineEnd)
            if (lineEnd >= editable.length) break
            if (lineEnd >= safeEnd) break
            lineStart = lineEnd + 1
        }
        return result
    }

    companion object {
        private const val INLINE_FLAG = Spanned.SPAN_EXCLUSIVE_INCLUSIVE
        private const val PARAGRAPH_FLAG = Spanned.SPAN_PARAGRAPH or Spanned.SPAN_INCLUSIVE_INCLUSIVE
        private const val H1_SIZE_FACTOR = 1.5f
        private const val H2_SIZE_FACTOR = 1.25f
        private const val BULLET_GAP_PX = 24
    }
}
