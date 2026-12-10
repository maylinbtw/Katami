package com.katami.app.data.repository

import com.katami.app.data.local.dao.NodeDao
import com.katami.app.data.local.entity.Node

class NodeRepository(private val dao: NodeDao) {
    fun observeAll() = dao.observeAll()
    fun observe(id: Long) = dao.observe(id)
    suspend fun find(id: Long) = dao.find(id)

    suspend fun save(node: Node): Long {
        if (node.id == 0L) return dao.insert(node)
        check(dao.update(node) == 1)
        return node.id
    }
}
