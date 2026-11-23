package com.example.securenotes.features.modifynote.ui.editor.span

/**
 * One edit, described as: at [start], [replacedLength] characters became
 * [newLength] characters, of which the first [keptPrefix] and the last
 * [keptSuffix] are the same as before.
 *
 * Keyboards with word suggestions report one typed letter as "replace the word
 * being typed" (`hel` → `hell`), so the kept parts are usually most of the word
 * and only the characters between them were really typed.
 */
internal data class TextChange(
    val start: Int,
    val replacedLength: Int,
    val newLength: Int,
    val keptPrefix: Int,
    val keptSuffix: Int,
) {
    val insertedStart: Int get() = start + keptPrefix
    val insertedEnd: Int get() = start + newLength - keptSuffix
    val hasInsertion: Boolean get() = insertedEnd > insertedStart
    val isSingleCharInsertion: Boolean get() = insertedEnd - insertedStart == 1

    companion object {
        /**
         * [replaced] is the text that stood at [start] before the edit; [newText]
         * is the whole text after it, with [newLength] new characters at [start].
         */
        fun of(replaced: CharSequence, newText: CharSequence, start: Int, newLength: Int): TextChange {
            val maxKept = minOf(replaced.length, newLength)
            var prefix = 0
            while (prefix < maxKept && replaced[prefix] == newText[start + prefix]) prefix++
            var suffix = 0
            while (suffix < maxKept - prefix &&
                replaced[replaced.length - 1 - suffix] == newText[start + newLength - 1 - suffix]
            ) suffix++
            return TextChange(start, replaced.length, newLength, prefix, suffix)
        }
    }
}
