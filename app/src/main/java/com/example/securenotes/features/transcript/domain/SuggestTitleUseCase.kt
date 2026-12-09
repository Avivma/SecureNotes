package com.example.securenotes.features.transcript.domain

import javax.inject.Inject

/**
 * Asks the AI service for a short line that stands for a piece of text (the
 * short line of a folded part of a note). Only that text is sent.
 */
class SuggestTitleUseCase @Inject constructor(
    private val ai: RecordingAi,
    private val keyStore: AiKeyStore,
) {
    /** False when the build has no key for the service: nothing can be asked. */
    val isAvailable: Boolean get() = !keyStore.key().isNullOrBlank()

    /** @param notLike a suggestion the user did not want, so another one is asked for. */
    suspend operator fun invoke(text: String, notLike: String = ""): AiAnswer {
        val another = if (notLike.isBlank()) "" else "Do not answer \"$notLike\"; write a different one. "
        val answer = ai.ask(AiTaskKind.SUMMARIZE, REQUEST + another + "\n\n" + text.take(MAX_TEXT), audio = null)
        if (answer !is AiAnswer.Text) return answer
        val title = cleaned(answer.text)
        return if (title.isEmpty()) AiAnswer.Failure(AiFailure.REFUSED) else AiAnswer.Text(title)
    }

    companion object {
        const val MAX_WORDS = 8
        private const val MAX_TEXT = 6000
        const val REQUEST = "Write a short title of 2 to 6 words for the text below, in the text's own language. " +
            "Output only the title, on one line, with no quotes and no period at the end. "

        /** One line of at most [MAX_WORDS] words without quotes around it, whatever the service answered. */
        fun cleaned(answer: String): String {
            val line = answer.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            val words = line.trim('"', '\'', '\u201C', '\u201D', '*', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
            return words.take(MAX_WORDS).joinToString(" ").trimEnd('.', ',', ';', ':')
        }
    }
}
