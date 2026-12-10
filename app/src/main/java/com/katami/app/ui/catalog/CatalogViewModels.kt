package com.katami.app.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.local.entity.Node
import com.katami.app.data.repository.NodeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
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

class NodeDetailViewModel(repository: NodeRepository, id: Long) : ViewModel() {
    val state = repository.observe(id).asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)
}

private fun <T> Flow<T>.asLoadState(): Flow<LoadState<T>> =
    map<T, LoadState<T>> { LoadState.Data(it) }.catch { emit(LoadState.Failed) }
