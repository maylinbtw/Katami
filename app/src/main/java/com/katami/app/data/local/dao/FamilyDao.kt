package com.katami.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {
    @Query("SELECT * FROM persons ORDER BY isMe DESC, name COLLATE NOCASE, id")
    fun observePeople(): Flow<List<Person>>

    @Query("SELECT * FROM person_links ORDER BY id")
    fun observeLinks(): Flow<List<PersonLink>>

    @Query("SELECT * FROM ownerships ORDER BY fromYear, id")
    fun observeOwnerships(): Flow<List<Ownership>>

    @Query("SELECT * FROM persons ORDER BY id")
    suspend fun people(): List<Person>

    @Query("SELECT * FROM person_links ORDER BY id")
    suspend fun links(): List<PersonLink>

    @Query("SELECT * FROM ownerships ORDER BY id")
    suspend fun ownerships(): List<Ownership>

    @Insert
    suspend fun insertPerson(person: Person): Long

    @Update
    suspend fun updatePerson(person: Person): Int

    @Insert
    suspend fun insertLink(link: PersonLink): Long

    @Insert
    suspend fun insertOwnership(ownership: Ownership): Long

    @Update
    suspend fun updateOwnership(ownership: Ownership): Int

    @Query("DELETE FROM ownerships WHERE id = :id")
    suspend fun deleteOwnership(id: Long)

    @Query("DELETE FROM persons WHERE id = :id AND isMe = 0")
    suspend fun deletePerson(id: Long)

    @Query("DELETE FROM persons")
    suspend fun clearPeople()
}
