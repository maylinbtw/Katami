package com.katami.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.katami.app.data.local.entity.Log
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Query("SELECT * FROM logs ORDER BY id")
    suspend fun all(): List<Log>

    @Query("SELECT * FROM logs ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Log>>

    @Query("SELECT * FROM logs WHERE nodeId = :nodeId ORDER BY createdAt DESC, id DESC")
    fun observeForNode(nodeId: Long): Flow<List<Log>>

    @Insert
    suspend fun insert(log: Log)
}
