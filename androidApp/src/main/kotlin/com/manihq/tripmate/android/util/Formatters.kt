package com.manihq.tripmate.android.util

import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.MoneyFormatter
import com.manihq.tripmate.domain.model.Trip
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toKotlinLocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Locale-aware formatting for Android. Money goes through shared code (platform formatter, device locale) so both apps match. */
object Formatters {
    private val dayMonth get() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    private val dayMonthYear get() = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val weekdayDayMonth get() = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
    private val time get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    fun money(money: Money): String = MoneyFormatter.formatLocalized(money)
    fun moneyCompact(money: Money): String = MoneyFormatter.formatCompact(money)

    fun date(date: LocalDate): String = date.toJavaLocalDate().format(dayMonthYear)
    fun shortDate(date: LocalDate): String = date.toJavaLocalDate().format(dayMonth)
    fun weekday(date: LocalDate): String = date.toJavaLocalDate().format(weekdayDayMonth)
    fun time(value: LocalTime): String = value.toJavaLocalTime().format(time)

    fun dateRange(start: LocalDate, end: LocalDate): String = when {
        start == end -> date(start)
        start.year == end.year -> "${shortDate(start)} – ${date(end)}"
        else -> "${date(start)} – ${date(end)}"
    }

    fun tripDates(trip: Trip): String = "${dateRange(trip.startDate, trip.endDate)} · ${trip.durationDays} ${if (trip.durationDays == 1) "day" else "days"}"

    fun timeRange(start: LocalTime?, end: LocalTime?): String? = when {
        start != null && end != null -> "${time(start)} – ${time(end)}"
        start != null -> time(start)
        else -> null
    }

    /** Material3 date pickers work in UTC epoch millis. */
    fun toPickerMillis(date: LocalDate): Long = date.toJavaLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun fromPickerMillis(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toKotlinLocalDate()
}
