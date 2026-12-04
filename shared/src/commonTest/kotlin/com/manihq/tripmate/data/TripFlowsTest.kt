package com.manihq.tripmate.data

import app.cash.turbine.test
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.usecase.DeleteTripUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.UpdateTripUseCase
import com.manihq.tripmate.testing.TestEnvironment
import com.manihq.tripmate.testing.requireFailure
import com.manihq.tripmate.testing.requireSuccess
import com.manihq.tripmate.testing.tripInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TripFlowsTest {

    @Test
    fun createTripPersistsNormalizedValues() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.createTrip(tripInput(title = "  Kyoto  ", budget = 1234.56, travelers = listOf("Asha", " Ben ", ""))).requireSuccess()

        val stored = env.trips.getTrip(trip.id).requireSuccess()
        assertEquals("Kyoto", stored.title)
        assertEquals(Money(123_456, Currency.USD), stored.totalBudget)
        assertEquals(listOf("Asha", "Ben"), stored.travelers)
        assertEquals(5, stored.durationDays)
        assertEquals(TripStatus.UPCOMING, stored.status)
    }

    @Test
    fun invalidTripIsNotStored() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val error = env.createTrip(tripInput(start = LocalDate(2026, 4, 5), end = LocalDate(2026, 4, 1))).requireFailure<AppError.Validation>()
        assertEquals("The trip can't end before it starts.", error.userMessage)
        assertTrue(env.trips.observeTrips().first().isEmpty())
    }

    @Test
    fun statusFollowsToday() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip(start = LocalDate(2026, 3, 1), end = LocalDate(2026, 3, 3))
        assertEquals(TripStatus.ONGOING, trip.status)
        env.time.today = LocalDate(2026, 3, 4)
        assertEquals(TripStatus.COMPLETED, env.trips.getTrip(trip.id).requireSuccess().status)
    }

    @Test
    fun updateTripChangesFieldsButKeepsIdentity() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val updated = UpdateTripUseCase(env.trips, env.time)(trip.id, tripInput(title = "Kyoto & Nara", budget = 2_000.0, currency = Currency.JPY)).requireSuccess()

        assertEquals(trip.id, updated.id)
        assertEquals(trip.createdAt, updated.createdAt)
        assertEquals("Kyoto & Nara", updated.title)
        assertEquals(Money(2_000, Currency.JPY), updated.totalBudget)
    }

    @Test
    fun updatingMissingTripReturnsNotFound() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val error = UpdateTripUseCase(env.trips, env.time)("missing", tripInput()).requireFailure<AppError.NotFound>()
        assertEquals("trip", error.entity)
    }

    @Test
    fun deleteTripCascadesToItineraryAndExpenses() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        env.givenActivity(trip, "Temple")
        env.givenExpense(trip, "Lunch", 30.0, "Asha")

        DeleteTripUseCase(env.trips)(trip.id).requireSuccess()

        assertNull(env.trips.observeTrip(trip.id).first())
        assertTrue(env.itinerary.observeItinerary(trip.id).first().isEmpty())
        assertTrue(env.expenses.observeExpenses(trip.id).first().isEmpty())
        DeleteTripUseCase(env.trips)(trip.id).requireFailure<AppError.NotFound>()
    }

    @Test
    fun tripListEmitsOnEveryChange() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        GetTripsUseCase(env.trips)().test {
            assertEquals(emptyList(), awaitItem())
            env.givenTrip(title = "Later", start = LocalDate(2026, 6, 1), end = LocalDate(2026, 6, 2))
            assertEquals(listOf("Later"), awaitItem().map { it.title })
            env.givenTrip(title = "Sooner", start = LocalDate(2026, 5, 1), end = LocalDate(2026, 5, 2))
            assertEquals(listOf("Sooner", "Later"), awaitItem().map { it.title })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tripDetailsCombineBudgetItineraryAndExpenses() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip(budget = 1_000.0)
        env.givenActivity(trip, "Temple")
        env.givenExpense(trip, "Hotel", 600.0, "Asha")
        env.givenExpense(trip, "Dinner", 100.0, "Ben")

        val details = GetTripDetailsUseCase(env.trips, env.itinerary, env.expenses, env.destinations, env.calculator)(trip.id).first()
        assertNotNull(details)
        assertEquals(Money(70_000, Currency.USD), details.budget.spent)
        assertEquals(Money(30_000, Currency.USD), details.budget.remaining)
        assertEquals(70, details.budget.usagePercent)
        assertEquals(1, details.itineraryCount)
        assertEquals(2, details.expenseSummary.expenseCount)
    }
}
