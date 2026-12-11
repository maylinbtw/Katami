package com.katami.app.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.local.entity.Node
import com.katami.app.data.repository.NodeRepository
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.asLoadState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal data class TimelinePeriod(val decade: Int?, val nodesByYear: Map<Int?, List<Node>>) {
    val itemCount = nodesByYear.values.sumOf { it.size }
}

internal class TimelineViewModel(repository: NodeRepository) : ViewModel() {
    val state = repository.observeAll()
        .map(::groupTimeline)
        .asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)
}

internal fun groupTimeline(nodes: List<Node>): List<TimelinePeriod> =
    nodes.sortedWith(compareBy<Node>({ it.year == null }, { it.year }))
        .groupBy { node -> node.year?.let { it / 10 * 10 } }
        .map { (decade, items) -> TimelinePeriod(decade, items.groupBy(Node::year)) }
