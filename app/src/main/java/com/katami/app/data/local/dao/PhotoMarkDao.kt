package com.katami.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.katami.app.data.local.entity.PhotoMark
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoMarkDao {
    @Query("SELECT * FROM photo_marks WHERE nodeId = :nodeId ORDER BY id")
    fun observe(nodeId: Long): Flow<List<PhotoMark>>

    @Query("SELECT * FROM photo_marks ORDER BY id")
    suspend fun all(): List<PhotoMark>

    @Query("SELECT voiceUri FROM photo_marks WHERE nodeId = :nodeId")
    suspend fun recordings(nodeId: Long): List<String>

    @Query("DELETE FROM photo_marks WHERE nodeId = :nodeId")
    suspend fun clearForNode(nodeId: Long)

    @Insert
    suspend fun insert(mark: PhotoMark): Long

    @Query("DELETE FROM photo_marks WHERE id = :id")
    suspend fun remove(id: Long)
}
