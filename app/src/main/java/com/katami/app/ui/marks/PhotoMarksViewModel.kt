package com.katami.app.ui.marks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.R
import com.katami.app.data.audio.VoicePlayer
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.entity.PhotoMark
import com.katami.app.data.repository.PhotoMarkRepository
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.asLoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class PhotoMarksViewModel(
    private val repository: PhotoMarkRepository,
    private val voices: VoiceStorage,
    private val player: VoicePlayer,
    nodeId: Long
) : ViewModel() {
    val marks = repository.observe(nodeId).asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    private val active = MutableStateFlow<Long?>(null)
    val playing = active.asStateFlow()
    private val failure = MutableStateFlow<Int?>(null)
    val error = failure.asStateFlow()

    fun toggle(mark: PhotoMark) {
        val same = active.value == mark.id
        stop()
        failure.value = null
        if (same) return
        val file = voices.findRecording(mark.voiceUri)
        if (file == null) {
            failure.value = R.string.voice_play_error
            return
        }
        active.value = mark.id
        player.play(file) { failed ->
            active.value = null
            if (failed) failure.value = R.string.voice_play_error
        }
    }

    fun delete(mark: PhotoMark) {
        if (active.value == mark.id) stop()
        failure.value = null
        viewModelScope.launch {
            try {
                repository.remove(mark.id)
                withContext(Dispatchers.IO) { voices.findRecording(mark.voiceUri)?.delete() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failure.value = R.string.family_save_error
            }
        }
    }

    fun stop() {
        active.value = null
        player.stop()
    }

    override fun onCleared() = stop()
}
