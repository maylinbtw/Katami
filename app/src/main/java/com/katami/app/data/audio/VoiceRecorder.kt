package com.katami.app.data.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null

    fun start(file: File, onError: () -> Unit) {
        val session = newRecorder()
        recorder = session
        try {
            session.setOnErrorListener { failedSession, _, _ ->
                if (failedSession === recorder) {
                    release()
                    onError()
                }
            }
            session.setAudioSource(MediaRecorder.AudioSource.MIC)
            session.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            session.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            session.setOutputFile(file.path)
            session.prepare()
            session.start()
        } catch (error: Exception) {
            release()
            throw error
        }
    }

    fun finish() {
        val session = checkNotNull(recorder)
        try {
            session.stop()
        } finally {
            release()
        }
    }

    fun release() {
        val session = recorder ?: return
        recorder = null
        session.release()
    }

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
}
