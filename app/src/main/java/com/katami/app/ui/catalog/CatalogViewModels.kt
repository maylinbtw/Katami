package com.katami.app.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.audio.VoicePlayer
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.entity.Log
import com.katami.app.data.repository.LogRepository
import com.katami.app.data.repository.NodeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Failed : LoadState<Nothing>
    data class Data<T>(val value: T) : LoadState<T>
}

class CatalogViewModel(repository: NodeRepository) : ViewModel() {
    val state = repository.observeAll().asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)
}

data class LogPlaybackState(val activeId: Long? = null, val failedId: Long? = null)

class NodeDetailViewModel(
    repository: NodeRepository,
    logs: LogRepository,
    private val voices: VoiceStorage,
    private val player: VoicePlayer,
    id: Long
) : ViewModel() {
    val state = repository.observe(id).asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    val records = logs.observeForNode(id).asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    private val _playback = MutableStateFlow(LogPlaybackState())
    val playback = _playback.asStateFlow()

    fun togglePlayback(log: Log) {
        val wasActive = playback.value.activeId == log.id
        stopPlayback()
        if (wasActive) return

        val file = log.voiceUri?.let(voices::findRecording)
        if (file == null) {
            _playback.value = LogPlaybackState(failedId = log.id)
            return
        }

        _playback.value = LogPlaybackState(activeId = log.id)
        player.play(file) { failed ->
            _playback.value = LogPlaybackState(failedId = log.id.takeIf { failed })
        }
    }

    fun stopPlayback() {
        player.stop()
        _playback.value = LogPlaybackState()
    }

    override fun onCleared() = stopPlayback()
}

internal fun <T> Flow<T>.asLoadState(): Flow<LoadState<T>> =
    map<T, LoadState<T>> { LoadState.Data(it) }.catch { emit(LoadState.Failed) }
