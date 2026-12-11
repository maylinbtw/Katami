package com.katami.app.ui.family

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.katami.app.R
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import com.katami.app.data.repository.FamilyConnection
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.ScreenHeading
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.NodeListItem
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.components.TerminalWindow

@Composable
internal fun FamilyScreen(model: FamilyViewModel, onOpenPerson: (Long) -> Unit, onOpenItem: (Long) -> Unit) {
    val state by model.archive.collectAsStateWithLifecycle()
    val operation by model.operation.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var form by rememberSaveable { mutableStateOf<String?>(null) }
    var anchor by rememberSaveable { mutableStateOf<Long?>(null) }
    var gender by rememberSaveable { mutableStateOf<String?>(null) }
    var connection by rememberSaveable { mutableStateOf<FamilyConnection?>(null) }
    var setupShown by rememberSaveable { mutableStateOf(false) }

    fun openForm(mode: String, id: Long?, relation: FamilyConnection? = null, parentGender: String? = null) {
        model.clearOperation()
        form = mode
        anchor = id
        connection = relation
        gender = parentGender
    }

    LaunchedEffect(operation) {
        if (operation == FamilyOperation.SAVED) {
            if (form == "add") selectedId = model.savedPersonId
            form = null
            model.clearOperation()
        }
    }

    FamilyPage {
        ScreenHeading(stringResource(R.string.family_title), large = true)
        when (val current = state) {
            LoadState.Loading -> StatusText(R.string.loading)
            LoadState.Failed -> StatusText(R.string.family_load_error)
            is LoadState.Data -> {
                val archive = current.value
                val root = archive.people.firstOrNull { it.isMe }
                val selected = archive.people.firstOrNull { it.id == selectedId } ?: root
                LaunchedEffect(root?.id) {
                    if (root == null && !setupShown) {
                        setupShown = true
                        openForm("add", null)
                    }
                }
                FamilyTree(
                    archive,
                    selected?.id,
                    onSelect = { selectedId = it },
                    onMenu = { selectedId = it; openForm("menu", it) },
                    onAddParent = { id, parentGender -> openForm("add", id, FamilyConnection.PARENT, parentGender) }
                )
                if (root == null || archive.links.none { it.relatedPersonId == root.id && it.type == PersonLink.PARENT }) {
                    StatusText(R.string.family_empty_tree)
                }
                TerminalAction(
                    stringResource(if (root == null) R.string.family_setup else R.string.family_add),
                    { openForm("add", selected?.id) },
                    Modifier.fillMaxWidth(), primary = true, glyph = ActionGlyph.ADD
                )
                if (selected != null) {
                    TerminalWindow(selected.name, Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            kinship(selected, archive.people, archive.links)?.let { Text(it.label()) }
                            Text(stringResource(R.string.family_item_count, archive.ownerships.filter {
                                it.personId == selected.id
                            }.map { it.nodeId }.distinct().size))
                            TerminalAction(stringResource(R.string.family_open), { onOpenPerson(selected.id) }, Modifier.fillMaxWidth())
                            PersonRelations(selected.id, archive) { selectedId = it }
                            PersonItems(selected.id, archive, onOpenItem)
                        }
                    }
                }

                val person = archive.people.firstOrNull { it.id == anchor }
                val dismiss = { form = null; model.clearOperation() }
                when (form) {
                    "add", "edit" -> PersonFormDialog(
                        archive, person.takeIf { form == "edit" }, anchor, connection, gender,
                        operation, model::savePerson, dismiss
                    )
                    "link" -> if (person != null) ConnectPersonDialog(
                        archive, person, operation, { id, relation -> model.connect(person.id, id, relation) }, dismiss
                    )
                    "delete" -> if (person != null) AlertDialog(
                        onDismissRequest = dismiss,
                        title = { Text(stringResource(R.string.family_remove)) },
                        text = { Column { Text(stringResource(R.string.family_remove_notice)); FamilyError(operation) } },
                        confirmButton = {
                            TextButton(onClick = { model.deletePerson(person.id) }, enabled = operation != FamilyOperation.BUSY) {
                                Text(stringResource(R.string.archive_delete), color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.archive_cancel)) } }
                    )
                    "menu" -> if (person != null) AlertDialog(
                        onDismissRequest = dismiss,
                        title = { Text(person.name) },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TerminalAction(stringResource(R.string.family_open), { dismiss(); onOpenPerson(person.id) }, Modifier.fillMaxWidth())
                                TerminalAction(stringResource(R.string.family_edit), { openForm("edit", person.id) }, Modifier.fillMaxWidth())
                                TerminalAction(stringResource(R.string.family_add_parent), { openForm("add", person.id, FamilyConnection.PARENT) }, Modifier.fillMaxWidth())
                                TerminalAction(stringResource(R.string.family_add_child), { openForm("add", person.id, FamilyConnection.CHILD) }, Modifier.fillMaxWidth())
                                TerminalAction(stringResource(R.string.family_add_spouse), { openForm("add", person.id, FamilyConnection.SPOUSE) }, Modifier.fillMaxWidth())
                                if (archive.people.size > 1) TerminalAction(stringResource(R.string.family_link), { openForm("link", person.id) }, Modifier.fillMaxWidth())
                                if (!person.isMe) TerminalAction(stringResource(R.string.family_remove), { openForm("delete", person.id) }, Modifier.fillMaxWidth())
                            }
                        },
                        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.archive_cancel)) } }
                    )
                    else -> Unit
                }
            }
        }
    }
}

