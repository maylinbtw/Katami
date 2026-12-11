package com.katami.app.ui.transfer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.transfer.ArchiveRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class TransferOperation { PDF, EXPORT_ITEM, IMPORT_ITEM, BACKUP, RESTORE }

internal sealed interface TransferState {
    data object Idle : TransferState
    data object Working : TransferState
    data class Done(val operation: TransferOperation, val nodeId: Long? = null) : TransferState
    data class Failed(val operation: TransferOperation) : TransferState
}

internal class TransferViewModel(private val archive: ArchiveRepository) : ViewModel() {
    private val current = MutableStateFlow<TransferState>(TransferState.Idle)
    val state = current.asStateFlow()

    fun run(operation: TransferOperation, uri: Uri, nodeId: Long) {
        if (current.value == TransferState.Working) return
        current.value = TransferState.Working
        viewModelScope.launch {
            current.value = try {
                when (operation) {
                    TransferOperation.PDF -> archive.exportPdf(uri)
                    TransferOperation.EXPORT_ITEM -> archive.exportArchive(uri, nodeId)
                    TransferOperation.BACKUP -> archive.exportArchive(uri)
                    TransferOperation.RESTORE -> archive.importArchive(uri, backup = true)
                    TransferOperation.IMPORT_ITEM -> {
                        val imported = checkNotNull(archive.importArchive(uri, backup = false))
                        current.value = TransferState.Done(operation, imported)
                        return@launch
                    }
                }
                TransferState.Done(operation)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                TransferState.Failed(operation)
            }
        }
    }
}
