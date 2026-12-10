package com.katami.app.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import java.io.File

class VoicePlayer(context: Context) {
    private val audioManager = checkNotNull(context.getSystemService(AudioManager::class.java))
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private var focusRequest: AudioFocusRequest? = null
    private var player: MediaPlayer? = null

    fun play(file: File, onFinished: (failed: Boolean) -> Unit) {
        stop()

        val session = try {
            MediaPlayer()
        } catch (_: RuntimeException) {
            onFinished(true)
            return
        }
        player = session
        fun finish(failed: Boolean) {
            if (player !== session) return
            stop()
            onFinished(failed)
        }

        try {
            session.setAudioAttributes(attributes)
            session.setDataSource(file.path)
            session.setOnCompletionListener { finish(false) }
            session.setOnErrorListener { _, _, _ ->
                finish(true)
                true
            }
            session.setOnPreparedListener {
                if (player === session) {
                    try {
                        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                            .setAudioAttributes(attributes)
                            .setOnAudioFocusChangeListener { change ->
                                if (change < 0) finish(false)
                            }
                            .build()
                        if (audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                            focusRequest = request
                            session.start()
                        } else {
                            finish(true)
                        }
                    } catch (_: RuntimeException) {
                        finish(true)
                    }
                }
            }
            session.prepareAsync()
        } catch (_: Exception) {
            finish(true)
        }
    }

    fun stop() {
        val session = player
        player = null
        session?.release()
        focusRequest?.let(audioManager::abandonAudioFocusRequest)
        focusRequest = null
    }
}
