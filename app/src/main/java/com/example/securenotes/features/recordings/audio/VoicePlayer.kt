package com.example.securenotes.features.recordings.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import java.io.IOException
import javax.inject.Inject

/** Plays one recording at a time. Use from the main thread. */
class VoicePlayer @Inject constructor() {
    private var player: MediaPlayer? = null

    val isPlaying: Boolean get() = player != null

    /** Milliseconds played so far of the current recording. */
    val positionMs: Long get() = try {
        player?.currentPosition?.toLong() ?: 0L
    } catch (e: IllegalStateException) {
        0L
    }

    /**
     * Plays [file] from its start, replacing whatever was playing. [onFinished]
     * is called when it reaches the end. Returns `false` if the file cannot be played.
     */
    fun play(file: File, onFinished: () -> Unit): Boolean {
        stop()
        val newPlayer = MediaPlayer()
        return try {
            newPlayer.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onFinished()
                }
                prepare()
                start()
            }
            player = newPlayer
            true
        } catch (e: IOException) {
            newPlayer.release()
            false
        } catch (e: RuntimeException) {
            newPlayer.release()
            false
        }
    }

    fun stop() {
        val current = player ?: return
        player = null
        try {
            current.stop()
        } catch (e: IllegalStateException) {
            // It was not playing yet; releasing is enough.
        }
        current.release()
    }
}
