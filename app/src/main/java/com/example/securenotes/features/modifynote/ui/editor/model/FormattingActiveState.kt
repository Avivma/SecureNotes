package com.example.securenotes.features.modifynote.ui.editor.model

/**
 * What the formatting UI should show as active for the current selection or caret.
 *
 * - With a selection, an inline style is active only if it covers the whole selection.
 * - With a caret, an inline style is active if the next typed character will get it:
 *   either a style picked for the next typing, or the style of the character before
 *   the caret (typing continues it).
 * - [heading] and [list] describe the line the caret is on.
 */
data class FormattingActiveState(
    val inlineStyles: Set<InlineStyle> = emptySet(),
    /** ARGB of the active text color, or `null` for the default color. */
    val color: Int? = null,
    val heading: HeadingLevel? = null,
    val list: ListType? = null,
) {
    fun isActive(style: InlineStyle): Boolean = style in inlineStyles
}
