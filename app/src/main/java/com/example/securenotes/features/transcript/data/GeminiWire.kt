package com.example.securenotes.features.transcript.data

import com.example.securenotes.features.transcript.domain.AiAnswer
import com.example.securenotes.features.transcript.domain.AiFailure
import com.example.securenotes.features.transcript.domain.AiTaskKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The words of Google's Gemini "Interactions" API, as its documentation gave
 * them on 27/11/2026: what a request looks like and how an answer is read.
 * Nothing here touches the network.
 *
 * A request is one JSON object:
 * `{"model": "...", "input": [{"type":"text","text":"..."}, {"type":"audio","mime_type":"audio/m4a","data":"<base64>"}]}`.
 * The sound can be many megabytes, so the object is written in three parts:
 * [beforeAudio], the base64 of the file, [AFTER_AUDIO].
 */
object GeminiWire {

    const val URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
    const val KEY_HEADER = "x-goog-api-key"
    const val REVISION_HEADER = "Api-Revision"
    const val REVISION = "2026-05-20"

    /**
     * The models to try, best first; the next one is tried when a model answers
     * that it is too busy. Seen with a free key on 27/11/2026: the large models
     * ("4 Hydrogen" is the one AI Mode uses) refused as busy every time, the
     * transcription model and the light model answered.
     */
    fun modelsFor(job: AiTaskKind): List<String> = when (job) {
        AiTaskKind.TRANSCRIBE -> listOf("gemini-4-hydrogen", "gemini-3.5-transcribe", "gemini-3.5-flash-lite")
        AiTaskKind.SUMMARIZE -> listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite")
    }

    /** What the app's `.m4a` recordings are called in the API's list of sound types. */
    const val RECORDING_MIME = "audio/m4a"

    /** The whole request may be 20 MB; base64 makes the file a third larger. */
    const val MAX_AUDIO_BYTES = 14L * 1024 * 1024

    /** A whole request without sound. */
    fun textOnly(model: String, request: String): String =
        """{"model":${quoted(model)},"input":[{"type":"text","text":${quoted(request)}}]}"""

    /** The request up to the opening quote of the sound's base64. */
    fun beforeAudio(model: String, request: String, mime: String = RECORDING_MIME): String =
        """{"model":${quoted(model)},"input":[{"type":"text","text":${quoted(request)}},""" +
            """{"type":"audio","mime_type":${quoted(mime)},"data":""""

    const val AFTER_AUDIO = "\"}]}"

    /** Reads the service's reply: its text (empty if it finished with nothing to say), or which kind of failure it is. */
    fun parse(httpCode: Int, body: String): AiAnswer {
        if (httpCode !in 200..299) return AiAnswer.Failure(failureOf(httpCode, body))
        // The service wraps some replies in a list of one.
        val json = runCatching { Json.parseToJsonElement(body) }.getOrNull()
            .let { (it as? JsonArray)?.firstOrNull() ?: it } as? JsonObject
        val text = json?.get("steps").items()
            .filter { it.string("type") == "model_output" }
            .flatMap { it["content"].items() }
            .filter { it.string("type") == "text" }
            .mapNotNull { it.string("text") }
            .joinToString("")
        // The transcription model answers a recording without speech with a finished reply that has no text.
        val finishedEmpty = text.isBlank() && json?.string("status") == "completed"
        return if (text.isBlank() && !finishedEmpty) AiAnswer.Failure(AiFailure.REFUSED) else AiAnswer.Text(text)
    }

    /**
     * The service's own words are looked for in the reply as it is. A key that is
     * not a key was answered, on 27/11/2026, with 400 and the reason `API_KEY_INVALID`,
     * not with the 401 its documentation gives.
     */
    private fun failureOf(httpCode: Int, body: String): AiFailure = when {
        httpCode == 401 || httpCode == 403 -> AiFailure.BAD_KEY
        "API_KEY_INVALID" in body || "API key not valid" in body -> AiFailure.BAD_KEY
        httpCode == 429 || "RESOURCE_EXHAUSTED" in body -> AiFailure.LIMIT_REACHED
        httpCode == 413 -> AiFailure.TOO_LARGE
        httpCode >= 500 -> AiFailure.BUSY
        else -> AiFailure.UNKNOWN
    }

    private fun quoted(text: String): String = JsonPrimitive(text).toString()

    private fun JsonElement?.items(): List<JsonObject> = (this as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun JsonObject.string(name: String): String? =
        (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.jsonPrimitive?.contentOrNull
}
