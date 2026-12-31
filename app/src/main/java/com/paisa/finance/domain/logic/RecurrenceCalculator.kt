package com.paisa.finance.domain.logic

import com.paisa.finance.domain.model.RecurrenceFrequency
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object RecurrenceCalculator {

    fun nextOccurrenceDate(
        fromDate: LocalDate,
        frequency: RecurrenceFrequency,
        intervalDays: Int = 1
    ): LocalDate = when (frequency) {
        RecurrenceFrequency.DAILY -> fromDate.plusDays(1)
        RecurrenceFrequency.WEEKLY -> fromDate.plusWeeks(1)
        RecurrenceFrequency.MONTHLY -> fromDate.plusMonths(1)
        RecurrenceFrequency.YEARLY -> fromDate.plusYears(1)
        RecurrenceFrequency.CUSTOM_DAYS -> fromDate.plusDays(intervalDays.coerceAtLeast(1).toLong())
    }

    fun nextOccurrenceMillis(
        currentMillis: Long,
        frequency: RecurrenceFrequency,
        intervalDays: Int = 1,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zdt = Instant.ofEpochMilli(currentMillis).atZone(zone)
        val nextDate = nextOccurrenceDate(zdt.toLocalDate(), frequency, intervalDays)
        return nextDate.atTime(zdt.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
    }

    /**
     * Returns all due occurrence timestamps up to [nowMillis], capped safely at [maxBatch]
     * to prevent runaway loops if a schedule was untouched for years.
     */
    fun dueOccurrences(
        nextDueMillis: Long,
        frequency: RecurrenceFrequency,
        intervalDays: Int,
        nowMillis: Long,
        endDateMillis: Long? = null,
        maxBatch: Int = 60
    ): List<Long> {
        if (nextDueMillis > nowMillis) return emptyList()
        val results = mutableListOf<Long>()
        var cursor = nextDueMillis
        while (cursor <= nowMillis && results.size < maxBatch) {
            if (endDateMillis != null && cursor > endDateMillis) break
            results += cursor
            val next = nextOccurrenceMillis(cursor, frequency, intervalDays)
            if (next <= cursor) break
            cursor = next
        }
        return results
    }

    /**
     * Stable deterministic occurrence key used with Room unique index to guarantee zero duplicate postings.
     */
    fun occurrenceKey(recurringId: String, occurrenceDateMillis: Long): String {
        val date = Instant.ofEpochMilli(occurrenceDateMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return "${recurringId}_${date}"
    }
}
