package com.katami.app.ui.catalog

import androidx.lifecycle.viewModelScope
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Node
import com.katami.app.data.repository.NodeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    @Test
    fun catalogStartsEmptyAndDisplaysInsertedItem() = runTest {
        val items = MutableStateFlow(emptyList<Node>())
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val model = CatalogViewModel(NodeRepository(ReadOnlyDao(items)))
        val collection = backgroundScope.launch { model.state.collect {} }
        try {
            assertEquals(LoadState.Loading, model.state.value)
            runCurrent()
            assertEquals(LoadState.Data(emptyList<Node>()), model.state.value)

            val item = Node(id = 1, title = "Часы", year = 1975, origin = "Из семейного архива", photoUri = null)
            items.value = listOf(item)
            runCurrent()
            assertEquals(LoadState.Data(listOf(item)), model.state.value)
        } finally {
            collection.cancelAndJoin()
            model.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun readFailureIsExposedAsErrorState() = runTest {
        val brokenCatalog = flow<List<Node>> { error("Database unavailable") }
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val model = CatalogViewModel(NodeRepository(ReadOnlyDao(brokenCatalog)))
        val collection = backgroundScope.launch { model.state.collect {} }
        try {
            runCurrent()
            assertEquals(LoadState.Failed, model.state.value)
        } finally {
            collection.cancelAndJoin()
            model.viewModelScope.coroutineContext[Job]?.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    private class ReadOnlyDao(private val catalog: Flow<List<Node>>) : NodeDao {
        override suspend fun all(): List<Node> = error("Unused in catalog tests")
        override suspend fun clear(): Unit = error("Unused in catalog tests")
        override fun observeAll() = catalog
        override fun observe(id: Long): Flow<Node?> = error("Unexpected call")
        override suspend fun find(id: Long): Node? = error("Unexpected call")
        override suspend fun insert(node: Node): Long = error("Unexpected call")
        override suspend fun update(node: Node): Int = error("Unexpected call")
    }
}
