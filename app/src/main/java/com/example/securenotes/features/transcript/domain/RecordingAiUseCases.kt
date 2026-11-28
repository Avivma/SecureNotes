package com.example.securenotes.features.transcript.domain

import java.io.File
import javax.inject.Inject

/** Turns a recording into text, word for word, and keeps the text. */
class TranscribeRecordingUseCase @Inject constructor(
    private val ai: RecordingAi,
    private val texts: RecordingTextRepository,
) {
    /** @return `null` when the transcript was saved, or why there is none. */
    suspend operator fun invoke(recordingId: Int, audio: File): AiFailure? =
        when (val answer = ai.ask(AiTaskKind.TRANSCRIBE, REQUEST, audio).orNoSpeech()) {
            is AiAnswer.Failure -> answer.reason
            is AiAnswer.Text -> {
                texts.saveTranscript(recordingId, answer.text)
                null
            }
        }

    companion object {
        const val REQUEST = "Transcribe this recording word for word, in the language that is spoken. " +
            "Output only the transcript. If nobody speaks in it, output only: $NO_SPEECH"
    }
}

/**
 * Writes a summary of 1 to 5 words about a recording (it is shown on one line)
 * and keeps it. When the recording was already transcribed, the summary is
 * made from that text and the sound is not sent again.
 */
class SummarizeRecordingUseCase @Inject constructor(
    private val ai: RecordingAi,
    private val texts: RecordingTextRepository,
) {
    /** @return `null` when the summary was saved, or why there is none. */
    suspend operator fun invoke(recordingId: Int, audio: File): AiFailure? {
        val transcript = texts.transcriptOf(recordingId)
        val answer = if (transcript.isNullOrBlank()) {
            ai.ask(AiTaskKind.SUMMARIZE, REQUEST_FOR_SOUND, audio)
        } else {
            ai.ask(AiTaskKind.SUMMARIZE, REQUEST_FOR_TEXT + transcript, audio = null)
        }
        return when (val result = answer.orNoSpeech()) {
            is AiAnswer.Failure -> result.reason
            is AiAnswer.Text -> {
                texts.saveSummary(recordingId, result.text.asShortSummary())
                null
            }
        }
    }

    companion object {
        const val MAX_SUMMARY_WORDS = 5
        private const val SHAPE = "as a title of 1 to $MAX_SUMMARY_WORDS words, never more than $MAX_SUMMARY_WORDS"
        const val REQUEST_FOR_SOUND = "Summarize this recording $SHAPE, in the language that is spoken. " +
            "Output only those words, on one line, with no period at the end. " +
            "If nobody speaks in it, output only: $NO_SPEECH"
        const val REQUEST_FOR_TEXT = "Summarize this transcript $SHAPE, in its own language. " +
            "Output only those words, on one line, with no period at the end.\n\n"
    }
}

/** One line of at most [SummarizeRecordingUseCase.MAX_SUMMARY_WORDS] words, whatever the service answered. */
internal fun String.asShortSummary(): String {
    val words = trim().split(Regex("\\s+"))
    val max = SummarizeRecordingUseCase.MAX_SUMMARY_WORDS
    if (words.size <= max) return words.joinToString(" ")
    // A cut answer must not end in the middle of its punctuation.
    return words.take(max).joinToString(" ").trimEnd('.', ',', ';', ':', '!', '?', '-', '\u2013', '\u2014', '\u060C')
}

/** What the service is asked to answer for a recording without speech. */
private const val NO_SPEECH = "NO SPEECH"

private fun AiAnswer.orNoSpeech(): AiAnswer = when {
    // A finished answer with nothing in it: there was nothing to write down.
    this is AiAnswer.Text && text.isBlank() -> AiAnswer.Failure(AiFailure.NO_SPEECH)
    this is AiAnswer.Text && text.trim().startsWith(NO_SPEECH, ignoreCase = true) -> AiAnswer.Failure(AiFailure.NO_SPEECH)
    this is AiAnswer.Text -> AiAnswer.Text(text.trim())
    else -> this
}
