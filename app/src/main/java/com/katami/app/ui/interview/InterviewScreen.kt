package com.katami.app.ui.interview

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.katami.app.R
import com.katami.app.data.local.entity.Log
import com.katami.app.di.AppContainer
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.family.FamilyViewModel
import com.katami.app.ui.family.PersonSelection
import com.katami.app.ui.logs.LogEditorScreen
import com.katami.app.ui.logs.LogEditorViewModel

private val questions = listOf(
    R.string.interview_question_1, R.string.interview_question_2, R.string.interview_question_3,
    R.string.interview_question_4, R.string.interview_question_5, R.string.interview_question_6
)

@Composable
internal fun InterviewScreen(container: AppContainer, nodeId: Long, onBack: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var narrator by rememberSaveable { mutableStateOf<Long?>(null) }
    val question = stringResource(questions[step])
    val family = viewModel<FamilyViewModel> { FamilyViewModel(container.family, container.nodes, container.logs) }
    val editor = viewModel<LogEditorViewModel>(key = "interview-$step") {
        LogEditorViewModel(container.voices, container.createVoiceRecorder(), container.createVoicePlayer(),
            createSavedStateHandle()) { content ->
            container.logs.add(Log(nodeId = nodeId, personId = content.personId, question = question,
                text = content.text, voiceUri = content.voiceUri))
        }
    }
    val state by editor.state.collectAsStateWithLifecycle()
    fun advance() {
        if (step == questions.lastIndex) onBack() else step++
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { editor.onHidden() }
    LaunchedEffect(editor, narrator) { editor.setNarrator(narrator) }
    LaunchedEffect(editor, state.saved) { if (state.saved) advance() }
    key(step) {
        LogEditorScreen(
            state, editor, onBack, title = R.string.interview_title,
            saveLabel = if (step == questions.lastIndex) R.string.interview_finish else R.string.interview_next,
            introduction = {
                Text(stringResource(R.string.interview_progress, step + 1, questions.size), style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(progress = { (step + 1f) / questions.size }, modifier = Modifier.fillMaxWidth())
                Text(question, style = MaterialTheme.typography.titleLarge)
                PersonSelection(stringResource(R.string.log_narrator), family, narrator) {
                    narrator = it
                    editor.setNarrator(it)
                }
            },
            extraActions = {
                TerminalAction(
                    stringResource(R.string.interview_skip),
                    {
                        if (editor.state.value.canEdit && !editor.state.value.recording) {
                            editor.removeDraft()
                            advance()
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = state.canEdit && !state.recording
                )
            }
        )
    }
}
