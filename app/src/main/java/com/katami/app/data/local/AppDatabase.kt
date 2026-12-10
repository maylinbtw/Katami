package com.katami.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.katami.app.data.local.dao.LogDao
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node

@Database(entities = [Node::class, Log::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nodes(): NodeDao
    abstract fun logs(): LogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        nodeId INTEGER NOT NULL,
                        personId INTEGER,
                        question TEXT,
                        text TEXT NOT NULL,
                        voiceUri TEXT,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(nodeId) REFERENCES nodes(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_logs_nodeId ON logs(nodeId)")
            }
        }
    }
}
