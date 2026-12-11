package com.katami.app.ui.family

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.katami.app.ui.catalog.LoadState

@Composable
internal fun PersonSelection(label: String, model: FamilyViewModel, selected: Long?, onSelect: (Long?) -> Unit) {
    val state by model.archive.collectAsStateWithLifecycle()
    val operation by model.operation.collectAsStateWithLifecycle()
    val current = state as? LoadState.Data ?: return
    var add by rememberSaveable { mutableStateOf(false) }
    PersonPicker(label, current.value.people, selected, onSelect, onAdd = {
        model.clearOperation()
        add = true
    })
    LaunchedEffect(operation, add) {
        if (add && operation == FamilyOperation.SAVED) {
            model.savedPersonId?.let(onSelect)
            add = false
            model.clearOperation()
        }
    }
    if (add) {
        PersonFormDialog(current.value, null, null, null, null, operation, model::savePerson) {
            add = false
            model.clearOperation()
        }
    }
}
