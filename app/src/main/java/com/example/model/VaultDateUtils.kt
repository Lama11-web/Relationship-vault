package com.example.model

import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class RelationshipDuration(
    val years: Int,
    val months: Int,
    val days: Int
) {
    val compactText: String
        get() = buildString {
            if (years > 0) append("${years}y ")
            if (months > 0 || years > 0) append("${months}m ")
            append("${days}d")
        }.trim()

    val verboseText: String
        get() {
            val parts = mutableListOf<String>()
            if (years > 0) parts += "$years ${if (years == 1) "year" else "years"}"
            if (months > 0) parts += "$months ${if (months == 1) "month" else "months"}"
            if (days > 0 || parts.isEmpty()) parts += "$days ${if (days == 1) "day" else "days"}"
            return parts.joinToString(", ")
        }
}

object VaultDateUtils {
    private val displayFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val shortFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    private val monthDayFormatter = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault())

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun formatEpochDay(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(displayFormatter)

    fun formatYear(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).year.toString()

    fun formatMonthDay(month: Int, dayOfMonth: Int): String {
        val safeMonth = month.coerceIn(1, 12)
        val maxDay = LocalDate.of(2024, safeMonth, 1).lengthOfMonth()
        val safeDay = dayOfMonth.coerceIn(1, maxDay)
        return LocalDate.of(2024, safeMonth, safeDay).format(monthDayFormatter)
    }

    fun formatDateRange(
        startEpochDay: Long,
        endEpochDay: Long?,
        status: RelationshipStatus
    ): String {
        val startStr = formatEpochDay(startEpochDay)
        return when {
            status == RelationshipStatus.CURRENT -> "Since $startStr"
            endEpochDay != null -> "${LocalDate.ofEpochDay(startEpochDay).year} – ${LocalDate.ofEpochDay(endEpochDay).year}"
            else -> "Started $startStr"
        }
    }

    fun calculateDuration(
        startEpochDay: Long,
        endEpochDay: Long?,
        status: RelationshipStatus,
        today: LocalDate = LocalDate.now()
    ): RelationshipDuration {
        val start = LocalDate.ofEpochDay(startEpochDay)
        val effectiveEnd = when {
            status == RelationshipStatus.CURRENT -> today
            endEpochDay != null -> LocalDate.ofEpochDay(endEpochDay)
            else -> today
        }
        if (effectiveEnd.isBefore(start)) {
            return RelationshipDuration(0, 0, 0)
        }
        val period = Period.between(start, effectiveEnd)
        return RelationshipDuration(
            years = period.years,
            months = period.months,
            days = period.days
        )
    }

    fun nextOccurrenceDate(
        month: Int,
        dayOfMonth: Int,
        year: Int?,
        recurringYearly: Boolean,
        today: LocalDate = LocalDate.now()
    ): LocalDate {
        val safeMonth = month.coerceIn(1, 12)
        if (!recurringYearly && year != null) {
            val maxDay = LocalDate.of(year, safeMonth, 1).lengthOfMonth()
            return LocalDate.of(year, safeMonth, dayOfMonth.coerceIn(1, maxDay))
        }
        val thisYearMax = LocalDate.of(today.year, safeMonth, 1).lengthOfMonth()
        val candidateThisYear = LocalDate.of(today.year, safeMonth, dayOfMonth.coerceIn(1, thisYearMax))
        return if (!candidateThisYear.isBefore(today)) {
            candidateThisYear
        } else {
            val nextYear = today.year + 1
            val nextYearMax = LocalDate.of(nextYear, safeMonth, 1).lengthOfMonth()
            LocalDate.of(nextYear, safeMonth, dayOfMonth.coerceIn(1, nextYearMax))
        }
    }

    fun daysUntil(date: ImportantDate, today: LocalDate = LocalDate.now()): Long {
        val next = nextOccurrenceDate(
            month = date.month.toInt(),
            dayOfMonth = date.dayOfMonth.toInt(),
            year = date.year?.toInt(),
            recurringYearly = date.recurringYearly,
            today = today
        )
        return ChronoUnit.DAYS.between(today, next)
    }

    fun timeGreeting(name: String?): String {
        val hour = java.time.LocalTime.now().hour
        val base = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        val firstName = name?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
        return if (firstName != null) "$base, $firstName" else base
    }
}
