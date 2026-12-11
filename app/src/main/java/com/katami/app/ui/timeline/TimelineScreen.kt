package com.katami.app.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.Node
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.ScreenHeading
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.NodeListItem
import com.katami.app.ui.components.TerminalWindowHeader

@Composable
internal fun TimelineScreen(state: LoadState<List<TimelinePeriod>>, onOpen: (Long) -> Unit) {
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(20.dp)
        ) {
            item {
                ScreenHeading(
                    stringResource(R.string.timeline_title),
                    modifier = Modifier.padding(bottom = 16.dp),
                    large = true
                )
            }
            when (state) {
                LoadState.Loading -> item { StatusText(R.string.loading) }
                LoadState.Failed -> item { StatusText(R.string.timeline_read_error) }
                is LoadState.Data -> {
                    val periods = state.value
                    val expandedPeriod = periods.find { it.key == expandedKey }
                    periods.forEach { period ->
                        val expanded = period === expandedPeriod
                        item(key = period.key) {
                            val title = if (period.decade == null) {
                                stringResource(R.string.timeline_undated)
                            } else {
                                stringResource(R.string.timeline_decade, period.decade)
                            }
                            TerminalWindowHeader(
                                title = title,
                                expanded = expanded,
                                onToggle = { expandedKey = if (expanded) null else period.key },
                                count = period.itemCount,
                                modifier = Modifier.padding(top = 6.dp).border(1.dp, colors.outline)
                            )
                        }
                        if (expanded) timelineRows(period, onOpen)
                    }
                    if (periods.isEmpty()) {
                        item { StatusText(R.string.timeline_empty) }
                    } else if (expandedPeriod == null) {
                        item { StatusText(R.string.timeline_choose_period) }
                    }
                }
            }
        }
    }
}

private val TimelinePeriod.key: String
    get() = decade?.let { "decade:$it" } ?: "undated"

private fun LazyListScope.timelineRows(period: TimelinePeriod, onOpen: (Long) -> Unit) {
    val decade = period.decade
    if (decade == null) {
        items(period.nodesByYear[null].orEmpty(), key = Node::id) { node ->
            val colors = MaterialTheme.colorScheme
            Box(Modifier.border(1.dp, colors.outline).background(colors.surface)) {
                NodeListItem(node, onOpen = { onOpen(node.id) })
            }
        }
        return
    }

    for (year in maxOf(1, decade)..(decade + 9)) {
        val nodes = period.nodesByYear[year].orEmpty()
        if (nodes.isEmpty()) {
            item(key = "year:$year") { TimelineYearRow(year, node = null, onOpen = onOpen) }
        } else {
            itemsIndexed(nodes, key = { _, node -> node.id }) { index, node ->
                TimelineYearRow(
                    year = year.takeIf { index == 0 },
                    node = node,
                    onOpen = onOpen
                )
            }
        }
    }
    item { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
}

@Composable
private fun TimelineYearRow(year: Int?, node: Node?, onOpen: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tick = if (node == null) colors.onSurfaceVariant else colors.primary
    Row(
        Modifier.fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.86f))
            .drawBehind {
                val stroke = 1.dp.toPx()
                val railX = 14.dp.toPx()
                drawLine(colors.outline, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
                drawLine(
                    colors.outline,
                    Offset(size.width - stroke / 2, 0f),
                    Offset(size.width - stroke / 2, size.height),
                    stroke
                )
                drawLine(colors.onSurfaceVariant, Offset(railX, 0f), Offset(railX, size.height), stroke)
                if (year != null) {
                    drawLine(tick, Offset(railX, center.y), Offset(railX + 8.dp.toPx(), center.y), stroke)
                }
            }
            .heightIn(min = 36.dp)
            .padding(start = 28.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (year != null) {
            Text(
                stringResource(R.string.item_year_value, year),
                modifier = Modifier.widthIn(min = 38.dp).padding(end = 4.dp),
                color = tick,
                style = MaterialTheme.typography.labelMedium
            )
        } else {
            Spacer(Modifier.width(38.dp))
        }
        if (node != null) {
            NodeListItem(node, onOpen = { onOpen(node.id) }, showYear = false)
        }
    }
}
