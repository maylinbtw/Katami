package com.katami.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.katami.app.data.local.entity.Node
import kotlinx.coroutines.flow.Flow

@Dao
interface NodeDao {
    @Query("SELECT * FROM nodes ORDER BY id")
    suspend fun all(): List<Node>

    @Query("DELETE FROM nodes")
    suspend fun clear()

    @Query("SELECT * FROM nodes ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Node>>

    @Query("SELECT * FROM nodes WHERE id = :id")
    fun observe(id: Long): Flow<Node?>

    @Query("SELECT * FROM nodes WHERE id = :id")
    suspend fun find(id: Long): Node?

    @Insert
    suspend fun insert(node: Node): Long

    @Update
    suspend fun update(node: Node): Int
}
