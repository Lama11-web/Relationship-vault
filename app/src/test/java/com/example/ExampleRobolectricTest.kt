package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ImportantDate
import com.example.model.ImportantDateType
import com.example.model.RelationshipStatus
import com.example.model.VaultDateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Relationship Vault", appName)
    }

    @Test
    fun `calculate duration for current and past relationships`() {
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
    fun `calculate days until upcoming anniversary`() {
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
