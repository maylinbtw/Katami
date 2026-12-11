package com.katami.app.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import com.katami.app.data.repository.FamilyConnection
import com.katami.app.ui.components.ArchiveField
import com.katami.app.ui.components.ArchivePicker
import java.util.Calendar

@Composable
internal fun PersonPicker(
    label: String,
    people: List<Person>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    onAdd: (() -> Unit)? = null,
    allowNone: Boolean = true
) {
    val unspecified = stringResource(R.string.archive_person_none)
    val choose = stringResource(R.string.family_select)
    val addLabel = stringResource(R.string.family_new_person)
    val names = people.associate { it.id to it.name }
    val options = buildList {
        if (allowNone) add(null)
        addAll(people.map(Person::id))
        if (onAdd != null) add(0L)
    }
    ArchivePicker(
        label,
        selected?.let(names::get) ?: if (allowNone) unspecified else choose,
        options,
        optionLabel = { id -> if (id == 0L) addLabel else id?.let(names::get) ?: unspecified }
    ) { id ->
        if (id == 0L) onAdd?.invoke() else onSelect(id)
    }
}

@Composable
internal fun PersonFormDialog(
    archive: FamilyArchive,
    editing: Person?,
    initialAnchor: Long?,
    initialConnection: FamilyConnection?,
    initialGender: String?,
    operation: FamilyOperation,
    onSave: (Person, Long?, FamilyConnection?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    var year by rememberSaveable { mutableStateOf(editing?.birthYear?.toString().orEmpty()) }
    var gender by rememberSaveable { mutableStateOf(editing?.gender ?: initialGender) }
    var anchor by rememberSaveable { mutableStateOf(initialAnchor ?: archive.people.firstOrNull { it.isMe }?.id) }
    var connection by rememberSaveable { mutableStateOf(initialConnection ?: FamilyConnection.PARENT) }
    val root = archive.people.none { it.isMe }
    val addingRelative = !root && editing == null
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val birthYear = year.trim().toIntOrNull()
    val valid = name.isNotBlank() && (year.isBlank() || birthYear != null && birthYear in 1..currentYear)
    val busy = operation == FamilyOperation.BUSY
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(if (root) R.string.family_setup else if (editing == null) R.string.family_add else R.string.family_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArchiveField(stringResource(R.string.family_name), name, { name = it })
                ArchiveField(stringResource(R.string.family_birth), year, { year = it }, number = true)
                ArchivePicker(stringResource(R.string.family_gender), genderLabel(gender), listOf(null, MALE, FEMALE),
                    optionLabel = { genderLabel(it) }, onSelect = { gender = it })
                if (addingRelative) {
                    PersonPicker(stringResource(R.string.family_for), archive.people, anchor, { anchor = it }, allowNone = false)
                    ConnectionPicker(connection) { connection = it }
                    val relativeTo = anchor
                    if (relativeTo != null) {
                        val candidate = Person(-1, name, birthYear, gender = gender)
                        val link = when (connection) {
                            FamilyConnection.PARENT -> PersonLink(personId = candidate.id, relatedPersonId = relativeTo, type = PersonLink.PARENT)
                            FamilyConnection.CHILD -> PersonLink(personId = relativeTo, relatedPersonId = candidate.id, type = PersonLink.PARENT)
                            FamilyConnection.SPOUSE -> PersonLink(personId = relativeTo, relatedPersonId = candidate.id, type = PersonLink.SPOUSE)
                        }
                        val preview = kinship(candidate, archive.people + candidate, archive.links + link)
                        Text(
                            if (preview == null) stringResource(R.string.family_connect_hint)
                            else stringResource(R.string.family_preview, preview.label()),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                FamilyError(operation)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !busy && (!addingRelative || anchor != null),
                onClick = {
                    onSave(
                        Person(editing?.id ?: 0, name.trim(), birthYear, editing?.isMe ?: root, editing?.relation, gender),
                        anchor,
                        connection.takeIf { addingRelative }
                    )
                }
            ) { Text(stringResource(R.string.archive_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.archive_cancel)) } }
    )
}

@Composable
internal fun ConnectPersonDialog(
    archive: FamilyArchive,
    person: Person,
    operation: FamilyOperation,
    onConnect: (Long, FamilyConnection) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var connection by rememberSaveable { mutableStateOf(FamilyConnection.PARENT) }
    val busy = operation == FamilyOperation.BUSY
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.family_link)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PersonPicker(stringResource(R.string.family_select), archive.people.filter { it.id != person.id },
                    selected, { selected = it }, allowNone = false)
                ConnectionPicker(connection) { connection = it }
                FamilyError(operation)
            }
        },
        confirmButton = {
            TextButton(onClick = { selected?.let { onConnect(it, connection) } }, enabled = selected != null && !busy) {
                Text(stringResource(R.string.archive_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.archive_cancel)) } }
    )
}

@Composable
internal fun FamilyError(operation: FamilyOperation) {
    val id = when (operation) {
        FamilyOperation.INVALID -> R.string.family_invalid
        FamilyOperation.FAILED -> R.string.family_save_error
        else -> null
    }
    if (id != null) Text(stringResource(id), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ConnectionPicker(selected: FamilyConnection, onSelect: (FamilyConnection) -> Unit) {
    ArchivePicker(stringResource(R.string.family_connection), connectionLabel(selected),
        FamilyConnection.entries, optionLabel = { connectionLabel(it) }, onSelect = onSelect)
}

@Composable
internal fun connectionLabel(connection: FamilyConnection): String = stringResource(when (connection) {
    FamilyConnection.PARENT -> R.string.family_parent
    FamilyConnection.CHILD -> R.string.family_child
    FamilyConnection.SPOUSE -> R.string.family_spouse
})

@Composable
private fun genderLabel(gender: String?): String = stringResource(when (gender) {
    MALE -> R.string.family_gender_male
    FEMALE -> R.string.family_gender_female
    else -> R.string.family_gender_none
})
