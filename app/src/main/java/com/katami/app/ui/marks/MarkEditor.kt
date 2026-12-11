package com.katami.app.ui.marks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.katami.app.R
import com.katami.app.data.local.entity.PhotoMark
import com.katami.app.di.AppContainer
import com.katami.app.ui.logs.LogEditorScreen
import com.katami.app.ui.logs.LogEditorViewModel

@Composable
internal fun MarkEditor(container: AppContainer, nodeId: Long, x: Float, y: Float, onBack: () -> Unit) {
    val model = viewModel<LogEditorViewModel> {
        LogEditorViewModel(container.voices, container.createVoiceRecorder(), container.createVoicePlayer(),
            createSavedStateHandle(), requireVoiceAndText = true) { content ->
            container.marks.add(PhotoMark(nodeId = nodeId, x = x, y = y, label = content.text, voiceUri = checkNotNull(content.voiceUri)))
        }
    }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.onHidden() }
    LaunchedEffect(state.saved) { if (state.saved) onBack() }
    LogEditorScreen(state, model, onBack, title = R.string.mark_new, label = R.string.mark_label,
        saveLabel = R.string.mark_save, emptyError = R.string.mark_empty)
}
