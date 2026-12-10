package com.katami.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "logs",
    foreignKeys = [
        ForeignKey(
            entity = Node::class,
            parentColumns = ["id"],
            childColumns = ["nodeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("nodeId")]
)
data class Log(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nodeId: Long,
    val personId: Long? = null,
    val question: String? = null,
    val text: String,
    val voiceUri: String?,
    val createdAt: Long = System.currentTimeMillis()
)
