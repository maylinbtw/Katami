package com.katami.app.ui.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import com.katami.app.data.repository.FamilyConnection
import com.katami.app.data.repository.FamilyRepository
import com.katami.app.data.repository.LogRepository
import com.katami.app.data.repository.NodeRepository
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.asLoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class FamilyArchive(
    val people: List<Person>,
    val links: List<PersonLink>,
    val ownerships: List<Ownership>,
    val nodes: List<Node>,
    val logs: List<Log>
)

internal enum class FamilyOperation { IDLE, BUSY, SAVED, INVALID, FAILED }

internal class FamilyViewModel(
    private val family: FamilyRepository,
    nodes: NodeRepository,
    logs: LogRepository
) : ViewModel() {
    val archive = combine(family.people, family.links, family.ownerships, nodes.observeAll(), logs.observeAll(), ::FamilyArchive)
        .asLoadState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    private val operationState = MutableStateFlow(FamilyOperation.IDLE)
    val operation = operationState.asStateFlow()
    var savedPersonId: Long? = null
        private set

    fun clearOperation() {
        if (operationState.value != FamilyOperation.BUSY) operationState.value = FamilyOperation.IDLE
    }

    fun savePerson(person: Person, anchor: Long?, relation: FamilyConnection?) =
        modify {
            savedPersonId = family.savePerson(person, anchor, relation)
            savedPersonId != null
        }

    fun connect(anchor: Long, target: Long, relation: FamilyConnection) =
        modify { family.connect(anchor, target, relation) }

    fun deletePerson(id: Long) = modify {
        family.removePerson(id)
        true
    }

    private fun modify(action: suspend () -> Boolean) {
        if (operationState.value == FamilyOperation.BUSY) return
        operationState.value = FamilyOperation.BUSY
        viewModelScope.launch {
            operationState.value = try {
                if (action()) FamilyOperation.SAVED else FamilyOperation.INVALID
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                FamilyOperation.FAILED
            }
        }
    }
}
