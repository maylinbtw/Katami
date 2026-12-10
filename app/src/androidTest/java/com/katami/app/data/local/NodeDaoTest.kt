package com.katami.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Node
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class NodeDaoTest {
    @Test
    fun writesAndUpdatesSurviveReopeningTheDatabase() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "catalog-test-${UUID.randomUUID()}.db"
        val firstNode = Node(
            title = "Письмо",
            year = 1943,
            origin = "Из семейного архива",
            photoUri = "file:///data/example.image",
            createdAt = 1
        )
        val secondNode = Node(title = "Часы", year = null, origin = "", photoUri = null, createdAt = 2)
        try {
            val updated = withDatabase(context, databaseName) { dao ->
                assertEquals(emptyList<Node>(), dao.observeAll().first())
                val first = firstNode.copy(id = dao.insert(firstNode))
                val second = secondNode.copy(id = dao.insert(secondNode))
                assertEquals(listOf(second, first), dao.observeAll().first())
                assertEquals(first, dao.observe(first.id).first())

                first.copy(title = "Письмо с фронта").also {
                    assertEquals(1, dao.update(it))
                }
            }

            withDatabase(context, databaseName) { dao ->
                assertEquals(updated, dao.find(updated.id))
                assertEquals(updated, dao.observe(updated.id).first())
                assertNull(dao.find(Long.MAX_VALUE))
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    private suspend fun <T> withDatabase(
        context: Context,
        name: String,
        block: suspend (NodeDao) -> T
    ): T {
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        return try {
            block(database.nodes())
        } finally {
            database.close()
        }
    }
}
