package com.manihq.tripmate.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil

data class Trip(
    val id: String,
    val title: String,
    val description: String,
    val destination: String,
    val destinationId: String?,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val coverImage: String?,
    val totalBudget: Money,
    val travelers: List<String>,
    val status: TripStatus,
    val createdAt: Long,
) {
    val currency: Currency get() = totalBudget.currency

    /** Inclusive number of days, e.g. a trip from the 1st to the 3rd lasts 3 days. */
    val durationDays: Int get() = startDate.daysUntil(endDate) + 1

    /** Every calendar day of the trip, used for the itinerary day tabs. */
    val days: List<LocalDate>
        get() = (0 until durationDays).map { LocalDate.fromEpochDays(startDate.toEpochDays() + it) }
}

enum class TripStatus {
    UPCOMING, ONGOING, COMPLETED;

    companion object {
        fun resolve(start: LocalDate, end: LocalDate, today: LocalDate): TripStatus = when {
            today < start -> UPCOMING
            today > end -> COMPLETED
            else -> ONGOING
        }
    }
}

data class ItineraryItem(
    val id: String,
    val tripId: String,
    val title: String,
    val description: String,
    val location: String,
    val date: LocalDate,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val category: ActivityCategory,
    val notes: String,
    val orderIndex: Int,
)

enum class ActivityCategory(val label: String) {
    SIGHTSEEING("Sightseeing"),
    FOOD("Food & drink"),
    TRANSPORT("Transport"),
    LODGING("Lodging"),
    ACTIVITY("Activity"),
    SHOPPING("Shopping"),
    OTHER("Other"),
}

data class Expense(
    val id: String,
    val tripId: String,
    val title: String,
    val amount: Money,
    val category: ExpenseCategory,
    val paidBy: String,
    val date: LocalDate,
    val notes: String,
    /** Travelers sharing this expense. Empty means "everyone on the trip". */
    val splitBetween: List<String>,
    val createdAt: Long,
) {
    val currency: Currency get() = amount.currency
}

enum class ExpenseCategory(val label: String) {
    ACCOMMODATION("Accommodation"),
    FOOD("Food & drink"),
    TRANSPORT("Transport"),
    ACTIVITIES("Activities"),
    SHOPPING("Shopping"),
    OTHER("Other"),
}

data class Destination(
    val id: String,
    val name: String,
    val country: String,
    val description: String,
    val imageUrl: String,
    val latitude: Double,
    val longitude: Double,
    val rating: Double,
    val tags: List<String>,
    val bestSeason: String,
    val isSaved: Boolean = false,
)

data class SavedPlace(
    val id: String,
    val destinationId: String,
    val name: String,
    val location: String,
    val category: PlaceCategory,
    val savedAt: Long,
)

enum class PlaceCategory(val label: String) {
    CITY("City"), BEACH("Beach"), NATURE("Nature"), CULTURE("Culture"), ADVENTURE("Adventure");

    companion object {
        /** Picks a category from a destination's tags; the first matching tag wins. */
        fun fromTags(tags: List<String>): PlaceCategory {
            val lowered = tags.map { it.lowercase() }
            return entries.firstOrNull { category -> category.name.lowercase() in lowered } ?: CITY
        }
    }
}

data class UserProfile(
    val name: String,
    val homeCurrency: Currency,
    val themeMode: ThemeMode,
    val notificationsEnabled: Boolean,
    val hasCompletedOnboarding: Boolean,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }
