package com.example.securenotes.features.modifynote.ui.editor.model

/**
 * Everything the formatting UI can ask the editor to do. The toolbar and the
 * rich-formatting panel emit these; [com.example.securenotes.features.modifynote.ui.editor.FormattingController.perform]
 * executes them.
 *
 * Inline actions ([ToggleInline], [SetColor], [ClearFormatting]) act on the
 * selected text when there is a selection, and otherwise set the style for the
 * text typed next. Paragraph actions ([SetHeading], [ToggleList]) act on every
 * line touched by the selection or the caret.
 */
sealed interface FormatAction {
    data class ToggleInline(val style: InlineStyle) : FormatAction

    /** [argb] `null` means the default text color. */
    data class SetColor(val argb: Int?) : FormatAction

    /** [level] `null` means a normal (non-heading) paragraph. */
    data class SetHeading(val level: HeadingLevel?) : FormatAction

    data class ToggleList(val type: ListType) : FormatAction

    /** Removes bold, italic, underline and strikethrough. The text color stays. */
    data object ClearFormatting : FormatAction

    /**
     * Shows the recording with this uuid inside the text: beneath the line the
     * caret is on, or on that line if it is empty.
     */
    data class InsertRecording(val uuid: String) : FormatAction
}
