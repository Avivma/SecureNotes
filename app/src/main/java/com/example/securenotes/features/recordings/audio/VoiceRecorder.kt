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
    private var startedAt = 0L

    val isRecording: Boolean get() = recorder != null

    /** How long the current recording runs, in milliseconds. */
    val elapsedMs: Long get() = if (isRecording) SystemClock.elapsedRealtime() - startedAt else 0L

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

    /**
     * Stops and closes the file. Returns the recording's length in milliseconds,
     * or `null` if nothing usable was recorded (stopped right after the start);
     * the file is then not a valid recording.
     */
    fun stop(): Long? {
        val current = recorder ?: return null
        val duration = elapsedMs
        recorder = null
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
