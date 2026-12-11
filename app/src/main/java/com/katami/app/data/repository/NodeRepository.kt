package com.katami.app.data.repository

import androidx.room.withTransaction
import com.katami.app.data.local.AppDatabase
import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.Ownership

class NodeRepository(private val dao: NodeDao, private val database: AppDatabase? = null) {
    fun observeAll() = dao.observeAll()
    fun observe(id: Long) = dao.observe(id)
    suspend fun find(id: Long) = dao.find(id)

    suspend fun save(node: Node): Long {
        if (node.id == 0L) return dao.insert(node)
        check(dao.update(node) == 1)
        return node.id
    }

    suspend fun replacePhoto(node: Node, discardMarks: Boolean): List<String>? {
        val db = checkNotNull(database)
        return db.withTransaction {
            val marks = db.marks()
            val recordings = marks.recordings(node.id)
            if (recordings.isNotEmpty() && !discardMarks) return@withTransaction null
            save(node)
            if (recordings.isNotEmpty()) marks.clearForNode(node.id)
            recordings
        }
    }

    suspend fun addWithOwner(node: Node, personId: Long, fromYear: Int): Long {
        val db = checkNotNull(database)
        return db.withTransaction {
            val id = dao.insert(node)
            db.family().insertOwnership(Ownership(nodeId = id, personId = personId, fromYear = fromYear, toYear = null, note = null))
            id
        }
    }
}
