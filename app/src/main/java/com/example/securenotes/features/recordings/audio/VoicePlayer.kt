package com.example.securenotes.features.recordings.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import java.io.IOException
import javax.inject.Inject

/** Plays one recording at a time. Use from the main thread. */
class VoicePlayer @Inject constructor() {
    private var player: MediaPlayer? = null

    /** True while a recording is loaded, playing or paused. */
    val isPlaying: Boolean get() = player != null

    /** Milliseconds played so far of the current recording. */
    val positionMs: Long get() = try {
        player?.currentPosition?.toLong() ?: 0L
    } catch (e: IllegalStateException) {
        0L
    }

    /**
     * Plays [file] from [startAtMs], replacing whatever was playing; with
     * [paused] it is only made ready there, and [resume] starts it. [onFinished]
     * is called when it reaches the end. Returns `false` if the file cannot be played.
     */
    fun play(file: File, onFinished: () -> Unit, startAtMs: Long = 0L, paused: Boolean = false): Boolean {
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
                if (startAtMs > 0L) seekTo(startAtMs.toInt())
                if (!paused) start()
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

    /** Holds the playing where it is. */
    fun pause() = ignoringBadState { player?.pause() }

    /** Goes on from where [pause] held it. */
    fun resume() = ignoringBadState { player?.start() }

    fun seekTo(positionMs: Long) = ignoringBadState { player?.seekTo(positionMs.toInt()) }

    private inline fun ignoringBadState(action: () -> Unit) {
        try {
            action()
        } catch (e: IllegalStateException) {
            // The player was let go meanwhile; there is nothing to act on.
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
