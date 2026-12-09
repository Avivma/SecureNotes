package com.example.securenotes.shared.data.richtext

/**
 * A folded part of a note: some lines of the text under a short line of their own.
 *
 * In the text it is a line that holds only the header token, `⟦fold-:Short line⟧`
 * (closed) or `⟦fold+:Short line⟧` (open), then the lines of the part, then a
 * line that holds only the end token, `⟦/fold⟧`. The tokens are ordinary text,
 * like [RecordingToken], so saving, undo, search, backup and restore carry a
 * fold without knowing about it. The editor hides the tokens, draws the short
 * line over the header, and hides the lines of a closed fold.
 */
object FoldToken {

    private const val OPEN = RecordingToken.OPEN
    private const val CLOSE = RecordingToken.CLOSE

    const val END = "$OPEN/fold$CLOSE"

    private const val MAX_TITLE = 120
    private const val TITLE_WORDS = 7

    private val HEADER = Regex("$OPEN" + "fold([+-]):([^$OPEN$CLOSE\n]*)" + "$CLOSE")
    private val ANY = Regex("$OPEN" + "fold[+-]:[^$OPEN$CLOSE\n]*" + "$CLOSE|" + Regex.escape(END))

    /**
     * One fold in a text. `[headerStart, headerEnd)` and `[endStart, endEnd)`
     * are the characters of its two tokens.
     */
    data class Fold(
        val title: String,
        val isOpen: Boolean,
        val headerStart: Int,
        val headerEnd: Int,
        val endStart: Int,
        val endEnd: Int,
    ) {
        /** Where the folded lines begin: the start of the line after the header. */
        val bodyStart: Int get() = minOf(headerEnd + 1, endStart)

        /** Where they end: before the line break in front of the end token. */
        val bodyEnd: Int get() = maxOf(bodyStart, endStart - 1)
    }

    fun header(title: String, isOpen: Boolean): String =
        "$OPEN" + "fold" + (if (isOpen) "+" else "-") + ":" + cleanTitle(title) + "$CLOSE"

    /** A short line as it can stand in a token: one line, without the token's own brackets. */
    fun cleanTitle(title: String): String =
        title.replace('\n', ' ').replace("$OPEN", "").replace("$CLOSE", "").trim().take(MAX_TITLE).trim()

    fun hasAny(text: CharSequence): Boolean = text.indexOf(OPEN) >= 0 && ANY.containsMatchIn(text)

    /** The characters of every fold token, header or end, in order. */
    fun tokenRanges(text: CharSequence): List<IntRange> =
        if (text.indexOf(OPEN) < 0) emptyList() else ANY.findAll(text).map { it.range }.toList()

    /** True if `[start, end)` holds a fold token or a part of one. */
    fun touchesToken(text: CharSequence, start: Int, end: Int): Boolean {
        if (text.indexOf(OPEN) < 0) return false
        return ANY.findAll(text).any { it.range.first < end && it.range.last + 1 > start }
    }

    /**
     * True if the fold tokens of [text] pair up: header, end, header, end, each
     * alone on its line. A text without folds is well formed.
     */
    fun isWellFormed(text: CharSequence): Boolean {
        if (text.indexOf(OPEN) < 0) return true
        var isInside = false
        for (match in ANY.findAll(text)) {
            if (!isAloneOnLine(text, match.range.first, match.range.last + 1)) return false
            val isEnd = match.value == END
            if (isEnd != isInside) return false
            isInside = !isEnd
        }
        return !isInside
    }

    /** The folds of [text], in order. Tokens that do not pair up are left out. */
    fun findAll(text: CharSequence): List<Fold> {
        if (text.indexOf(OPEN) < 0) return emptyList()
        val folds = mutableListOf<Fold>()
        var header: MatchResult? = null
        for (match in ANY.findAll(text)) {
            if (match.value == END) {
                val opened = header ?: continue
                header = null
                val parts = HEADER.matchEntire(opened.value) ?: continue
                folds += Fold(
                    title = parts.groupValues[2],
                    isOpen = parts.groupValues[1] == "+",
                    headerStart = opened.range.first,
                    headerEnd = opened.range.last + 1,
                    endStart = match.range.first,
                    endEnd = match.range.last + 1,
                )
            } else {
                header = match
            }
        }
        return folds
    }

    /**
     * The text as shown outside the editor (search, previews, sharing): each
     * fold is its short line followed by its lines; the tokens are gone.
     */
    fun toPlain(text: String): String {
        if (text.indexOf(OPEN) < 0) return text
        val withoutEnds = text.replace("\n" + END, "").replace(END + "\n", "").replace(END, "")
        return HEADER.replace(withoutEnds) { it.groupValues[2] }
    }

    /** A short line to start from: the first few words of the text that is being folded. */
    fun firstWords(text: String): String {
        val firstLine = RecordingToken.toPlain(text).lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val phrase = firstLine.split(',', '.', ';', ':').firstOrNull { it.isNotBlank() }.orEmpty()
        val words = phrase.trim().removePrefix("- ").split(' ', '\t').filter { it.isNotEmpty() }
        return cleanTitle(words.take(TITLE_WORDS).joinToString(" "))
    }

    private fun isAloneOnLine(text: CharSequence, start: Int, end: Int): Boolean =
        (start == 0 || text[start - 1] == '\n') && (end == text.length || text[end] == '\n')
}
