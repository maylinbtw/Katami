package com.katami.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "photo_marks",
    foreignKeys = [ForeignKey(entity = Node::class, parentColumns = ["id"], childColumns = ["nodeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("nodeId")]
)
data class PhotoMark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nodeId: Long,
    val x: Float,
    val y: Float,
    val label: String,
    val voiceUri: String
)
