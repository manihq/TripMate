package com.manihq.tripmate.android.viewmodel

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.model.UserProfile
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.ItineraryRepository
import com.manihq.tripmate.domain.repository.ProfileRepository
import com.manihq.tripmate.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/* In-memory repository doubles. ViewModels are tested against real shared use cases on top of these. */

class FixedTime(private val today: LocalDate = LocalDate(2026, 3, 1)) : TimeProvider {
    private var now = 1_000L
    override fun nowEpochMillis(): Long = now++
    override fun today(): LocalDate = today
}

class CountingIds : IdGenerator {
    private var next = 0
    override fun newId(): String = "id-${++next}"
}

class FakeTripRepository(initial: List<Trip> = emptyList()) : TripRepository {
    val trips = MutableStateFlow(initial)
    override fun observeTrips(): Flow<List<Trip>> = trips.map { list -> list.sortedBy { it.startDate } }
    override fun observeTrip(id: String): Flow<Trip?> = trips.map { list -> list.firstOrNull { it.id == id } }
    override suspend fun getTrip(id: String): AppResult<Trip> =
        trips.value.firstOrNull { it.id == id }?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.NotFound("trip", id))
    override suspend fun createTrip(trip: Trip): AppResult<Trip> { trips.update { it + trip }; return AppResult.Success(trip) }
    override suspend fun updateTrip(trip: Trip): AppResult<Trip> { trips.update { list -> list.map { if (it.id == trip.id) trip else it } }; return AppResult.Success(trip) }
    override suspend fun deleteTrip(id: String): AppResult<Unit> { trips.update { list -> list.filterNot { it.id == id } }; return AppResult.Success(Unit) }
}

class FakeItineraryRepository : ItineraryRepository {
    private val items = MutableStateFlow<List<ItineraryItem>>(emptyList())
    override fun observeItinerary(tripId: String): Flow<List<ItineraryItem>> = items.map { list -> list.filter { it.tripId == tripId } }
    override suspend fun getItem(id: String): AppResult<ItineraryItem> = AppResult.Failure(AppError.NotFound("activity", id))
    override suspend fun addItem(item: ItineraryItem): AppResult<ItineraryItem> { items.update { it + item }; return AppResult.Success(item) }
    override suspend fun updateItem(item: ItineraryItem): AppResult<ItineraryItem> = AppResult.Success(item)
    override suspend fun deleteItem(id: String): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun reorderDay(tripId: String, date: LocalDate, orderedIds: List<String>): AppResult<Unit> = AppResult.Success(Unit)
}

class FakeExpenseRepository : ExpenseRepository {
    val expenses = MutableStateFlow<List<Expense>>(emptyList())
    override fun observeExpenses(tripId: String): Flow<List<Expense>> = expenses.map { list -> list.filter { it.tripId == tripId } }
    override fun observeRecentExpenses(limit: Int): Flow<List<Expense>> = expenses.map { it.take(limit) }
    override suspend fun getExpense(id: String): AppResult<Expense> =
        expenses.value.firstOrNull { it.id == id }?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.NotFound("expense", id))
    override suspend fun addExpense(expense: Expense): AppResult<Expense> { expenses.update { it + expense }; return AppResult.Success(expense) }
    override suspend fun updateExpense(expense: Expense): AppResult<Expense> = AppResult.Success(expense)
    override suspend fun deleteExpense(id: String): AppResult<Unit> { expenses.update { list -> list.filterNot { it.id == id } }; return AppResult.Success(Unit) }
}

class FakeDestinationRepository(private val destinations: List<Destination> = emptyList()) : DestinationRepository {
    override fun observeDestinations(): Flow<List<Destination>> = MutableStateFlow(destinations)
    override fun searchDestinations(query: String): Flow<List<Destination>> =
        MutableStateFlow(destinations.filter { it.name.contains(query, ignoreCase = true) })
    override fun observeDestination(id: String): Flow<Destination?> = MutableStateFlow(destinations.firstOrNull { it.id == id })
    override suspend fun refreshDestinations(): AppResult<Int> = AppResult.Success(destinations.size)
}

class FakeProfileRepository(name: String = "Mani") : ProfileRepository {
    private val profile = MutableStateFlow(UserProfile(name, Currency.EUR, ThemeMode.SYSTEM, notificationsEnabled = false, hasCompletedOnboarding = true))
    override fun observeProfile(): Flow<UserProfile> = profile
    override suspend fun updateProfile(transform: (UserProfile) -> UserProfile): AppResult<UserProfile> {
        profile.update(transform)
        return AppResult.Success(profile.value)
    }
}

fun trip(id: String, start: LocalDate, end: LocalDate, status: TripStatus, title: String = id) = Trip(
    id = id, title = title, description = "", destination = "Somewhere, Earth", destinationId = null,
    startDate = start, endDate = end, coverImage = null, totalBudget = Money(100_000, Currency.EUR),
    travelers = listOf("Mani", "Aarav"), status = status, createdAt = 0,
)
