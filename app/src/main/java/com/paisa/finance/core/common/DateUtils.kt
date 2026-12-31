package com.paisa.finance.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    private val defaultZone: ZoneId
        get() = ZoneId.systemDefault()

    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val shortMonthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    private val dayTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun epochMillisToLocalDate(millis: Long, zone: ZoneId = defaultZone): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun localDateToStartOfDayMillis(date: LocalDate, zone: ZoneId = defaultZone): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun localDateToEndOfDayMillis(date: LocalDate, zone: ZoneId = defaultZone): Long =
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

    fun monthBounds(yearMonth: YearMonth, zone: ZoneId = defaultZone): Pair<Long, Long> {
        val start = localDateToStartOfDayMillis(yearMonth.atDay(1), zone)
        val end = localDateToEndOfDayMillis(yearMonth.atEndOfMonth(), zone)
        return start to end
    }

    fun yearBounds(year: Int, zone: ZoneId = defaultZone): Pair<Long, Long> {
        val start = localDateToStartOfDayMillis(LocalDate.of(year, 1, 1), zone)
        val end = localDateToEndOfDayMillis(LocalDate.of(year, 12, 31), zone)
        return start to end
    }

    fun todayBounds(nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = defaultZone): Pair<Long, Long> {
        val today = epochMillisToLocalDate(nowMillis, zone)
        return localDateToStartOfDayMillis(today, zone) to localDateToEndOfDayMillis(today, zone)
    }

    fun formatShortDate(millis: Long): String =
        epochMillisToLocalDate(millis).format(shortDateFormatter)

    fun formatFullDate(millis: Long): String =
        epochMillisToLocalDate(millis).format(fullDateFormatter)

    fun formatRelativeDate(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val date = epochMillisToLocalDate(millis)
        val today = epochMillisToLocalDate(nowMillis)
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            today.plusDays(1) -> "Tomorrow"
            else -> if (date.year == today.year) date.format(shortDateFormatter) else date.format(fullDateFormatter)
        }
    }

    fun formatTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(defaultZone).toLocalTime().format(dayTimeFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(monthYearFormatter)

    fun formatShortMonthYear(yearMonth: YearMonth): String = yearMonth.format(shortMonthYearFormatter)

    fun formatIsoDate(date: LocalDate): String = date.format(isoDateFormatter)

    fun monthKey(yearMonth: YearMonth): String =
        "${yearMonth.year}-${yearMonth.monthValue.toString().padStart(2, '0')}"

    fun parseMonthKey(key: String): YearMonth = runCatching {
        YearMonth.parse(key)
    }.getOrElse { YearMonth.now() }
}
