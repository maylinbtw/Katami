package com.katami.app.ui.transfer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.katami.app.R
import com.katami.app.ui.catalog.ScreenHeading
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.TerminalAction

@Composable
internal fun TransferScreen(nodeId: Long, model: TransferViewModel, onBack: () -> Unit, onOpenItem: (Long) -> Unit) {
    val current by model.state.collectAsStateWithLifecycle()
    val working = current == TransferState.Working
    var expected by rememberSaveable { mutableStateOf<TransferOperation?>(null) }
    var restoreUri by rememberSaveable { mutableStateOf<String?>(null) }
    val createPackage = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val operation = expected
        expected = null
        if (uri != null && operation != null) model.run(operation, uri, nodeId)
    }
    val createPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) model.run(TransferOperation.PDF, uri, nodeId)
    }
    val openPackage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val operation = expected
        expected = null
        if (uri != null && operation != null) {
            if (operation == TransferOperation.RESTORE) restoreUri = uri.toString()
            else model.run(operation, uri, nodeId)
        }
    }
    val cardFile = stringResource(R.string.transfer_item_filename, nodeId)
    val backupFile = stringResource(R.string.transfer_backup_filename)
    val pdfFile = stringResource(R.string.transfer_pdf_filename)
    BackHandler(enabled = working) {}
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeading(stringResource(if (nodeId == 0L) R.string.transfer_title else R.string.transfer_export_item))
            if (nodeId == 0L) {
                TerminalAction(stringResource(R.string.transfer_export_pdf), { createPdf.launch(pdfFile) },
                    Modifier.fillMaxWidth(), enabled = !working)
                TerminalAction(stringResource(R.string.transfer_import_item), {
                    expected = TransferOperation.IMPORT_ITEM
                    openPackage.launch(arrayOf("*/*"))
                }, Modifier.fillMaxWidth(), enabled = !working)
                TerminalAction(stringResource(R.string.transfer_create_backup), {
                    expected = TransferOperation.BACKUP
                    createPackage.launch(backupFile)
                }, Modifier.fillMaxWidth(), enabled = !working)
                TerminalAction(stringResource(R.string.transfer_restore_backup), {
                    expected = TransferOperation.RESTORE
                    openPackage.launch(arrayOf("*/*"))
                }, Modifier.fillMaxWidth(), enabled = !working)
                StatusText(R.string.transfer_cloud_hint)
            } else {
                TerminalAction(stringResource(R.string.transfer_save_item), {
                    expected = TransferOperation.EXPORT_ITEM
                    createPackage.launch(cardFile)
                }, Modifier.fillMaxWidth(), enabled = !working)
            }
            when (val state = current) {
                TransferState.Idle -> Unit
                TransferState.Working -> StatusText(R.string.transfer_working)
                is TransferState.Failed -> StatusText(
                    when (state.operation) {
                        TransferOperation.IMPORT_ITEM, TransferOperation.RESTORE -> R.string.transfer_read_failed
                        else -> R.string.transfer_write_failed
                    }
                )
                is TransferState.Done -> {
                    StatusText(when (state.operation) {
                        TransferOperation.IMPORT_ITEM -> R.string.transfer_imported
                        TransferOperation.RESTORE -> R.string.transfer_restored
                        else -> R.string.transfer_saved
                    })
                    state.nodeId?.let {
                        TerminalAction(stringResource(R.string.transfer_open_item), { onOpenItem(it) }, Modifier.fillMaxWidth())
                    }
                }
            }
            TerminalAction(stringResource(R.string.back), onBack, Modifier.fillMaxWidth(), enabled = !working)
        }
    }
    val selected = restoreUri
    if (selected != null) AlertDialog(
        onDismissRequest = { restoreUri = null },
        title = { Text(stringResource(R.string.transfer_restore_backup)) },
        text = { Text(stringResource(R.string.transfer_restore_notice)) },
        confirmButton = {
            TextButton(onClick = {
                restoreUri = null
                model.run(TransferOperation.RESTORE, selected.toUri(), nodeId)
            }) { Text(stringResource(R.string.transfer_restore_action)) }
        },
        dismissButton = { TextButton(onClick = { restoreUri = null }) { Text(stringResource(R.string.archive_cancel)) } }
    )
}
