package com.manihq.tripmate.testing

import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.datasource.DestinationRemoteDataSource
import com.manihq.tripmate.data.datasource.FakeDestinationRemoteDataSource
import com.manihq.tripmate.data.local.DatabaseSeeder
import com.manihq.tripmate.data.local.createDatabase
import com.manihq.tripmate.data.repository.DestinationRepositoryImpl
import com.manihq.tripmate.data.repository.ExpenseRepositoryImpl
import com.manihq.tripmate.data.repository.ItineraryRepositoryImpl
import com.manihq.tripmate.data.repository.ProfileRepositoryImpl
import com.manihq.tripmate.data.repository.SavedPlaceRepositoryImpl
import com.manihq.tripmate.data.repository.TripRepositoryImpl
import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.calculation.FixedRateCurrencyConverter
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.usecase.AddExpenseUseCase
import com.manihq.tripmate.domain.usecase.AddItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.domain.validation.ExpenseInput
import com.manihq.tripmate.domain.validation.ItineraryInput
import com.manihq.tripmate.domain.validation.TripInput
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.assertIs
import kotlin.test.fail

class FakeTimeProvider(
    var today: LocalDate = LocalDate(2026, 3, 1),
    var nowMillis: Long = 1_772_323_200_000L,
) : TimeProvider {
    override fun nowEpochMillis(): Long = nowMillis++
    override fun today(): LocalDate = today
}

class SequentialIdGenerator(private val prefix: String = "id") : IdGenerator {
    private var next = 1
    override fun newId(): String = "$prefix-${next++}"
}

class TestDispatchers(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

/** Real repositories and use cases over a fresh in-memory database. Only time, ids and network are faked. */
class TestEnvironment(
    dispatcher: CoroutineDispatcher,
    remote: DestinationRemoteDataSource = FakeDestinationRemoteDataSource(latencyMillis = 0),
) {
    val time = FakeTimeProvider()
    val ids = SequentialIdGenerator()
    val dispatchers = TestDispatchers(dispatcher)
    val driver = createTestDriver()
    val database = createDatabase(driver)
    val calculator = ExpenseCalculator(FixedRateCurrencyConverter())

    val trips = TripRepositoryImpl(database, time, dispatchers)
    val itinerary = ItineraryRepositoryImpl(database, time, dispatchers)
    val expenses = ExpenseRepositoryImpl(database, time, dispatchers)
    val destinations = DestinationRepositoryImpl(database, remote, time, dispatchers)
    val savedPlaces = SavedPlaceRepositoryImpl(database, ids, time, dispatchers)
    val profile = ProfileRepositoryImpl(database, dispatchers)
    val seeder = DatabaseSeeder(database, time, dispatchers)

    val createTrip = CreateTripUseCase(trips, ids, time)
    val addItem = AddItineraryItemUseCase(trips, itinerary, ids)
    val addExpense = AddExpenseUseCase(trips, expenses, ids, time)

    suspend fun givenTrip(
        title: String = "Kyoto",
        start: LocalDate = LocalDate(2026, 4, 1),
        end: LocalDate = LocalDate(2026, 4, 5),
        budget: Double = 1_000.0,
        currency: Currency = Currency.USD,
        travelers: List<String> = listOf("Asha", "Ben", "Chen"),
    ): Trip = createTrip(tripInput(title, start, end, budget, currency, travelers)).requireSuccess()

    suspend fun givenActivity(trip: Trip, title: String, date: LocalDate = trip.startDate, start: LocalTime? = null) =
        addItem(itineraryInput(trip.id, title, date, start)).requireSuccess()

    suspend fun givenExpense(trip: Trip, title: String, amount: Double, paidBy: String, currency: Currency = trip.currency) =
        addExpense(expenseInput(trip.id, title, amount, paidBy, currency, trip.startDate)).requireSuccess()
}

fun tripInput(
    title: String = "Kyoto",
    start: LocalDate? = LocalDate(2026, 4, 1),
    end: LocalDate? = LocalDate(2026, 4, 5),
    budget: Double? = 1_000.0,
    currency: Currency = Currency.USD,
    travelers: List<String> = listOf("Asha", "Ben", "Chen"),
) = TripInput(
    title = title,
    description = "",
    destination = "$title, Somewhere",
    destinationId = null,
    startDate = start,
    endDate = end,
    budgetMajor = budget,
    currencyCode = currency.code,
    travelers = travelers,
    coverImage = null,
)

fun itineraryInput(tripId: String, title: String, date: LocalDate?, start: LocalTime? = null, end: LocalTime? = null) = ItineraryInput(
    tripId = tripId,
    title = title,
    description = "",
    location = "",
    date = date,
    startTime = start,
    endTime = end,
    categoryName = "SIGHTSEEING",
    notes = "",
)

fun expenseInput(
    tripId: String,
    title: String,
    amount: Double?,
    paidBy: String,
    currency: Currency,
    date: LocalDate?,
    splitBetween: List<String> = emptyList(),
) = ExpenseInput(
    tripId = tripId,
    title = title,
    amountMajor = amount,
    currencyCode = currency.code,
    categoryName = "FOOD",
    paidBy = paidBy,
    date = date,
    notes = "",
    splitBetween = splitBetween,
)

fun <T> AppResult<T>.requireSuccess(): T = when (this) {
    is AppResult.Success -> data
    is AppResult.Failure -> fail("Expected success but got $error")
}

inline fun <reified E> AppResult<*>.requireFailure(): E {
    val failure = assertIs<AppResult.Failure>(this, "Expected a failure but got $this")
    return assertIs<E>(failure.error)
}
