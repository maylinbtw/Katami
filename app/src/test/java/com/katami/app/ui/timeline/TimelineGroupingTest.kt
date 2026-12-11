package com.katami.app.ui.timeline

import com.katami.app.data.local.entity.Node
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineGroupingTest {
    @Test
    fun sortsDecadesAndYearsAndKeepsUndatedItems() {
        val lastOfCentury = item(1, 1899)
        val laterInDecade = item(2, 1909)
        val firstOfCentury = item(3, 1900)
        val sameYear = item(4, 1900)
        val nextDecade = item(5, 1910)
        val early = item(6, 1)
        val undated = item(7, null)

        val periods = groupTimeline(
            listOf(undated, laterInDecade, nextDecade, sameYear, lastOfCentury, firstOfCentury, early)
        )

        assertEquals(listOf(0, 1890, 1900, 1910, null), periods.map { it.decade })
        assertEquals(listOf(1900, 1909), periods[2].nodesByYear.keys.toList())
        assertEquals(listOf(sameYear, firstOfCentury), periods[2].nodesByYear[1900])
        assertEquals(3, periods[2].itemCount)
        assertEquals(listOf(undated), periods.last().nodesByYear[null])
    }

    @Test
    fun emptyArchiveHasNoPeriods() {
        assertEquals(emptyList<TimelinePeriod>(), groupTimeline(emptyList()))
    }

    private fun item(id: Long, year: Int?) =
        Node(id = id, title = "Предмет $id", year = year, origin = "", photoUri = null)
}
