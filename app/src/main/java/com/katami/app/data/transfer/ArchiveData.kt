package com.katami.app.data.transfer

import com.katami.app.data.local.entity.Log
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.Ownership
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import com.katami.app.data.local.entity.PhotoMark
import com.katami.app.data.repository.canAddFamilyLink
import org.json.JSONArray
import org.json.JSONObject

internal data class ArchiveData(
    val people: List<Person>,
    val links: List<PersonLink>,
    val nodes: List<Node>,
    val ownerships: List<Ownership>,
    val logs: List<Log>,
    val marks: List<PhotoMark>
) {
    fun item(id: Long): ArchiveData {
        val item = nodes.single { it.id == id }
        val owners = ownerships.filter { it.nodeId == id }
        val records = logs.filter { it.nodeId == id }
        val referencedPeople = owners.map(Ownership::personId) + records.mapNotNull(Log::personId)
        return ArchiveData(
            people.filter { it.id in referencedPeople }, emptyList(), listOf(item),
            owners, records, marks.filter { it.nodeId == id }
        )
    }

    fun mapMedia(photo: (String) -> String, voice: (String) -> String): ArchiveData =
        copy(
            nodes = nodes.map { it.copy(photoUri = it.photoUri?.let(photo)) },
            logs = logs.map { it.copy(voiceUri = it.voiceUri?.let(voice)) },
            marks = marks.map { it.copy(voiceUri = voice(it.voiceUri)) }
        )

    fun validate(backup: Boolean) {
        require(backup || nodes.size == 1)
        require(people.count(Person::isMe) <= 1)
        val peopleIds = people.map(Person::id).toSet()
        val itemIds = nodes.map(Node::id).toSet()
        require(peopleIds.size == people.size && peopleIds.all { it > 0 })
        require(itemIds.size == nodes.size && itemIds.all { it > 0 })
        require(people.all { it.name.isNotBlank() && (it.birthYear == null || it.birthYear > 0) })
        require(nodes.all { it.title.isNotBlank() && (it.year == null || it.year > 0) })
        val connected = mutableListOf<PersonLink>()
        for (link in links) {
            require(link.type == PersonLink.PARENT || link.type == PersonLink.SPOUSE)
            require(link.personId in peopleIds && link.relatedPersonId in peopleIds)
            require(link.type != PersonLink.SPOUSE || link.personId < link.relatedPersonId)
            require(canAddFamilyLink(connected, link))
            connected.add(link)
        }
        require(ownerships.all {
            it.nodeId in itemIds && it.personId in peopleIds &&
                it.fromYear > 0 && (it.toYear == null || it.toYear >= it.fromYear)
        })
        require(logs.all {
            it.nodeId in itemIds && (it.personId == null || it.personId in peopleIds) &&
                (it.text.isNotBlank() || it.voiceUri != null)
        })
        val photographed = nodes.filter { it.photoUri != null }.map(Node::id).toSet()
        require(marks.all {
            it.nodeId in photographed && it.x in 0f..1f && it.y in 0f..1f && it.label.isNotBlank()
        })
        for (ids in listOf(links.map(PersonLink::id), ownerships.map(Ownership::id), logs.map(Log::id), marks.map(PhotoMark::id))) {
            require(ids.all { it > 0 } && ids.toSet().size == ids.size)
        }
    }
}

internal fun encodeArchive(data: ArchiveData, backup: Boolean): JSONObject = fields(
    "format" to "katami", "version" to 1, "type" to if (backup) "backup" else "item",
    "people" to data.people.json {
        fields("id" to it.id, "name" to it.name, "birthYear" to it.birthYear,
            "isMe" to it.isMe, "relation" to it.relation, "gender" to it.gender)
    },
    "links" to data.links.json {
        fields("id" to it.id, "personId" to it.personId, "relatedPersonId" to it.relatedPersonId, "type" to it.type)
    },
    "items" to data.nodes.json {
        fields("id" to it.id, "title" to it.title, "year" to it.year, "origin" to it.origin,
            "photo" to it.photoUri, "createdAt" to it.createdAt)
    },
    "ownerships" to data.ownerships.json {
        fields("id" to it.id, "nodeId" to it.nodeId, "personId" to it.personId,
            "fromYear" to it.fromYear, "toYear" to it.toYear, "note" to it.note)
    },
    "logs" to data.logs.json {
        fields("id" to it.id, "nodeId" to it.nodeId, "personId" to it.personId, "question" to it.question,
            "text" to it.text, "voice" to it.voiceUri, "createdAt" to it.createdAt)
    },
    "marks" to data.marks.json {
        fields("id" to it.id, "nodeId" to it.nodeId, "x" to it.x.toDouble(), "y" to it.y.toDouble(),
            "label" to it.label, "voice" to it.voiceUri)
    }
)

internal fun decodeArchive(json: JSONObject, backup: Boolean): ArchiveData {
    require(json.getString("format") == "katami" && json.getInt("version") == 1)
    require(json.getString("type") == (if (backup) "backup" else "item"))
    return ArchiveData(
        json.rows("people") {
            Person(getLong("id"), getString("name"), intOrNull("birthYear"), getBoolean("isMe"),
                stringOrNull("relation"), stringOrNull("gender"))
        },
        json.rows("links") {
            PersonLink(getLong("id"), getLong("personId"), getLong("relatedPersonId"), getString("type"))
        },
        json.rows("items") {
            Node(getLong("id"), getString("title"), intOrNull("year"), getString("origin"),
                stringOrNull("photo"), getLong("createdAt"))
        },
        json.rows("ownerships") {
            Ownership(getLong("id"), getLong("nodeId"), getLong("personId"), getInt("fromYear"),
                intOrNull("toYear"), stringOrNull("note"))
        },
        json.rows("logs") {
            Log(getLong("id"), getLong("nodeId"), longOrNull("personId"), stringOrNull("question"),
                getString("text"), stringOrNull("voice"), getLong("createdAt"))
        },
        json.rows("marks") {
            PhotoMark(getLong("id"), getLong("nodeId"), getDouble("x").toFloat(), getDouble("y").toFloat(),
                getString("label"), getString("voice"))
        }
    ).also { it.validate(backup) }
}

private fun fields(vararg values: Pair<String, Any?>): JSONObject = JSONObject().apply {
    values.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) }
}

private inline fun <T> List<T>.json(encode: (T) -> JSONObject): JSONArray = JSONArray().apply {
    for (item in this@json) put(encode(item))
}

private inline fun <T> JSONObject.rows(key: String, decode: JSONObject.() -> T): List<T> {
    val array = getJSONArray(key)
    return List(array.length()) { array.getJSONObject(it).decode() }
}

private fun JSONObject.stringOrNull(key: String) = if (isNull(key)) null else getString(key)
private fun JSONObject.intOrNull(key: String) = if (isNull(key)) null else getInt(key)
private fun JSONObject.longOrNull(key: String) = if (isNull(key)) null else getLong(key)
