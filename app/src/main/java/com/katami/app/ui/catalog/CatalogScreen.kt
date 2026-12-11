package com.katami.app.ui.catalog

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.Person
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.NodeListItem
import com.katami.app.ui.components.TerminalAction
import com.katami.app.ui.components.TerminalWindow
import com.katami.app.ui.logs.LogCard

@Composable
fun CatalogScreen(state: LoadState<List<Node>>, onAdd: () -> Unit, onTransfer: () -> Unit, onOpen: (Long) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (state) {
            LoadState.Loading -> StatusText(R.string.loading, Modifier.align(Alignment.Center))
            LoadState.Failed -> StatusText(R.string.catalog_error, Modifier.align(Alignment.Center))
            is LoadState.Data -> {
                if (state.value.isEmpty()) EmptyCatalog(onAdd, onTransfer)
                else PopulatedCatalog(state.value, onAdd, onTransfer, onOpen)
            }
        }
    }
}

@Composable
private fun EmptyCatalog(onAdd: () -> Unit, onTransfer: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        ScreenHeading(stringResource(R.string.catalog_title), large = true)
        Text(
            stringResource(R.string.catalog_quote),
            Modifier.padding(top = 18.dp, bottom = 70.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        TerminalWindow(
            title = stringResource(R.string.archive_count, 0),
            modifier = Modifier.fillMaxWidth(),
            collapsedContent = {
                AddItemAction(
                    R.string.add_item,
                    onAdd,
                    Modifier.fillMaxWidth().padding(16.dp)
                )
            }
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    stringResource(R.string.catalog_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(R.string.catalog_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                AddItemAction(R.string.add_item, onAdd, Modifier.fillMaxWidth())
            }
        }
        TerminalAction(
            stringResource(R.string.transfer_title), onTransfer,
            Modifier.fillMaxWidth().padding(top = 16.dp)
        )
    }
}

@Composable
private fun PopulatedCatalog(nodes: List<Node>, onAdd: () -> Unit, onTransfer: () -> Unit, onOpen: (Long) -> Unit) {
    Column(
        Modifier.widthIn(max = 600.dp).fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeading(stringResource(R.string.catalog_title), large = true)
        Column(Modifier.weight(1f)) {
            TerminalWindow(
                title = stringResource(R.string.archive_count, nodes.size),
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyColumn {
                    items(nodes, key = { it.id }) { node ->
                        NodeListItem(node, onOpen = { onOpen(node.id) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
        AddItemAction(R.string.new_item, onAdd, Modifier.fillMaxWidth())
        TerminalAction(stringResource(R.string.transfer_title), onTransfer, Modifier.fillMaxWidth())
    }
}

@Composable
fun NodeDetailScreen(
    id: Long,
    state: LoadState<Node?>,
    records: LoadState<List<Log>>,
    playback: LogPlaybackState,
    @StringRes backLabel: Int,
    people: List<Person>,
    photo: @Composable (Node) -> Unit,
    ownership: @Composable (Node) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddLog: () -> Unit,
    onInterview: () -> Unit,
    onExportCard: () -> Unit,
    onPlayback: (Log) -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ScreenHeading(stringResource(R.string.item_number, id), modifier = Modifier.weight(1f))
                    if (state is LoadState.Data && state.value != null) {
                        TerminalAction(stringResource(R.string.edit_item), onEdit, Modifier.widthIn(max = 110.dp))
                    }
                }
            }
            when (state) {
                LoadState.Loading -> item { StatusText(R.string.loading) }
                LoadState.Failed -> item { StatusText(R.string.catalog_error) }
                is LoadState.Data -> {
                    val node = state.value
                    if (node == null) {
                        item { StatusText(R.string.item_missing) }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                photo(node)
                                NodeContents(node)
                            }
                        }
                        item { ownership(node) }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ScreenHeading(stringResource(R.string.item_logs))
                                TerminalAction(
                                    stringResource(R.string.add_log),
                                    onAddLog,
                                    Modifier.fillMaxWidth(),
                                    primary = true,
                                    glyph = ActionGlyph.ADD
                                )
                                TerminalAction(
                                    stringResource(R.string.interview_start),
                                    onInterview,
                                    Modifier.fillMaxWidth(),
                                    glyph = ActionGlyph.NEXT
                                )
                            }
                        }
                        when (records) {
                            LoadState.Loading -> item { StatusText(R.string.loading) }
                            LoadState.Failed -> item { StatusText(R.string.log_read_error) }
                            is LoadState.Data -> {
                                if (records.value.isEmpty()) item { StatusText(R.string.logs_empty) }
                                items(records.value, key = { it.id }) { log ->
                                    LogCard(
                                        log = log,
                                        narrator = people.firstOrNull { it.id == log.personId }?.name,
                                        playing = playback.activeId == log.id,
                                        playbackFailed = playback.failedId == log.id,
                                        onPlayback = { onPlayback(log) }
                                    )
                                }
                            }
                        }
                        item { TerminalAction(stringResource(R.string.transfer_export_item), onExportCard, Modifier.fillMaxWidth()) }
                    }
                }
            }
            item {
                TerminalAction(
                    stringResource(backLabel),
                    onBack,
                    Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun NodeContents(node: Node) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.surface.copy(alpha = 0.68f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(node.title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
        node.year?.let {
            Text(
                stringResource(R.string.detail_year, it),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.primary
            )
        }
        if (node.origin.isNotBlank()) {
            HorizontalDivider(color = colors.outline)
            Text(
                stringResource(R.string.item_origin),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
            Text(node.origin, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
}

@Composable
internal fun ScreenHeading(title: String, modifier: Modifier = Modifier, large: Boolean = false) {
    Text(
        title,
        modifier,
        color = MaterialTheme.colorScheme.primary,
        style = if (large) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium
    )
}

@Composable
internal fun StatusText(@StringRes message: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(message),
        modifier.padding(12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AddItemAction(@StringRes label: Int, onAdd: () -> Unit, modifier: Modifier) {
    TerminalAction(
        label = stringResource(label),
        onClick = onAdd,
        modifier = modifier,
        primary = true,
        glyph = ActionGlyph.ADD
    )
}
