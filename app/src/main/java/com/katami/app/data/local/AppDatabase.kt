package com.katami.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.katami.app.data.local.dao.LogDao
import com.katami.app.data.local.dao.FamilyDao
import com.katami.app.data.local.dao.PhotoMarkDao
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import com.katami.app.data.local.entity.PhotoMark

@Database(entities = [Node::class, Log::class, Person::class, PersonLink::class, Ownership::class, PhotoMark::class], version = 4)
abstract class AppDatabase : RoomDatabase() {
    abstract fun nodes(): NodeDao
    abstract fun logs(): LogDao
    abstract fun family(): FamilyDao
    abstract fun marks(): PhotoMarkDao

    companion object {
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS photo_marks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nodeId INTEGER NOT NULL, x REAL NOT NULL, y REAL NOT NULL, label TEXT NOT NULL, voiceUri TEXT NOT NULL, FOREIGN KEY(nodeId) REFERENCES nodes(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_photo_marks_nodeId ON photo_marks(nodeId)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS persons (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, birthYear INTEGER, isMe INTEGER NOT NULL, relation TEXT, gender TEXT)")
                db.execSQL("CREATE TABLE IF NOT EXISTS person_links (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, personId INTEGER NOT NULL, relatedPersonId INTEGER NOT NULL, type TEXT NOT NULL, FOREIGN KEY(personId) REFERENCES persons(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(relatedPersonId) REFERENCES persons(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_person_links_personId_relatedPersonId_type ON person_links(personId, relatedPersonId, type)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_person_links_relatedPersonId ON person_links(relatedPersonId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS ownerships (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nodeId INTEGER NOT NULL, personId INTEGER NOT NULL, fromYear INTEGER NOT NULL, toYear INTEGER, note TEXT, FOREIGN KEY(nodeId) REFERENCES nodes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(personId) REFERENCES persons(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ownerships_nodeId ON ownerships(nodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ownerships_personId ON ownerships(personId)")

                db.execSQL("CREATE TABLE logs_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nodeId INTEGER NOT NULL, personId INTEGER, question TEXT, text TEXT NOT NULL, voiceUri TEXT, createdAt INTEGER NOT NULL, FOREIGN KEY(nodeId) REFERENCES nodes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(personId) REFERENCES persons(id) ON UPDATE NO ACTION ON DELETE SET NULL)")
                db.execSQL("INSERT INTO logs_new (id, nodeId, personId, question, text, voiceUri, createdAt) SELECT id, nodeId, NULL, question, text, voiceUri, createdAt FROM logs")
                db.execSQL("DROP TABLE logs")
                db.execSQL("ALTER TABLE logs_new RENAME TO logs")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_logs_nodeId ON logs(nodeId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_logs_personId ON logs(personId)")
            }
        }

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

        internal val migrations = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
    }
}
