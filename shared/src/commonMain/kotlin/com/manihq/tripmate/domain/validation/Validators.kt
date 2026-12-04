package com.manihq.tripmate.domain.validation

import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.core.ValidationError.Field
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil

/** Input for creating or editing a trip, as typed by the user (already parsed into typed values). */
data class TripInput(
    val title: String,
    val description: String,
    val destination: String,
    val destinationId: String?,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val budgetMajor: Double?,
    val currencyCode: String,
    val travelers: List<String>,
    val coverImage: String?,
)

data class ItineraryInput(
    val tripId: String,
    val title: String,
    val description: String,
    val location: String,
    val date: LocalDate?,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val categoryName: String,
    val notes: String,
)

data class ExpenseInput(
    val tripId: String,
    val title: String,
    val amountMajor: Double?,
    val currencyCode: String,
    val categoryName: String,
    val paidBy: String,
    val date: LocalDate?,
    val notes: String,
    val splitBetween: List<String>,
)

object TripValidator {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_TRIP_DAYS = 365

    fun validate(input: TripInput): List<ValidationError> = buildList {
        if (input.title.isBlank()) add(ValidationError(Field.TITLE, "Give your trip a name."))
        else if (input.title.trim().length > MAX_TITLE_LENGTH) add(ValidationError(Field.TITLE, "Keep the name under $MAX_TITLE_LENGTH characters."))
        if (input.destination.isBlank()) add(ValidationError(Field.DESTINATION, "Where are you going?"))
        if (input.startDate == null) add(ValidationError(Field.START_DATE, "Choose a start date."))
        if (input.endDate == null) add(ValidationError(Field.END_DATE, "Choose an end date."))
        if (input.startDate != null && input.endDate != null) {
            if (input.endDate < input.startDate) {
                add(ValidationError(Field.DATE_RANGE, "The trip can't end before it starts."))
            } else if (input.startDate.daysUntil(input.endDate) + 1 > MAX_TRIP_DAYS) {
                add(ValidationError(Field.DATE_RANGE, "Trips can be at most $MAX_TRIP_DAYS days long."))
            }
        }
        val budget = input.budgetMajor
        if (budget == null || budget.isNaN() || budget < 0) add(ValidationError(Field.BUDGET, "Enter a budget of zero or more."))
        if (com.manihq.tripmate.domain.model.Currency.fromCode(input.currencyCode) == null) {
            add(ValidationError(Field.CURRENCY, "Choose a supported currency."))
        }
        val travelers = normalizeTravelers(input.travelers)
        if (travelers.isEmpty()) add(ValidationError(Field.TRAVELERS, "Add at least one traveler."))
        if (travelers.size != input.travelers.count { it.isNotBlank() }) {
            add(ValidationError(Field.TRAVELERS, "Each traveler needs a different name."))
        }
    }

    /** Trims names and drops blanks and case-insensitive duplicates, keeping the first spelling. */
    fun normalizeTravelers(names: List<String>): List<String> =
        names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
}

object ItineraryValidator {
    fun validate(input: ItineraryInput, tripStart: LocalDate, tripEnd: LocalDate): List<ValidationError> = buildList {
        if (input.title.isBlank()) add(ValidationError(Field.TITLE, "Give the activity a name."))
        val date = input.date
        if (date == null) add(ValidationError(Field.DATE, "Choose the day of this activity."))
        else if (date < tripStart || date > tripEnd) add(ValidationError(Field.DATE, "The activity must be during the trip."))
        if (input.startTime != null && input.endTime != null && input.endTime <= input.startTime) {
            add(ValidationError(Field.TIME_RANGE, "The end time must be after the start time."))
        }
        if (com.manihq.tripmate.domain.model.ActivityCategory.entries.none { it.name == input.categoryName }) {
            add(ValidationError(Field.CATEGORY, "Choose a category."))
        }
    }
}

object ExpenseValidator {
    /** Upper bound that keeps minor units well inside Long range and catches typos like 10000000000. */
    const val MAX_AMOUNT_MAJOR = 100_000_000.0

    fun validate(input: ExpenseInput, travelers: List<String>, tripStart: LocalDate, tripEnd: LocalDate): List<ValidationError> = buildList {
        if (input.title.isBlank()) add(ValidationError(Field.TITLE, "Describe the expense."))
        val amount = input.amountMajor
        when {
            amount == null || amount.isNaN() -> add(ValidationError(Field.AMOUNT, "Enter an amount."))
            amount <= 0.0 -> add(ValidationError(Field.AMOUNT, "The amount must be greater than zero."))
            amount > MAX_AMOUNT_MAJOR -> add(ValidationError(Field.AMOUNT, "That amount looks too large."))
        }
        if (com.manihq.tripmate.domain.model.Currency.fromCode(input.currencyCode) == null) {
            add(ValidationError(Field.CURRENCY, "Choose a supported currency."))
        }
        if (com.manihq.tripmate.domain.model.ExpenseCategory.entries.none { it.name == input.categoryName }) {
            add(ValidationError(Field.CATEGORY, "Choose a category."))
        }
        if (input.paidBy.isBlank() || travelers.none { it == input.paidBy }) {
            add(ValidationError(Field.PAID_BY, "Choose who paid."))
        }
        val unknown = input.splitBetween.filter { it !in travelers }
        if (unknown.isNotEmpty()) add(ValidationError(Field.SPLIT_BETWEEN, "Split only between travelers on this trip."))
        val date = input.date
        if (date == null) add(ValidationError(Field.DATE, "Choose the date of the expense."))
        else if (date < tripStart.minusDays(30) || date > tripEnd.plusDays(30)) {
            // Bookings are often paid before the trip, so allow a month either side.
            add(ValidationError(Field.DATE, "The date should be within a month of the trip."))
        }
    }

    private fun LocalDate.plusDays(days: Int) = LocalDate.fromEpochDays(toEpochDays() + days)
    private fun LocalDate.minusDays(days: Int) = LocalDate.fromEpochDays(toEpochDays() - days)
}
