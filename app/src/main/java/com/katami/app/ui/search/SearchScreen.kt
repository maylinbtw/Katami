package com.katami.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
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
import com.katami.app.data.local.entity.Node
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.ScreenHeading
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.ArchiveField
import com.katami.app.ui.components.NodeListItem
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.family.FamilyArchive
import com.katami.app.ui.family.FamilyViewModel
import com.katami.app.ui.family.PersonPicker

internal fun searchItems(archive: FamilyArchive, title: String, personId: Long?, year: Int?): List<Node> {
    val term = title.trim()
    val related = if (personId == null) emptySet() else buildSet {
        archive.ownerships.filter { it.personId == personId }.forEach { add(it.nodeId) }
        archive.logs.filter { it.personId == personId }.forEach { add(it.nodeId) }
    }
    return archive.nodes.filter {
        it.title.contains(term, ignoreCase = true) &&
            (year == null || it.year == year) &&
            (personId == null || it.id in related)
    }
}

@Composable
internal fun SearchScreen(model: FamilyViewModel, onOpen: (Long) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var person by rememberSaveable { mutableStateOf<Long?>(null) }
    val archive by model.archive.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { ScreenHeading(stringResource(R.string.search_title), large = true) }
            when (val state = archive) {
                LoadState.Loading -> item { StatusText(R.string.loading) }
                LoadState.Failed -> item { StatusText(R.string.catalog_error) }
                is LoadState.Data -> {
                    val current = state.value
                    val selected = person?.takeIf { id -> current.people.any { it.id == id } }
                    val date = year.trim().toIntOrNull()
                    val invalid = year.isNotBlank() && (date == null || date < 1)
                    val matches = if (invalid) emptyList() else searchItems(current, query, selected, date)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArchiveField(stringResource(R.string.item_title), query, { query = it })
                            ArchiveField(stringResource(R.string.item_year), year, { year = it }, number = true)
                            PersonPicker(stringResource(R.string.search_person), current.people, selected, { person = it })
                            if (query.isNotBlank() || year.isNotBlank() || selected != null) {
                                TerminalAction(stringResource(R.string.search_reset), {
                                    query = ""
                                    year = ""
                                    person = null
                                }, Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (invalid) item { StatusText(R.string.search_year_invalid) }
                    else if (matches.isEmpty()) item { StatusText(R.string.search_empty) }
                    items(matches, key = Node::id) { node ->
                        NodeListItem(node, onOpen = { onOpen(node.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
