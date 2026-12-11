package com.katami.app.ui.catalog

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.entity.Node
import com.katami.app.data.photo.PhotoStorage
import com.katami.app.data.repository.NodeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class EditorError { TITLE, YEAR, OWNER_YEAR, PHOTO, CAMERA, SAVE, REPLACE_MARKED_PHOTO }

data class NodeEditorState(
    val title: String = "",
    val year: String = "",
    val origin: String = "",
    val ownerId: Long? = null,
    val ownerFrom: String = "",
    val photoUri: String? = null,
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val photoBusy: Boolean = false,
    val saving: Boolean = false,
    val savedId: Long? = null,
    val error: EditorError? = null
) {
    val canEdit get() = !loading && !loadFailed && !saving && savedId == null
}

class NodeEditorViewModel(
    private val repository: NodeRepository,
    private val photos: PhotoStorage,
    private val voices: VoiceStorage,
    private val savedState: SavedStateHandle,
    private val id: Long
) : ViewModel() {
    private var original: Node? = null
    private var draftPhoto: String? = savedState["draftPhoto"]
    private var capture: String? = savedState["capture"]
    private val _state = MutableStateFlow(NodeEditorState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                original = if (id == 0L) null else checkNotNull(repository.find(id))
                _state.update {
                    it.copy(
                        title = savedState["title"] ?: original?.title.orEmpty(),
                        year = savedState["year"] ?: original?.year?.toString().orEmpty(),
                        origin = savedState["origin"] ?: original?.origin.orEmpty(),
                        ownerId = savedState["ownerId"],
                        ownerFrom = savedState["ownerFrom"] ?: "",
                        photoUri = draftPhoto ?: original?.photoUri,
                        loading = false
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, loadFailed = true) }
            }
        }
    }

    fun setTitle(value: String) {
        savedState["title"] = value
        _state.update { it.copy(title = value, error = it.error.takeUnless { it == EditorError.TITLE }) }
    }

    fun setYear(value: String) {
        savedState["year"] = value
        _state.update { it.copy(year = value, error = it.error.takeUnless { it == EditorError.YEAR }) }
    }

    fun setOrigin(value: String) {
        savedState["origin"] = value
        _state.update { it.copy(origin = value) }
    }

    fun setOwner(ownerId: Long?) {
        savedState["ownerId"] = ownerId
        _state.update { it.copy(ownerId = ownerId, error = it.error.takeUnless { it == EditorError.OWNER_YEAR }) }
    }

    fun setOwnerFrom(value: String) {
        savedState["ownerFrom"] = value
        _state.update { it.copy(ownerFrom = value, error = it.error.takeUnless { it == EditorError.OWNER_YEAR }) }
    }

    fun pickPhoto(uri: Uri?) {
        if (uri != null) importPhoto(uri)
    }

    fun prepareCamera(): Uri? {
        return try {
            val name = photos.newCapture()
            capture = name
            savedState["capture"] = name
            photos.captureUri(name)
        } catch (_: Exception) {
            cameraUnavailable()
            null
        }
    }

    fun cameraResult(success: Boolean) {
        val name = capture ?: return
        capture = null
        savedState.remove<String>("capture")
        if (success) importPhoto(photos.captureUri(name), name)
        else photos.discardCapture(name)
    }

    fun cameraUnavailable() {
        cameraResult(false)
        _state.update { it.copy(error = EditorError.CAMERA) }
    }

    fun pickerUnavailable() {
        _state.update { it.copy(error = EditorError.PHOTO) }
    }

    private fun importPhoto(source: Uri, captureName: String? = null) {
        val destination = photos.newDraftUri()
        _state.update { it.copy(photoBusy = true, error = null) }
        viewModelScope.launch {
            var accepted = false
            try {
                photos.copyToDraft(source, destination)
                val previous = draftPhoto
                draftPhoto = destination.toString()
                savedState["draftPhoto"] = draftPhoto
                _state.update { it.copy(photoUri = draftPhoto) }
                accepted = true
                previous?.let(photos::discardDraft)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update { it.copy(error = EditorError.PHOTO) }
            } finally {
                if (!accepted) photos.discardDraft(destination.toString())
                captureName?.let(photos::discardCapture)
                _state.update { it.copy(photoBusy = false) }
            }
        }
    }

    fun cancelPhotoReplacement() {
        _state.update { it.copy(error = it.error.takeUnless { error -> error == EditorError.REPLACE_MARKED_PHOTO }) }
    }

    fun save(discardMarks: Boolean = false) {
        val current = state.value
        if (!current.canEdit || current.photoBusy) return

        val title = current.title.trim()
        val yearInput = current.year.trim()
        val year = yearInput.toIntOrNull()
        val thisYear = Calendar.getInstance().get(Calendar.YEAR)
        val ownerId = current.ownerId.takeIf { id == 0L }
        val ownerYear = current.ownerFrom.trim().ifBlank { yearInput }.toIntOrNull()
        val validationError = when {
            title.isEmpty() -> EditorError.TITLE
            yearInput.isNotEmpty() && (year == null || year !in 1..thisYear) -> EditorError.YEAR
            ownerId != null && (ownerYear == null || ownerYear !in 1..thisYear) -> EditorError.OWNER_YEAR
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        val node = Node(
            id = id,
            title = title,
            year = year,
            origin = current.origin.trim(),
            photoUri = current.photoUri,
            createdAt = original?.createdAt ?: System.currentTimeMillis()
        )
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            withContext(NonCancellable) {
                val draft = draftPhoto
                var archivedPhoto: String? = null
                val savedId = try {
                    archivedPhoto = draft?.let { photos.archiveDraft(it) }
                    val item = node.copy(photoUri = archivedPhoto ?: node.photoUri)
                    when {
                        id != 0L && draft != null -> {
                            val recordings = repository.replacePhoto(item, discardMarks)
                            if (recordings == null) {
                                archivedPhoto?.let(photos::discardPhoto)
                                _state.update { it.copy(saving = false, error = EditorError.REPLACE_MARKED_PHOTO) }
                                return@withContext
                            }
                            withContext(Dispatchers.IO) {
                                recordings.forEach { voices.findRecording(it)?.delete() }
                            }
                            id
                        }
                        ownerId != null -> repository.addWithOwner(item, ownerId, checkNotNull(ownerYear))
                        else -> repository.save(item)
                    }
                } catch (_: Exception) {
                    archivedPhoto?.let(photos::discardPhoto)
                    _state.update { it.copy(saving = false, error = EditorError.SAVE) }
                    return@withContext
                }

                if (draft != null) {
                    draftPhoto = null
                    savedState.remove<String>("draftPhoto")
                    withContext(Dispatchers.IO) {
                        photos.discardDraft(draft)
                        original?.photoUri?.let(photos::discardPhoto)
                    }
                }
                _state.update { it.copy(saving = false, savedId = savedId) }
            }
        }
    }

    override fun onCleared() {
        if (!state.value.saving) draftPhoto?.let(photos::discardDraft)
        capture?.let(photos::discardCapture)
    }
}
