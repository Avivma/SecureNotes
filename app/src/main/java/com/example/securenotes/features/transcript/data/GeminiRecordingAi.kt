package com.example.securenotes.features.transcript.data

import android.util.Base64
import android.util.Base64OutputStream
import android.util.Log
import com.example.securenotes.BuildConfig
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.features.transcript.domain.AiAnswer
import com.example.securenotes.features.transcript.domain.AiFailure
import com.example.securenotes.features.transcript.domain.AiKeyStore
import com.example.securenotes.features.transcript.domain.AiTaskKind
import com.example.securenotes.features.transcript.domain.RecordingAi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Google's Gemini, reached with the key from [AiKeyStore]. The recording is
 * sent to Google as it is; nothing else about the note goes with it.
 */
@Singleton
class GeminiRecordingAi @Inject constructor(
    private val keyStore: AiKeyStore,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) : RecordingAi {

    // A long recording takes the service a while to answer.
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    override suspend fun ask(job: AiTaskKind, request: String, audio: File?): AiAnswer = withContext(ioDispatcher) {
        val key = keyStore.key()?.takeIf(String::isNotBlank) ?: return@withContext AiAnswer.Failure(AiFailure.NO_KEY)
        if (audio != null && audio.length() > GeminiWire.MAX_AUDIO_BYTES) {
            return@withContext AiAnswer.Failure(AiFailure.TOO_LARGE)
        }
        // A busy model answers at once, so trying the next one costs a moment only.
        var answer: AiAnswer = AiAnswer.Failure(AiFailure.BUSY)
        for (model in GeminiWire.modelsFor(job)) {
            answer = send(key, model, request, audio)
            if (answer != AiAnswer.Failure(AiFailure.BUSY)) break
        }
        answer
    }

    private fun send(key: String, model: String, request: String, audio: File?): AiAnswer {
        val body = if (audio == null) {
            GeminiWire.textOnly(model, request).toRequestBody(JSON)
        } else {
            AudioRequestBody(GeminiWire.beforeAudio(model, request, AudioKind.mimeOf(audio)), audio)
        }
        val call = Request.Builder()
            .url(GeminiWire.URL)
            .header(GeminiWire.KEY_HEADER, key)
            .header(GeminiWire.REVISION_HEADER, GeminiWire.REVISION)
            .post(body)
            .build()
        return try {
            http.newCall(call).execute().use { response ->
                val answer = GeminiWire.parse(response.code, response.body?.string().orEmpty())
                // Never the answer itself: only how the call went.
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "$model: http ${response.code} -> ${(answer as? AiAnswer.Failure)?.reason ?: "text"}")
                }
                answer
            }
        } catch (e: IOException) {
            AiAnswer.Failure(AiFailure.NO_INTERNET)
        }
    }

    /** Writes the request with the sound file streamed into it, so the file is never held in memory whole. */
    private class AudioRequestBody(private val head: String, private val audio: File) : RequestBody() {
        override fun contentType() = JSON

        override fun writeTo(sink: BufferedSink) {
            sink.writeUtf8(head)
            // Closing the base64 stream writes its last characters; the sink itself must stay open.
            Base64OutputStream(KeepOpen(sink.outputStream()), Base64.NO_WRAP).use { base64 ->
                audio.inputStream().use { it.copyTo(base64) }
            }
            sink.writeUtf8(GeminiWire.AFTER_AUDIO)
        }
    }

    private class KeepOpen(private val out: OutputStream) : OutputStream() {
        override fun write(b: Int) = out.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun flush() = out.flush()
        override fun close() = out.flush()
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        const val TAG = "GeminiAi"
    }
}
