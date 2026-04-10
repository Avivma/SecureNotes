package com.example.securenotes.features.modifynote.ui.utils

/**
 * Snapshot of which inline formatting is active at the current selection /
 * cursor in the content editor. The toolbar reads this to highlight active
 * buttons.
 *
 * - For a non-empty selection: a flag is `true` only if the entire selection
 *   is covered by that span type (Google Docs / Notion behavior).
 * - For a caret-only position: a flag is `true` if the character immediately
 *   before the caret has that span. This matches the typing-continuation rule
 *   (`SPAN_EXCLUSIVE_INCLUSIVE`) where the next typed character inherits the
 *   span at the previous offset.
 */
data class FormattingActiveState(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    /** ARGB color of the foreground span at the cursor, or `null` if default. */
    val color: Int? = null,
    /** Heading level 1 active on the line at the cursor. */
    val h1: Boolean = false,
    /** Heading level 2 active on the line at the cursor. */
    val h2: Boolean = false,
    /** Bullet list active on the line at the cursor. */
    val bullet: Boolean = false,
    /** Ordered (numbered) list active on the line at the cursor. */
    val ordered: Boolean = false,
)
