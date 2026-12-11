package com.katami.app.ui.logs

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.audio.VoicePlayer
import com.katami.app.data.audio.VoiceRecorder
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.entity.Log
import com.katami.app.data.repository.LogRepository
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LogEditorError { MICROPHONE, RECORD, MISSING_VOICE, PLAY, EMPTY, SAVE }

data class LogContent(val text: String, val voiceUri: String?, val personId: Long?)

data class LogEditorState(
    val text: String = "",
    val personId: Long? = null,
    val hasVoice: Boolean = false,
    val recording: Boolean = false,
    val elapsedSeconds: Long = 0,
    val previewPlaying: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: LogEditorError? = null
) {
    val canEdit get() = !saving && !saved
}

class LogEditorViewModel(
    private val voices: VoiceStorage,
    private val recorder: VoiceRecorder,
    private val player: VoicePlayer,
    private val savedState: SavedStateHandle,
    private val requireVoiceAndText: Boolean = false,
    private val persist: suspend (LogContent) -> Unit
) : ViewModel() {
    constructor(
        logs: LogRepository,
        voices: VoiceStorage,
        recorder: VoiceRecorder,
        player: VoicePlayer,
        savedState: SavedStateHandle,
        nodeId: Long
    ) : this(voices, recorder, player, savedState, persist = { content ->
        logs.add(Log(nodeId = nodeId, personId = content.personId, text = content.text, voiceUri = content.voiceUri))
    })

    private var draft = savedState.get<String>("voiceUri")?.let(voices::findDraft)
    private var capture: File? = null
    private var timer: Job? = null
    private val _state = MutableStateFlow(
        LogEditorState(
            text = savedState["text"] ?: "",
            personId = savedState["personId"],
            hasVoice = draft != null,
            saved = savedState["saved"] ?: false,
            error = LogEditorError.MISSING_VOICE.takeIf {
                savedState.get<String>("voiceUri") != null && draft == null
            }
        )
    )
    val state = _state.asStateFlow()

    fun setText(text: String) {
        savedState["text"] = text
        _state.update {
            it.copy(text = text, error = it.error.takeUnless { error -> error == LogEditorError.EMPTY })
        }
    }

    fun setNarrator(id: Long?) {
        savedState["personId"] = id
        _state.update { it.copy(personId = id) }
    }

    fun microphoneResult(granted: Boolean) {
        if (!state.value.canEdit || state.value.recording) return
        if (!granted) {
            _state.update { it.copy(error = LogEditorError.MICROPHONE) }
            return
        }

        stopPreview()
        val file = try {
            voices.createDraft()
        } catch (_: Exception) {
            _state.update { it.copy(error = LogEditorError.RECORD) }
            return
        }
        try {
            recorder.start(file) { recordingFailed(file) }
        } catch (_: SecurityException) {
            file.delete()
            _state.update { it.copy(error = LogEditorError.MICROPHONE) }
            return
        } catch (_: Exception) {
            recordingFailed(file)
            return
        }

        capture = file
        val startedAt = SystemClock.elapsedRealtime()
        _state.update { it.copy(recording = true, elapsedSeconds = 0, error = null) }
        timer = viewModelScope.launch {
            while (true) {
                val elapsed = (SystemClock.elapsedRealtime() - startedAt) / 1_000
                _state.update { it.copy(elapsedSeconds = elapsed) }
                delay(1.seconds)
            }
        }
    }

    fun finishRecording() {
        val file = capture ?: return
        try {
            recorder.finish()
            check(file.length() > 0)
        } catch (_: RuntimeException) {
            recordingFailed(file)
            return
        }
        capture = null
        timer?.cancel()
        draft?.delete()
        draft = file
        savedState["voiceUri"] = Uri.fromFile(file).toString()
        _state.update { it.copy(recording = false, hasVoice = true, error = null) }
    }

    private fun recordingFailed(file: File) {
        capture = null
        timer?.cancel()
        file.delete()
        _state.update { it.copy(recording = false, error = LogEditorError.RECORD) }
    }

    fun togglePreview() {
        val current = state.value
        if (!current.canEdit || current.recording) return
        if (current.previewPlaying) {
            stopPreview()
            return
        }

        val file = draft ?: return
        if (!file.isFile || file.length() == 0L) {
            removeDraft()
            _state.update { it.copy(error = LogEditorError.MISSING_VOICE) }
            return
        }

        _state.update { it.copy(previewPlaying = true, error = null) }
        player.play(file) { failed ->
            _state.update { it.copy(previewPlaying = false, error = LogEditorError.PLAY.takeIf { failed }) }
        }
    }

    fun removeDraft() {
        if (!state.value.canEdit || state.value.recording) return
        stopPreview()
        clearDraft()
        _state.update { it.copy(hasVoice = false, error = null) }
    }

    fun save() {
        val current = state.value
        if (!current.canEdit || current.recording) return

        val text = current.text.trim()
        val voice = draft
        if (voice != null && (!voice.isFile || voice.length() == 0L)) {
            removeDraft()
            _state.update { it.copy(error = LogEditorError.MISSING_VOICE) }
            return
        }
        if (if (requireVoiceAndText) text.isEmpty() || voice == null else text.isEmpty() && voice == null) {
            _state.update { it.copy(error = LogEditorError.EMPTY) }
            return
        }

        stopPreview()
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            withContext(NonCancellable) {
                var recordingUri: String? = null
                try {
                    recordingUri = voice?.let { voices.archive(it) }
                    persist(LogContent(text, recordingUri, current.personId))
                } catch (_: Exception) {
                    withContext(Dispatchers.IO) {
                        recordingUri?.let(voices::findRecording)?.delete()
                    }
                    _state.update { it.copy(saving = false, error = LogEditorError.SAVE) }
                    return@withContext
                }

                savedState["saved"] = true
                clearDraft()
                _state.update { it.copy(saving = false, saved = true, hasVoice = false) }
            }
        }
    }

    fun onHidden() {
        finishRecording()
        stopPreview()
    }

    private fun stopPreview() {
        player.stop()
        _state.update { it.copy(previewPlaying = false) }
    }

    private fun clearDraft() {
        draft?.delete()
        draft = null
        savedState.remove<String>("voiceUri")
    }

    override fun onCleared() {
        recorder.release()
        player.stop()
        timer?.cancel()
        capture?.delete()
        if (!state.value.saving) clearDraft()
    }
}
