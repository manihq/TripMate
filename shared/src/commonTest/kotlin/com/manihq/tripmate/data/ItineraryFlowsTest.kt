package com.manihq.tripmate.data

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.domain.usecase.DeleteItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.GetItineraryUseCase
import com.manihq.tripmate.domain.usecase.ReorderItineraryUseCase
import com.manihq.tripmate.domain.usecase.UpdateItineraryItemUseCase
import com.manihq.tripmate.testing.TestEnvironment
import com.manihq.tripmate.testing.itineraryInput
import com.manihq.tripmate.testing.requireFailure
import com.manihq.tripmate.testing.requireSuccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class ItineraryFlowsTest {

    private suspend fun TestEnvironment.dayTitles(tripId: String, date: LocalDate) =
        GetItineraryUseCase(trips, itinerary)(tripId).first().first { it.date == date }.items.map { it.title }

    @Test
    fun activitiesAreAppendedInOrderPerDay() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val day2 = LocalDate(2026, 4, 2)
        val a = env.givenActivity(trip, "A")
        val b = env.givenActivity(trip, "B")
        val c = env.givenActivity(trip, "C", date = day2)

        assertEquals(listOf(0, 1), listOf(a.orderIndex, b.orderIndex))
        assertEquals(0, c.orderIndex)
    }

    @Test
    fun itineraryIncludesEveryTripDay() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        env.givenActivity(trip, "Arrive")

        val days = GetItineraryUseCase(env.trips, env.itinerary)(trip.id).first()
        assertEquals(5, days.size)
        assertEquals((1..5).toList(), days.map { it.dayNumber })
        assertEquals(listOf(1, 0, 0, 0, 0), days.map { it.items.size })
    }

    @Test
    fun reorderingPersistsTheNewOrder() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        listOf("A", "B", "C").forEach { env.givenActivity(trip, it) }
        val day = GetItineraryUseCase(env.trips, env.itinerary)(trip.id).first().first()

        ReorderItineraryUseCase(env.itinerary)(day, fromIndex = 2, toIndex = 0).requireSuccess()

        assertEquals(listOf("C", "A", "B"), env.dayTitles(trip.id, trip.startDate))
    }

    @Test
    fun deletingCompactsTheRemainingOrder() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val a = env.givenActivity(trip, "A")
        env.givenActivity(trip, "B")
        env.givenActivity(trip, "C")

        DeleteItineraryItemUseCase(env.itinerary)(a.id).requireSuccess()

        val items = GetItineraryUseCase(env.trips, env.itinerary)(trip.id).first().first().items
        assertEquals(listOf("B" to 0, "C" to 1), items.map { it.title to it.orderIndex })
    }

    @Test
    fun movingAnActivityToAnotherDayAppendsIt() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val day2 = LocalDate(2026, 4, 2)
        val a = env.givenActivity(trip, "A")
        env.givenActivity(trip, "B")
        env.givenActivity(trip, "X", date = day2)

        UpdateItineraryItemUseCase(env.trips, env.itinerary)(a.id, itineraryInput(trip.id, "A", day2)).requireSuccess()

        assertEquals(listOf("B"), env.dayTitles(trip.id, trip.startDate))
        assertEquals(listOf("X", "A"), env.dayTitles(trip.id, day2))
    }

    @Test
    fun activityOutsideTheTripIsRejected() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        env.addItem(itineraryInput(trip.id, "Too late", LocalDate(2026, 5, 1))).requireFailure<AppError.Validation>()
    }

    @Test
    fun pureMoveClampsAndPreservesElements() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), ReorderItineraryUseCase.move(list, 0, 2))
        assertEquals(listOf("d", "a", "b", "c"), ReorderItineraryUseCase.move(list, 3, -5))
        assertEquals(listOf("b", "c", "d", "a"), ReorderItineraryUseCase.move(list, 0, 99))
        assertEquals(list, ReorderItineraryUseCase.move(list, 7, 0))
        assertEquals(emptyList(), ReorderItineraryUseCase.move(emptyList<String>(), 0, 1))
    }
}
