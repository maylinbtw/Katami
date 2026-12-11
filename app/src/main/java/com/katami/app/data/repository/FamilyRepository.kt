package com.katami.app.data.repository

import androidx.room.withTransaction
import com.katami.app.data.local.AppDatabase
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink

enum class FamilyConnection { PARENT, CHILD, SPOUSE }

class FamilyRepository(private val database: AppDatabase) {
    private val dao = database.family()
    val people = dao.observePeople()
    val links = dao.observeLinks()
    val ownerships = dao.observeOwnerships()

    suspend fun savePerson(person: Person, anchor: Long?, relation: FamilyConnection?): Long? =
        database.withTransaction {
            val people = dao.people()
            if (person.id != 0L) {
                val previous = people.firstOrNull { it.id == person.id }
                    ?: return@withTransaction null
                check(dao.updatePerson(person.copy(isMe = previous.isMe)) == 1)
                return@withTransaction person.id
            }
            if (people.none { it.isMe }) {
                return@withTransaction dao.insertPerson(person.copy(isMe = true))
            }
            if (anchor == null || relation == null || people.none { it.id == anchor }) {
                return@withTransaction null
            }
            val links = dao.links()
            if (relation == FamilyConnection.SPOUSE && links.any {
                    it.type == PersonLink.SPOUSE && (it.personId == anchor || it.relatedPersonId == anchor)
                }) {
                return@withTransaction null
            }
            if (relation == FamilyConnection.PARENT && links.count {
                    it.type == PersonLink.PARENT && it.relatedPersonId == anchor
                } >= 2) {
                return@withTransaction null
            }
            val id = dao.insertPerson(person.copy(isMe = false))
            dao.insertLink(
                when (relation) {
                    FamilyConnection.PARENT -> PersonLink(personId = id, relatedPersonId = anchor, type = PersonLink.PARENT)
                    FamilyConnection.CHILD -> PersonLink(personId = anchor, relatedPersonId = id, type = PersonLink.PARENT)
                    FamilyConnection.SPOUSE -> PersonLink(personId = minOf(anchor, id), relatedPersonId = maxOf(anchor, id), type = PersonLink.SPOUSE)
                }
            )
            id
        }

    suspend fun connect(anchor: Long, target: Long, relation: FamilyConnection): Boolean =
        database.withTransaction {
            val people = dao.people().map { it.id }.toSet()
            val links = dao.links()
            if (anchor !in people || target !in people || anchor == target) return@withTransaction false
            val link = when (relation) {
                FamilyConnection.PARENT -> PersonLink(personId = target, relatedPersonId = anchor, type = PersonLink.PARENT)
                FamilyConnection.CHILD -> PersonLink(personId = anchor, relatedPersonId = target, type = PersonLink.PARENT)
                FamilyConnection.SPOUSE -> PersonLink(personId = minOf(anchor, target), relatedPersonId = maxOf(anchor, target), type = PersonLink.SPOUSE)
            }
            if (!canAddFamilyLink(links, link)) return@withTransaction false
            dao.insertLink(link)
            true
        }

    suspend fun removePerson(id: Long) = dao.deletePerson(id)

    suspend fun saveOwnership(ownership: Ownership) {
        if (ownership.id == 0L) dao.insertOwnership(ownership)
        else check(dao.updateOwnership(ownership) == 1)
    }

    suspend fun removeOwnership(id: Long) = dao.deleteOwnership(id)
}

internal fun canAddFamilyLink(existing: List<PersonLink>, link: PersonLink): Boolean {
    if (link.personId == link.relatedPersonId) return false
    if (existing.any { it.type == link.type && it.personId == link.personId && it.relatedPersonId == link.relatedPersonId }) {
        return false
    }
    if (link.type == PersonLink.SPOUSE && existing.any { other ->
            other.type == PersonLink.SPOUSE &&
                (other.personId in listOf(link.personId, link.relatedPersonId) ||
                    other.relatedPersonId in listOf(link.personId, link.relatedPersonId))
        }) return false
    if (link.type == PersonLink.PARENT && existing.count {
            it.type == PersonLink.PARENT && it.relatedPersonId == link.relatedPersonId
        } >= 2) return false

    val adjacency = mutableMapOf<Long, MutableList<Pair<Long, Int>>>()
    (existing + link).forEach {
        val offset = if (it.type == PersonLink.PARENT) 1 else 0
        adjacency.getOrPut(it.personId) { mutableListOf() }.add(it.relatedPersonId to offset)
        adjacency.getOrPut(it.relatedPersonId) { mutableListOf() }.add(it.personId to -offset)
    }
    val generations = mutableMapOf(link.personId to 0)
    val pending = ArrayDeque(listOf(link.personId))
    while (pending.isNotEmpty()) {
        val id = pending.removeFirst()
        for ((neighbor, offset) in adjacency[id].orEmpty()) {
            val expected = generations.getValue(id) + offset
            val current = generations[neighbor]
            if (current != null && current != expected) return false
            if (current == null) {
                generations[neighbor] = expected
                pending.addLast(neighbor)
            }
        }
    }
    return true
}
