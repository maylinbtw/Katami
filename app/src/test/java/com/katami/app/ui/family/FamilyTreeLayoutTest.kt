package com.katami.app.ui.family

import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyTreeLayoutTest {
    @Test
    fun paternalGrandmotherDoesNotSplitTheMaternalGrandparents() {
        val people = listOf(
            Person(1, "Владислав", null, isMe = true),
            Person(2, "Виктор", null, gender = MALE),
            Person(3, "Татьяна", null, gender = FEMALE),
            Person(4, "Иван", null, gender = MALE),
            Person(5, "Валентина", null, gender = FEMALE),
            Person(6, "Нина", null, gender = FEMALE),
            Person(7, "Прародитель", null)
        )
        val links = listOf(parent(2, 1), parent(3, 1), parent(5, 2), parent(4, 3), parent(6, 3), parent(7, 5))

        val positions = familyPositions(people, links)
        fun column(id: Long) = positions.getValue(id).first

        assertEquals(0f to 0, positions[1])
        assertTrue(column(5) < column(4) && column(4) < column(6))
        assertTrue(column(2) < column(3))
        assertEquals(column(5), column(2), 0.001f)
        assertEquals((column(4) + column(6)) / 2f, column(3), 0.001f)
    }

    @Test
    fun siblingsShareARailAndOverlappingBranchesUseDifferentHeights() {
        val positions = mapOf(
            1L to (-1f to -1), 2L to (1f to -1), 3L to (0f to -1),
            4L to (-0.5f to 0), 5L to (0.5f to 0), 6L to (1.5f to 0)
        )
        val branches = parentBranches(positions, mapOf(4L to listOf(1L, 2L), 5L to listOf(2L, 1L), 6L to listOf(3L)))

        assertEquals(2, branches.size)
        assertEquals(setOf(positions[4L], positions[5L]), branches.single { it.parents.size == 2 }.children.toSet())
        assertNotEquals(branches[0].height, branches[1].height)
    }

    private fun parent(parentId: Long, childId: Long) =
        PersonLink(personId = parentId, relatedPersonId = childId, type = PersonLink.PARENT)
}
