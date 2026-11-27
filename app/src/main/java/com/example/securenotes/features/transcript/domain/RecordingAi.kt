package com.example.securenotes.features.transcript.domain

import kotlinx.coroutines.flow.Flow
import java.io.File

/** What came back from the AI service. */
sealed class AiAnswer {
    data class Text(val text: String) : AiAnswer()
    data class Failure(val reason: AiFailure) : AiAnswer()
}

enum class AiFailure(val message: String) {
    NO_KEY("Add your Gemini API key first"),
    BAD_KEY("The Gemini API key was not accepted"),
    LIMIT_REACHED("The free limit is used up for now. Try again later"),
    NO_INTERNET("No internet connection"),
    TOO_LARGE("The recording is too large to send"),
    NO_SPEECH("There is no speech in the recording"),
    REFUSED("The service gave no answer"),
    BUSY("The service is busy. Try again in a moment"),
    UNKNOWN("Something went wrong"),
}

/**
 * An AI service that can listen to a recording. Everything the app knows about
 * the service is behind this: another service, a model on the phone or one on
 * the user's computer would be another implementation.
 */
interface RecordingAi {
    /**
     * Sends [request], with the sound file [audio] if there is one, and returns
     * the answer's text. [job] says what the request is for, so the service can
     * pick what suits it.
     */
    suspend fun ask(job: AiTaskKind, request: String, audio: File?): AiAnswer
}

/** The user's own key for the AI service. It is kept on this phone only. */
interface AiKeyStore {
    fun key(): String?

    /** `null` or blank removes the key. */
    fun setKey(key: String?)
}

/** What the AI wrote about one recording. */
data class RecordingTexts(val transcript: String? = null, val summary: String? = null)

interface RecordingTextRepository {
    /** By recording id; a recording without texts is not in the map. */
    fun observeAll(): Flow<Map<Int, RecordingTexts>>

    suspend fun transcriptOf(recordingId: Int): String?
    suspend fun saveTranscript(recordingId: Int, text: String)
    suspend fun saveSummary(recordingId: Int, text: String)
}
