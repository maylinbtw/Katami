package com.katami.app.data.repository

import com.katami.app.data.local.dao.PhotoMarkDao
import com.katami.app.data.local.entity.PhotoMark

class PhotoMarkRepository(private val dao: PhotoMarkDao) {
    fun observe(nodeId: Long) = dao.observe(nodeId)

    suspend fun add(mark: PhotoMark) {
        require(mark.x in 0f..1f && mark.y in 0f..1f)
        dao.insert(mark)
    }

    suspend fun remove(id: Long) = dao.remove(id)
}
