package com.katami.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "persons")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val birthYear: Int?,
    val isMe: Boolean = false,
    val relation: String? = null,
    val gender: String? = null
)

@Entity(
    tableName = "person_links",
    foreignKeys = [
        ForeignKey(entity = Person::class, parentColumns = ["id"], childColumns = ["personId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Person::class, parentColumns = ["id"], childColumns = ["relatedPersonId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["personId", "relatedPersonId", "type"], unique = true), Index("relatedPersonId")]
)
data class PersonLink(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val relatedPersonId: Long,
    val type: String
) {
    companion object {
        const val PARENT = "PARENT"
        const val SPOUSE = "SPOUSE"
    }
}

@Entity(
    tableName = "ownerships",
    foreignKeys = [
        ForeignKey(entity = Node::class, parentColumns = ["id"], childColumns = ["nodeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Person::class, parentColumns = ["id"], childColumns = ["personId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("nodeId"), Index("personId")]
)
data class Ownership(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nodeId: Long,
    val personId: Long,
    val fromYear: Int,
    val toYear: Int?,
    val note: String?
)
