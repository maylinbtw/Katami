package com.katami.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nodes")
data class Node(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val year: Int?,
    val origin: String,
    val photoUri: String?,
    val createdAt: Long = System.currentTimeMillis()
)