@Composable
internal fun PersonScreen(
    id: Long,
    model: FamilyViewModel,
    onBack: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    onOpenItem: (Long) -> Unit
) {
    val state by model.archive.collectAsStateWithLifecycle()
    FamilyPage {
        when (val current = state) {
            LoadState.Loading -> StatusText(R.string.loading)
            LoadState.Failed -> StatusText(R.string.family_load_error)
            is LoadState.Data -> {
                val archive = current.value
                val person = archive.people.firstOrNull { it.id == id }
                if (person == null) {
                    StatusText(R.string.family_missing)
                } else {
                    ScreenHeading(person.name, large = true)
                    person.birthYear?.let { Text(stringResource(R.string.detail_year, it)) }
                    kinship(person, archive.people, archive.links)?.let { Text(it.label()) }
                    PersonRelations(id, archive, onOpenPerson)
                    ScreenHeading(stringResource(R.string.family_items))
                    PersonItems(id, archive, onOpenItem)
                    ScreenHeading(stringResource(R.string.family_narrations))
                    val records = archive.logs.filter { it.personId == id }
                    if (records.isEmpty()) StatusText(R.string.family_no_narrations)
                    for (record in records) {
                        val node = archive.nodes.firstOrNull { it.id == record.nodeId } ?: continue
                        Text(record.question ?: record.text.ifBlank { stringResource(R.string.play_voice) },
                            style = MaterialTheme.typography.bodyMedium)
                        TerminalAction(node.title, { onOpenItem(node.id) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        TerminalAction(stringResource(R.string.back), onBack, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PersonRelations(id: Long, archive: FamilyArchive, onOpen: (Long) -> Unit) {
    val people = archive.people.associateBy(Person::id)
    for (link in archive.links) {
        val (other, connection) = when {
            link.type == PersonLink.SPOUSE && link.personId == id -> link.relatedPersonId to FamilyConnection.SPOUSE
            link.type == PersonLink.SPOUSE && link.relatedPersonId == id -> link.personId to FamilyConnection.SPOUSE
            link.type == PersonLink.PARENT && link.relatedPersonId == id -> link.personId to FamilyConnection.PARENT
            link.type == PersonLink.PARENT && link.personId == id -> link.relatedPersonId to FamilyConnection.CHILD
            else -> continue
        }
        val person = people[other] ?: continue
        TerminalAction(
            stringResource(R.string.family_connection_person, connectionLabel(connection), person.name),
            { onOpen(other) }, Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PersonItems(id: Long, archive: FamilyArchive, onOpenItem: (Long) -> Unit) {
    val periods = archive.ownerships.filter { it.personId == id }.groupBy { it.nodeId }
    val items = archive.nodes.filter { it.id in periods }
    if (items.isEmpty()) StatusText(R.string.family_no_items)
    for (node in items) {
        NodeListItem(node, onOpen = { onOpenItem(node.id) })
        for (ownership in periods[node.id].orEmpty()) {
            Text(ownershipLabel(ownership.fromYear, ownership.toYear), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun ownershipLabel(from: Int, to: Int?): String =
    if (to == null) stringResource(R.string.owner_current, from) else stringResource(R.string.owner_period, from, to)

@Composable
private fun FamilyPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) { content() }
    }
}
