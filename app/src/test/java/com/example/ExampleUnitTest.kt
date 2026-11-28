package com.example

import com.example.model.ImportantDate
import com.example.model.ImportantDateType
import com.example.model.RelationshipStatus
import com.example.model.VaultDateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExampleUnitTest {

    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun calculateDuration_pastAndCurrent() {
        val start = LocalDate.of(2022, 1, 12).toEpochDay()
        val end = LocalDate.of(2024, 9, 24).toEpochDay()
        val pastDuration = VaultDateUtils.calculateDuration(
            startEpochDay = start,
            endEpochDay = end,
            status = RelationshipStatus.PAST,
            today = LocalDate.of(2026, 11, 28)
        )
        assertEquals(2, pastDuration.years)
        assertEquals(8, pastDuration.months)
        assertEquals(12, pastDuration.days)
        assertEquals("2y 8m 12d", pastDuration.compactText)

        val currentDuration = VaultDateUtils.calculateDuration(
            startEpochDay = start,
            endEpochDay = end,
            status = RelationshipStatus.CURRENT,
            today = LocalDate.of(2026, 11, 28)
        )
        assertEquals(4, currentDuration.years)
        assertEquals(10, currentDuration.months)
        assertEquals(16, currentDuration.days)
    }

    @Test
    fun daysUntil_upcomingAnniversary() {
        val today = LocalDate.of(2026, 11, 28)
        val date = ImportantDate(
            id = "d1",
            title = "Anniversary",
            dateType = ImportantDateType.ANNIVERSARY.name,
            month = 12,
            dayOfMonth = 26,
            recurringYearly = true
        )
        assertEquals(28L, VaultDateUtils.daysUntil(date, today))
    }
}
