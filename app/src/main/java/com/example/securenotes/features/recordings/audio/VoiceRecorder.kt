package com.example.securenotes.features.recordings.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Records the microphone into a file (AAC in an .m4a file, about half a
 * megabyte per minute). Needs the microphone permission. Use from one thread.
 */
class VoiceRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var recorder: MediaRecorder? = null
    /** When the running stretch began: the start, or the last time the recording went on after a pause. */
    private var startedAt = 0L
    /** What was recorded before the last pause. */
    private var recordedBeforeMs = 0L

    /** A recording is open; it may be paused. */
    val isRecording: Boolean get() = recorder != null

    var isPaused = false
        private set

    /** How much was recorded so far, in milliseconds. Time spent paused is not counted. */
    val elapsedMs: Long
        get() = when {
            !isRecording -> 0L
            isPaused -> recordedBeforeMs
            else -> recordedBeforeMs + SystemClock.elapsedRealtime() - startedAt
        }

    /**
     * Starts recording into [file]. [onLimitReached] is called on the calling
     * thread's looper when [MAX_DURATION_MS] is reached; the recording has to be
     * stopped then. Returns `false` if the microphone could not be opened.
     */
    fun start(file: File, onLimitReached: () -> Unit): Boolean {
        if (isRecording) return false
        val newRecorder = createRecorder()
        return try {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(SAMPLING_RATE)
                setAudioEncodingBitRate(BIT_RATE)
                setMaxDuration(MAX_DURATION_MS)
                setOutputFile(file.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onLimitReached()
                }
                prepare()
                start()
            }
            recorder = newRecorder
            recordedBeforeMs = 0L
            isPaused = false
            startedAt = SystemClock.elapsedRealtime()
            true
        } catch (e: IOException) {
            newRecorder.release()
            false
        } catch (e: RuntimeException) {
            // The microphone is in use by another app, or the permission is missing.
            newRecorder.release()
            false
        }
    }

    /** Stops listening and keeps the file open; [resume] goes on in the same file. Returns whether it is paused now. */
    fun pause(): Boolean {
        val current = recorder ?: return false
        if (isPaused) return true
        return try {
            current.pause()
            recordedBeforeMs += SystemClock.elapsedRealtime() - startedAt
            isPaused = true
            true
        } catch (e: RuntimeException) {
            false
        }
    }

    /** Goes on after [pause]. Returns whether it is recording now. */
    fun resume(): Boolean {
        val current = recorder ?: return false
        if (!isPaused) return true
        return try {
            current.resume()
            startedAt = SystemClock.elapsedRealtime()
            isPaused = false
            true
        } catch (e: RuntimeException) {
            // The microphone was taken by another app in the meantime.
            false
        }
    }

    /**
     * Stops and closes the file. Returns the recording's length in milliseconds,
     * or `null` if nothing usable was recorded (stopped right after the start);
     * the file is then not a valid recording.
     */
    fun stop(): Long? {
        val current = recorder ?: return null
        val duration = elapsedMs
        recorder = null
        isPaused = false
        return try {
            current.stop()
            duration
        } catch (e: RuntimeException) {
            null
        } finally {
            current.release()
        }
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()

    companion object {
        const val MAX_DURATION_MS = 30 * 60 * 1000
        private const val SAMPLING_RATE = 44_100
        private const val BIT_RATE = 64_000
    }
}
