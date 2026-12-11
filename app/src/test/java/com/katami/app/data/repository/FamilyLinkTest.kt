package com.katami.app.data.repository

import com.katami.app.data.local.entity.PersonLink
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyLinkTest {
    @Test
    fun personCannotBecomeTheirOwnAncestor() {
        val existing = listOf(parent(1, 2), parent(2, 3))
        assertFalse(canAddFamilyLink(existing, parent(3, 1)))
        assertFalse(canAddFamilyLink(existing, parent(1, 1)))
        assertTrue(canAddFamilyLink(existing, parent(4, 1)))
    }

    @Test
    fun existingParentsCanBeLinkedAsSpouses() {
        val existing = listOf(parent(1, 3), parent(2, 3))
        assertTrue(canAddFamilyLink(existing, spouse(1, 2)))
        assertFalse(canAddFamilyLink(existing, spouse(1, 3)))
        assertFalse(canAddFamilyLink(existing, parent(4, 3)))
    }

    @Test
    fun personCannotGetASecondSpouse() {
        val existing = listOf(spouse(1, 2))
        assertFalse(canAddFamilyLink(existing, spouse(1, 3)))
    }

    private fun parent(parent: Long, child: Long) =
        PersonLink(personId = parent, relatedPersonId = child, type = PersonLink.PARENT)

    private fun spouse(first: Long, second: Long) =
        PersonLink(personId = first, relatedPersonId = second, type = PersonLink.SPOUSE)
}
