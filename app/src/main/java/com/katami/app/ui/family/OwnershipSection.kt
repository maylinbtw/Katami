package com.katami.app.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.katami.app.R
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.repository.FamilyRepository
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.ArchiveField
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.components.TerminalWindow
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun OwnershipSection(nodeId: Long, repository: FamilyRepository, onOpenPerson: (Long) -> Unit) {
    val people by repository.people.collectAsStateWithLifecycle(initialValue = emptyList())
    val ownerships by repository.ownerships.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val periods = ownerships.filter { it.nodeId == nodeId }
    val peopleById = people.associateBy(Person::id)
    fun mutate(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                action()
                editingId = null
                removingId = null
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }

    TerminalWindow(stringResource(R.string.owner_title), Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (periods.isEmpty()) StatusText(R.string.owner_empty)
            for (period in periods) {
                val person = peopleById[period.personId] ?: continue
                TextButton(onClick = { onOpenPerson(person.id) }) { Text(person.name) }
                Text(ownershipLabel(period.fromYear, period.toYear), style = MaterialTheme.typography.labelMedium)
                period.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { failed = false; editingId = period.id }) { Text(stringResource(R.string.owner_edit)) }
                    TextButton(onClick = { failed = false; removingId = period.id }) { Text(stringResource(R.string.archive_delete)) }
                }
                HorizontalDivider()
            }
            if (people.isEmpty()) StatusText(R.string.owner_need_person)
            else TerminalAction(stringResource(R.string.owner_add), { failed = false; editingId = 0 },
                Modifier.fillMaxWidth(), glyph = ActionGlyph.ADD)
        }
    }
    if (editingId != null) {
        OwnershipDialog(nodeId, periods.firstOrNull { it.id == editingId }, people, busy, failed,
            { value -> mutate { repository.saveOwnership(value) } }, { editingId = null })
    }
    val removing = removingId
    if (removing != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) removingId = null },
            title = { Text(stringResource(R.string.owner_remove)) },
            text = { if (failed) StatusText(R.string.family_save_error) },
            confirmButton = {
                TextButton(onClick = { mutate { repository.removeOwnership(removing) } }, enabled = !busy) {
                    Text(stringResource(R.string.archive_delete))
                }
            },
            dismissButton = { TextButton(onClick = { removingId = null }, enabled = !busy) { Text(stringResource(R.string.archive_cancel)) } }
        )
    }
}

@Composable
private fun OwnershipDialog(
    nodeId: Long, original: Ownership?, people: List<Person>, busy: Boolean, failed: Boolean,
    onSave: (Ownership) -> Unit, onDismiss: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(original?.personId) }
    var from by rememberSaveable { mutableStateOf(original?.fromYear?.toString().orEmpty()) }
    var to by rememberSaveable { mutableStateOf(original?.toYear?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf(original?.note.orEmpty()) }
    val maxYear = Calendar.getInstance().get(Calendar.YEAR)
    val fromYear = from.trim().toIntOrNull()
    val toYear = to.trim().toIntOrNull()
    val valid = fromYear != null && fromYear in 1..maxYear &&
        (to.isBlank() || toYear != null && toYear in fromYear..maxYear)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(if (original == null) R.string.owner_add else R.string.owner_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PersonPicker(stringResource(R.string.family_select), people, selected, { selected = it }, allowNone = false)
                ArchiveField(stringResource(R.string.owner_from), from, { from = it }, number = true)
                ArchiveField(stringResource(R.string.owner_to), to, { to = it }, number = true)
                ArchiveField(stringResource(R.string.owner_note), note, { note = it })
                if ((from.isNotBlank() || to.isNotBlank()) && !valid) StatusText(R.string.owner_invalid_years)
                if (failed) StatusText(R.string.family_save_error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected != null && valid && !busy,
                onClick = {
                    onSave(Ownership(original?.id ?: 0, nodeId, checkNotNull(selected), checkNotNull(fromYear),
                        toYear, note.trim().ifEmpty { null }))
                }
            ) { Text(stringResource(R.string.archive_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.archive_cancel)) } }
    )
}
