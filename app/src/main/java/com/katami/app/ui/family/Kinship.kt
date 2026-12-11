package com.katami.app.ui.family

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.katami.app.R
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink

internal const val FEMALE = "FEMALE"
internal const val MALE = "MALE"

internal data class Kinship(@param:StringRes val title: Int, @param:StringRes val side: Int? = null)

internal fun kinship(person: Person, people: List<Person>, links: List<PersonLink>): Kinship? {
    val me = people.firstOrNull { it.isMe } ?: return null
    if (person.isMe) return Kinship(R.string.family_me)
    val peopleById = people.associateBy(Person::id)
    val parents = links.filter { it.type == PersonLink.PARENT }.groupBy({ it.relatedPersonId }, { it.personId })
    fun parentsOf(id: Long) = parents[id].orEmpty()
    fun siblings(id: Long, other: Long) = id != other && parentsOf(id).any { it in parentsOf(other) }
    fun gendered(@StringRes male: Int, @StringRes female: Int, @StringRes generic: Int) = when (person.gender) {
        MALE -> male
        FEMALE -> female
        else -> generic
    }
    val myParents = parentsOf(me.id)
    if (person.id in myParents) return Kinship(gendered(R.string.family_father, R.string.family_mother, R.string.family_parent))
    if (me.id in parentsOf(person.id)) return Kinship(gendered(R.string.family_son, R.string.family_daughter, R.string.family_child))
    if (links.any { it.type == PersonLink.SPOUSE && setOf(it.personId, it.relatedPersonId) == setOf(me.id, person.id) }) {
        return Kinship(gendered(R.string.family_husband, R.string.family_wife, R.string.family_spouse))
    }
    if (siblings(me.id, person.id)) return Kinship(gendered(R.string.family_brother, R.string.family_sister, R.string.family_sibling))

    for (parent in myParents) {
        val side = when (peopleById[parent]?.gender) {
            MALE -> R.string.family_paternal
            FEMALE -> R.string.family_maternal
            else -> null
        }
        if (person.id in parentsOf(parent)) {
            return Kinship(gendered(R.string.family_grandfather, R.string.family_grandmother, R.string.family_grandparent), side)
        }
        if (siblings(parent, person.id)) {
            return Kinship(gendered(R.string.family_uncle, R.string.family_aunt, R.string.family_parent_sibling), side)
        }
        if (parentsOf(person.id).any { siblings(parent, it) }) {
            return Kinship(gendered(R.string.family_cousin_male, R.string.family_cousin_female, R.string.family_cousin))
        }
    }
    return null
}

@Composable
internal fun Kinship.label(): String {
    val titleText = stringResource(title)
    return if (side == null) titleText else stringResource(R.string.family_relationship_side, titleText, stringResource(side))
}
