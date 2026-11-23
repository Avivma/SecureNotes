package com.example.securenotes.features.modifynote.ui.editor.model

/** The inline formatting of one character: its styles and its text color (`null` = default). */
data class CharFormat(
    val styles: Set<InlineStyle> = emptySet(),
    val color: Int? = null,
) {
    companion object {
        val PLAIN = CharFormat()
    }
}
