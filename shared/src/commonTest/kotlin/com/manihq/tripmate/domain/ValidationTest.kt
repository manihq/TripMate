package com.manihq.tripmate.domain

import com.manihq.tripmate.core.ValidationError.Field
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.validation.ExpenseValidator
import com.manihq.tripmate.domain.validation.ItineraryValidator
import com.manihq.tripmate.domain.validation.TripValidator
import com.manihq.tripmate.testing.expenseInput
import com.manihq.tripmate.testing.itineraryInput
import com.manihq.tripmate.testing.tripInput
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ValidationTest {

    private val start = LocalDate(2026, 4, 1)
    private val end = LocalDate(2026, 4, 5)
    private val travelers = listOf("Asha", "Ben")

    private fun tripFields(vararg overrides: Pair<String, Any?>) = TripValidator.validate(
        tripInput().let { base ->
            overrides.fold(base) { input, (key, value) ->
                when (key) {
                    "title" -> input.copy(title = value as String)
                    "start" -> input.copy(startDate = value as LocalDate?)
                    "end" -> input.copy(endDate = value as LocalDate?)
                    "budget" -> input.copy(budgetMajor = value as Double?)
                    "currency" -> input.copy(currencyCode = value as String)
                    "travelers" -> @Suppress("UNCHECKED_CAST") input.copy(travelers = value as List<String>)
                    else -> error("unknown key $key")
                }
            }
        },
    ).map { it.field }

    @Test
    fun validTripHasNoErrors() {
        assertTrue(tripFields().isEmpty())
    }

    @Test
    fun endBeforeStartIsRejected() {
        assertEquals(listOf(Field.DATE_RANGE), tripFields("start" to end, "end" to start))
    }

    @Test
    fun singleDayTripIsAllowed() {
        assertTrue(tripFields("start" to start, "end" to start).isEmpty())
    }

    @Test
    fun missingDatesAreReported() {
        assertEquals(listOf(Field.START_DATE, Field.END_DATE), tripFields("start" to null, "end" to null))
    }

    @Test
    fun tripsLongerThanAYearAreRejected() {
        assertEquals(listOf(Field.DATE_RANGE), tripFields("end" to LocalDate(2027, 4, 1)))
    }

    @Test
    fun blankTitleNegativeBudgetAndBadCurrencyAreRejected() {
        assertEquals(listOf(Field.TITLE, Field.BUDGET, Field.CURRENCY), tripFields("title" to "  ", "budget" to -1.0, "currency" to "XXX"))
    }

    @Test
    fun duplicateTravelersAreRejectedCaseInsensitively() {
        assertEquals(listOf(Field.TRAVELERS), tripFields("travelers" to listOf("Asha", "asha ")))
        assertEquals(listOf("Asha", "Ben"), TripValidator.normalizeTravelers(listOf(" Asha", "", "Ben", "ASHA")))
    }

    @Test
    fun activityMustBeInsideTripAndEndAfterStart() {
        val outside = itineraryInput("t", "Hike", LocalDate(2026, 4, 9))
        assertEquals(listOf(Field.DATE), ItineraryValidator.validate(outside, start, end).map { it.field })

        val backwards = itineraryInput("t", "Hike", start, LocalTime(10, 0), LocalTime(9, 0))
        assertEquals(listOf(Field.TIME_RANGE), ItineraryValidator.validate(backwards, start, end).map { it.field })
    }

    @Test
    fun invalidExpenseAmountsAreRejected() {
        fun fieldsFor(amount: Double?) =
            ExpenseValidator.validate(expenseInput("t", "Taxi", amount, "Asha", Currency.USD, start), travelers, start, end).map { it.field }
        assertEquals(listOf(Field.AMOUNT), fieldsFor(0.0))
        assertEquals(listOf(Field.AMOUNT), fieldsFor(-5.0))
        assertEquals(listOf(Field.AMOUNT), fieldsFor(null))
        assertEquals(listOf(Field.AMOUNT), fieldsFor(Double.NaN))
        assertEquals(listOf(Field.AMOUNT), fieldsFor(1e12))
        assertTrue(fieldsFor(12.5).isEmpty())
    }

    @Test
    fun expensePayerAndParticipantsMustBeTravelers() {
        val input = expenseInput("t", "Taxi", 10.0, "Zoe", Currency.USD, start, splitBetween = listOf("Asha", "Zoe"))
        assertEquals(listOf(Field.PAID_BY, Field.SPLIT_BETWEEN), ExpenseValidator.validate(input, travelers, start, end).map { it.field })
    }

    @Test
    fun expensesCanBePaidUpToAMonthBeforeTheTrip() {
        fun fieldsOn(date: LocalDate) =
            ExpenseValidator.validate(expenseInput("t", "Flights", 300.0, "Asha", Currency.USD, date), travelers, start, end).map { it.field }
        assertTrue(fieldsOn(LocalDate(2026, 3, 2)).isEmpty())
        assertEquals(listOf(Field.DATE), fieldsOn(LocalDate(2026, 2, 1)))
    }
}
