package com.example.securenotes.features.modifynote.ui.editor.format

import com.example.securenotes.features.modifynote.ui.editor.model.CharFormat
import com.example.securenotes.features.modifynote.ui.editor.model.InlineStyle

/**
 * Styles the user picked while nothing was selected. They shape the characters
 * typed next at [caret], and are dropped once the caret moves elsewhere.
 *
 * Without a pick, typed characters continue the format of the character before
 * the caret (the "default"). Each pick is stored only where it differs from that
 * default, so turning bold on and off again leaves nothing behind.
 */
internal class TypingStyle {

    private val styleChoices = mutableMapOf<InlineStyle, Boolean>()
    private var colorChoice: ColorChoice? = null

    /** The caret position these choices belong to. */
    var caret: Int = NO_CARET
        private set

    /** What the next typed character will look like, given the [default] format. */
    fun resolve(default: CharFormat): CharFormat {
        val styles = InlineStyle.entries.filter { styleChoices[it] ?: (it in default.styles) }.toSet()
        val choice = colorChoice
        return CharFormat(styles, color = if (choice != null) choice.argb else default.color)
    }

    fun toggle(style: InlineStyle, default: CharFormat, atCaret: Int) {
        anchorAt(atCaret)
        val wanted = style !in resolve(default).styles
        val isDefault = wanted == (style in default.styles)
        if (isDefault) styleChoices.remove(style) else styleChoices[style] = wanted
    }

    /** [argb] `null` means the default text color. */
    fun setColor(argb: Int?, default: CharFormat, atCaret: Int) {
        anchorAt(atCaret)
        colorChoice = if (argb == default.color) null else ColorChoice(argb)
    }

    /** Next typing gets no inline style. The color stays as it is. */
    fun clearStyles(default: CharFormat, atCaret: Int) {
        anchorAt(atCaret)
        styleChoices.clear()
        default.styles.forEach { styleChoices[it] = false }
    }

    /** The caret moved because of typing or an edit that keeps the choices alive. */
    fun follow(newCaret: Int) {
        caret = newCaret
    }

    fun reset() {
        styleChoices.clear()
        colorChoice = null
        caret = NO_CARET
    }

    private fun anchorAt(atCaret: Int) {
        if (caret != atCaret) reset()
        caret = atCaret
    }

    /** [argb] `null` means the default text color. */
    private data class ColorChoice(val argb: Int?)

    private companion object {
        const val NO_CARET = -1
    }
}
