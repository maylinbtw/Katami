package com.katami.app.data.repository

import com.katami.app.data.local.dao.LogDao
import com.katami.app.data.local.entity.Log

class LogRepository(private val dao: LogDao) {
    fun observeAll() = dao.observeAll()
    fun observeForNode(nodeId: Long) = dao.observeForNode(nodeId)
    suspend fun add(log: Log) = dao.insert(log)
}
