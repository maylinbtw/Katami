package com.katami.app.ui.family

import com.katami.app.R
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KinshipTest {
    private val me = Person(1, "Me", null, isMe = true)
    private val father = Person(2, "Father", null, gender = MALE)
    private val grandmother = Person(3, "Grandmother", null, gender = FEMALE)
    private val uncle = Person(4, "Uncle", null, gender = MALE)
    private val cousin = Person(5, "Cousin", null, gender = FEMALE)
    private val unrelated = Person(6, "Unrelated", null)
    private val mother = Person(7, "Mother", null, gender = FEMALE)
    private val maternalGrandfather = Person(8, "Grandfather", null, gender = MALE)
    private val people = listOf(me, father, grandmother, uncle, cousin, unrelated, mother, maternalGrandfather)
    private val links = listOf(
        parent(father, me),
        parent(grandmother, father),
        parent(grandmother, uncle),
        parent(uncle, cousin),
        parent(mother, me),
        parent(maternalGrandfather, mother)
    )

    @Test
    fun grandparentsIncludeTheirSide() {
        assertEquals(Kinship(R.string.family_grandmother, R.string.family_paternal), kinship(grandmother, people, links))
        assertEquals(Kinship(R.string.family_grandfather, R.string.family_maternal), kinship(maternalGrandfather, people, links))
    }

    @Test
    fun siblingOfParentAndTheirChildUseDerivedLabels() {
        assertEquals(Kinship(R.string.family_uncle, R.string.family_paternal), kinship(uncle, people, links))
        assertEquals(Kinship(R.string.family_cousin_female), kinship(cousin, people, links))
        assertNull(kinship(unrelated, people, links))
    }

    private fun parent(parent: Person, child: Person) =
        PersonLink(personId = parent.id, relatedPersonId = child.id, type = PersonLink.PARENT)
}
