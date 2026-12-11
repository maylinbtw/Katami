package com.katami.app.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogDaoTest {
    @Test
    fun migrationPreservesItemsAndKeepsRecordsSeparate() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "logs-migration-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        val existing = Node(
            id = 1,
            title = "Часы",
            year = 1975,
            origin = "От дедушки",
            photoUri = "file:///data/example.image",
            createdAt = 1
        )
        try {
            path.parentFile?.mkdirs()
            SQLiteDatabase.openOrCreateDatabase(path, null).use { legacy ->
                legacy.execSQL(
                    """
                    CREATE TABLE nodes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        year INTEGER,
                        origin TEXT NOT NULL,
                        photoUri TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                legacy.execSQL(
                    "INSERT INTO nodes (id, title, year, origin, photoUri, createdAt) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(existing.id, existing.title, existing.year, existing.origin, existing.photoUri, existing.createdAt)
                )
                legacy.version = 1
            }

            val database = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(*AppDatabase.migrations)
                .build()
            try {
                assertEquals(existing, database.nodes().find(existing.id))
                val otherId = database.nodes().insert(existing.copy(id = 0, title = "Письмо"))
                val dao = database.logs()
                assertEquals(emptyList<Log>(), dao.observeForNode(existing.id).first())
                dao.insert(Log(nodeId = existing.id, text = "Семейная история", voiceUri = null, createdAt = 2))
                val voice = "file:///data/example.m4a"
                dao.insert(Log(nodeId = existing.id, text = "", voiceUri = voice, createdAt = 3))
                dao.insert(Log(nodeId = otherId, text = "Другая история", voiceUri = null, createdAt = 4))

                val saved = dao.observeForNode(existing.id).first()
                assertEquals(listOf(voice, null), saved.map { it.voiceUri })
                assertEquals(listOf("", "Семейная история"), saved.map { it.text })
                assertEquals(listOf("Другая история"), dao.observeForNode(otherId).first().map { it.text })

                database.openHelper.writableDatabase.execSQL("DELETE FROM nodes WHERE id = ?", arrayOf(existing.id))
                assertEquals(emptyList<Log>(), dao.observeForNode(existing.id).first())
                assertEquals(1, dao.observeForNode(otherId).first().size)
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
