package com.katami.app.ui.catalog

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.ItemPhoto
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.components.ArchiveField
import com.katami.app.ui.family.FamilyViewModel
import com.katami.app.ui.family.PersonSelection

@Composable
internal fun NodeEditorScreen(
    editing: Boolean,
    state: NodeEditorState,
    model: NodeEditorViewModel,
    family: FamilyViewModel,
    onBack: () -> Unit
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), model::pickPhoto)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), model::cameraResult)
    BackHandler(enabled = state.saving) {}
    if (state.error == EditorError.REPLACE_MARKED_PHOTO) {
        AlertDialog(
            onDismissRequest = model::cancelPhotoReplacement,
            title = { Text(stringResource(R.string.mark_replace_photo)) },
            text = { Text(stringResource(R.string.mark_replace_notice)) },
            confirmButton = {
                TextButton(onClick = { model.save(discardMarks = true) }) {
                    Text(stringResource(R.string.archive_save))
                }
            },
            dismissButton = {
                TextButton(onClick = model::cancelPhotoReplacement) {
                    Text(stringResource(R.string.archive_cancel))
                }
            }
        )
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
                ScreenHeading(
                    stringResource(if (editing) R.string.edit_item_title else R.string.new_item_title),
                    modifier = Modifier.weight(1f)
                )
                TerminalAction(
                    stringResource(R.string.back),
                    onBack,
                    Modifier.widthIn(max = 95.dp),
                    enabled = !state.saving && state.savedId == null
                )
            }

            when {
                state.loading -> StatusText(R.string.loading)
                state.loadFailed -> StatusText(R.string.item_load_error)
                else -> {
                    EditorFields(
                        state,
                        model,
                        editing,
                        family,
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        onPick = {
                            try {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } catch (_: ActivityNotFoundException) {
                                model.pickerUnavailable()
                            } catch (_: SecurityException) {
                                model.pickerUnavailable()
                            }
                        },
                        onCamera = {
                            model.prepareCamera()?.let { uri ->
                                try {
                                    camera.launch(uri)
                                } catch (_: ActivityNotFoundException) {
                                    model.cameraUnavailable()
                                } catch (_: SecurityException) {
                                    model.cameraUnavailable()
                                }
                            }
                        }
                    )
                    TerminalAction(
                        stringResource(if (state.saving) R.string.saving_item else R.string.save_item),
                        { model.save() },
                        Modifier.fillMaxWidth(),
                        enabled = state.canEdit && !state.photoBusy,
                        primary = true,
                        glyph = ActionGlyph.NEXT
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorFields(
    state: NodeEditorState,
    model: NodeEditorViewModel,
    editing: Boolean,
    family: FamilyViewModel,
    modifier: Modifier,
    onPick: () -> Unit,
    onCamera: () -> Unit
) {
    val error = state.error
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ItemPhoto(state.photoUri, Modifier.fillMaxWidth().aspectRatio(2f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val enabled = state.canEdit && !state.photoBusy
            TerminalAction(stringResource(R.string.open_gallery), onPick, Modifier.weight(1f), enabled = enabled)
            TerminalAction(stringResource(R.string.open_camera), onCamera, Modifier.weight(1f), enabled = enabled)
        }
        if (state.photoBusy) StatusText(R.string.loading_photo)
        when (error) {
            EditorError.PHOTO -> ErrorText(R.string.photo_error)
            EditorError.CAMERA -> ErrorText(R.string.camera_error)
            else -> Unit
        }

        EditorField(
            label = R.string.item_title,
            value = state.title,
            onValueChange = model::setTitle,
            enabled = state.canEdit,
            error = R.string.title_error.takeIf { error == EditorError.TITLE }
        )
        EditorField(
            label = R.string.item_year,
            value = state.year,
            onValueChange = model::setYear,
            enabled = state.canEdit,
            keyboardType = KeyboardType.Number,
            error = R.string.year_error.takeIf { error == EditorError.YEAR }
        )
        EditorField(
            label = R.string.item_origin,
            value = state.origin,
            onValueChange = model::setOrigin,
            enabled = state.canEdit,
            multiline = true
        )
        if (!editing) {
            PersonSelection(stringResource(R.string.owner_first), family, state.ownerId, model::setOwner)
            if (state.ownerId != null) {
                ArchiveField(stringResource(R.string.owner_from), state.ownerFrom, model::setOwnerFrom, number = true)
            }
            if (error == EditorError.OWNER_YEAR) ErrorText(R.string.owner_invalid_years)
        }
        if (error == EditorError.SAVE) ErrorText(R.string.save_error)
    }
}

@Composable
private fun EditorField(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    multiline: Boolean = false,
    @StringRes error: Int? = null
) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value,
        onValueChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyMedium,
        label = { Text(stringResource(label), style = MaterialTheme.typography.labelMedium) },
        isError = error != null,
        supportingText = error?.let { resource -> { ErrorText(resource) } },
        singleLine = !multiline,
        maxLines = if (multiline) 4 else 1,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (multiline) ImeAction.Default else ImeAction.Next
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface.copy(alpha = 0.62f),
            disabledContainerColor = colors.surface,
            errorContainerColor = colors.surface
        )
    )
}

@Composable
private fun ErrorText(@StringRes message: Int) {
    Text(stringResource(message), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
