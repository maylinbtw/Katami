package com.katami.app.ui.logs

import android.Manifest
import android.content.pm.PackageManager
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.katami.app.R
import com.katami.app.ui.catalog.ScreenHeading
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.TerminalAction

@Composable
fun LogEditorScreen(
    state: LogEditorState,
    model: LogEditorViewModel,
    onBack: () -> Unit,
    @StringRes title: Int = R.string.new_log_title,
    @StringRes label: Int = R.string.log_text,
    @StringRes saveLabel: Int = R.string.save_log,
    @StringRes emptyError: Int = R.string.log_empty_error,
    introduction: @Composable () -> Unit = {},
    extraActions: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val microphone = Manifest.permission.RECORD_AUDIO
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        model::microphoneResult
    )
    val onRecord = {
        when {
            state.recording -> model.finishRecording()
            ContextCompat.checkSelfPermission(context, microphone) == PackageManager.PERMISSION_GRANTED ->
                model.microphoneResult(true)
            else -> permission.launch(microphone)
        }
    }
    BackHandler(enabled = state.recording || !state.canEdit) {
        if (state.recording) model.finishRecording()
    }

    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScreenHeading(stringResource(title), modifier = Modifier.weight(1f))
                TerminalAction(
                    stringResource(R.string.back),
                    onBack,
                    Modifier.widthIn(max = 95.dp),
                    enabled = state.canEdit && !state.recording
                )
            }

            LogEditorFields(
                state,
                model,
                onRecord,
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                label,
                emptyError,
                introduction
            )
            extraActions()
            TerminalAction(
                stringResource(if (state.saving) R.string.saving_item else saveLabel),
                model::save,
                Modifier.fillMaxWidth(),
                enabled = state.canEdit && !state.recording,
                primary = true,
                glyph = ActionGlyph.NEXT
            )
        }
    }
}

@Composable
private fun LogEditorFields(
    state: LogEditorState,
    model: LogEditorViewModel,
    onRecord: () -> Unit,
    modifier: Modifier,
    @StringRes label: Int,
    @StringRes emptyError: Int,
    introduction: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        introduction()
        TextField(
            value = state.text,
            onValueChange = model::setText,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.canEdit,
            label = { Text(stringResource(label), style = MaterialTheme.typography.labelMedium) },
            textStyle = MaterialTheme.typography.bodyMedium,
            minLines = 4,
            maxLines = 8,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface
            )
        )

        val recordLabel = when {
            state.recording -> R.string.stop_recording
            state.hasVoice -> R.string.rerecord_voice
            else -> R.string.record_voice
        }
        TerminalAction(
            stringResource(recordLabel),
            onRecord,
            Modifier.fillMaxWidth(),
            enabled = state.canEdit
        )

        if (state.recording) {
            Text(
                stringResource(R.string.recording_time, DateUtils.formatElapsedTime(state.elapsedSeconds)),
                Modifier.fillMaxWidth().background(colors.errorContainer).padding(12.dp),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onErrorContainer
            )
        }
        if (state.hasVoice && !state.recording) {
            TerminalAction(
                stringResource(if (state.previewPlaying) R.string.stop_voice else R.string.play_voice),
                model::togglePreview,
                Modifier.fillMaxWidth(),
                enabled = state.canEdit,
                primary = state.previewPlaying
            )
            TerminalAction(
                stringResource(R.string.remove_voice_draft),
                model::removeDraft,
                Modifier.fillMaxWidth(),
                enabled = state.canEdit
            )
        }

        val message = when (state.error) {
            LogEditorError.MICROPHONE -> R.string.microphone_denied
            LogEditorError.RECORD -> R.string.voice_record_error
            LogEditorError.MISSING_VOICE -> R.string.voice_draft_missing
            LogEditorError.PLAY -> R.string.voice_play_error
            LogEditorError.EMPTY -> emptyError
            LogEditorError.SAVE -> R.string.log_save_error
            null -> null
        }
        message?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = colors.error)
        }
    }
}
