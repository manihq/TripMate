package com.manihq.tripmate.ios

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Helpers for converting between Swift `Date` components and kotlinx-datetime types without exposing
 * kotlinx-datetime's API surface to Swift code.
 */
object DateBridge {
    fun date(year: Int, month: Int, day: Int): LocalDate = LocalDate(year, month, day)
    fun time(hour: Int, minute: Int): LocalTime = LocalTime(hour, minute)

    fun year(date: LocalDate): Int = date.year
    fun month(date: LocalDate): Int = date.monthNumber
    fun day(date: LocalDate): Int = date.dayOfMonth
    fun hour(time: LocalTime): Int = time.hour
    fun minute(time: LocalTime): Int = time.minute

    fun isSameDay(a: LocalDate, b: LocalDate): Boolean = a == b
}
