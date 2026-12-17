package com.manihq.tripmate.domain

import com.manihq.tripmate.domain.export.ExpenseCsvBuilder
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.platform.GeoMath
import com.manihq.tripmate.domain.platform.GeoPoint
import com.manihq.tripmate.domain.platform.TripReminder
import com.manihq.tripmate.domain.platform.TripReminderPlanner
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import com.manihq.tripmate.domain.usecase.GetNearbyDestinationsUseCase
import com.manihq.tripmate.domain.usecase.TripReminderSync
import com.manihq.tripmate.domain.usecase.UpdateProfileUseCase
import com.manihq.tripmate.testing.TestEnvironment
import com.manihq.tripmate.testing.requireSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PlatformFeaturesTest {

    private fun trip(id: String, start: LocalDate, end: LocalDate, status: TripStatus, title: String = "Trip $id") = Trip(
        id = id, title = title, description = "", destination = "Lisbon, Portugal", destinationId = null,
        startDate = start, endDate = end, coverImage = null, totalBudget = Money(0, Currency.EUR),
        travelers = listOf("Asha", "Ben"), status = status, createdAt = 0,
    )

    @Test
    fun remindersAreThePreviousMorningForUpcomingTripsOnly() {
        val today = LocalDate(2026, 3, 1)
        val reminders = TripReminderPlanner.plan(
            listOf(
                trip("a", LocalDate(2026, 3, 10), LocalDate(2026, 3, 12), TripStatus.UPCOMING),
                trip("b", LocalDate(2026, 2, 1), LocalDate(2026, 2, 3), TripStatus.COMPLETED),
                trip("c", LocalDate(2026, 2, 28), LocalDate(2026, 3, 4), TripStatus.ONGOING),
                trip("d", LocalDate(2026, 3, 2), LocalDate(2026, 3, 2), TripStatus.UPCOMING),
            ),
            today,
        )
        assertEquals(listOf("d", "a"), reminders.map { it.tripId })
        assertEquals(LocalDate(2026, 3, 9), reminders.last().date)
        assertEquals(9, reminders.last().hour)
        assertEquals("trip-reminder-a", reminders.last().id)
        assertTrue(reminders.first().body.contains("1 day"))
    }

    @Test
    fun haversineDistanceMatchesKnownCityPairs() {
        val london = GeoPoint(51.5072, -0.1276)
        val paris = GeoPoint(48.8566, 2.3522)
        assertEquals(344.0, GeoMath.distanceKm(london, paris), 3.0)
        assertEquals(0.0, GeoMath.distanceKm(paris, paris), 1e-9)
        assertFailsWith<IllegalArgumentException> { GeoPoint(91.0, 0.0) }
    }

    @Test
    fun distanceFormatting() {
        assertEquals("850 m", GeoMath.formatDistance(0.8504))
        assertEquals("5.3 km", GeoMath.formatDistance(5.34))
        assertEquals("1,240 km", GeoMath.formatDistance(1240.4))
    }

    @Test
    fun csvEscapesSpecialCharactersAndFormulas() {
        assertEquals("plain", ExpenseCsvBuilder.escape("plain"))
        assertEquals("\"a,b\"", ExpenseCsvBuilder.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", ExpenseCsvBuilder.escape("say \"hi\""))
        assertEquals("'=SUM(A1)", ExpenseCsvBuilder.escape("=SUM(A1)"))
    }

    @Test
    fun csvHasHeaderRowsAndPlainAmounts() {
        val trip = trip("t", LocalDate(2026, 4, 1), LocalDate(2026, 4, 3), TripStatus.UPCOMING, title = "Lisbon, long weekend!")
        fun expense(id: String, title: String, minor: Long, currency: Currency, date: LocalDate, split: List<String> = emptyList()) =
            Expense(id, "t", title, Money(minor, currency), ExpenseCategory.FOOD, "Asha", date, "", split, createdAt = 0)
        val csv = ExpenseCsvBuilder.build(
            trip,
            listOf(
                expense("2", "Dinner, with wine", 4_550, Currency.EUR, LocalDate(2026, 4, 2), split = listOf("Asha")),
                expense("1", "Ramen", 1_200, Currency.JPY, LocalDate(2026, 4, 1)),
            ),
        )
        val lines = csv.content.trimEnd().split("\r\n")
        assertEquals("lisbon-long-weekend-expenses.csv", csv.fileName)
        assertEquals("Date,Title,Category,Amount,Currency,Paid by,Split between,Notes", lines[0])
        assertEquals("2026-04-01,Ramen,Food & drink,1200,JPY,Asha,Asha; Ben,", lines[1])
        assertEquals("2026-04-02,\"Dinner, with wine\",Food & drink,45.50,EUR,Asha,Asha,", lines[2])
    }

    @Test
    fun nearbyDestinationsAreSortedByDistance() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        env.destinations.refreshDestinations().requireSuccess()
        val nearLisbon = GetNearbyDestinationsUseCase(env.destinations)(GeoPoint(38.7, -9.1)).first()
        assertEquals("lisbon", nearLisbon.first().destination.id)
        assertTrue(nearLisbon.zipWithNext().all { (a, b) -> a.distanceKm <= b.distanceKm })
    }

    private class RecordingScheduler : TripReminderScheduler {
        val calls = mutableListOf<List<TripReminder>?>()
        override fun replaceAll(reminders: List<TripReminder>) { calls += reminders }
        override fun cancelAll() { calls += null }
    }

    @Test
    fun reminderSyncFollowsTripsAndTheNotificationSetting() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val scheduler = RecordingScheduler()
        // An eager scope (not backgroundScope, which advanceUntilIdle doesn't drive) so emissions are handled immediately.
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
        TripReminderSync(env.trips, env.profile, scheduler, env.time).start(scope)
        advanceUntilIdle()

        assertEquals(listOf<List<TripReminder>?>(null), scheduler.calls) // disabled by default -> cancel

        UpdateProfileUseCase(env.profile).setNotificationsEnabled(true).requireSuccess()
        advanceUntilIdle()
        assertEquals(emptyList(), scheduler.calls.last())

        env.givenTrip(start = LocalDate(2026, 4, 1), end = LocalDate(2026, 4, 3))
        advanceUntilIdle()
        assertEquals(listOf(LocalDate(2026, 3, 31)), scheduler.calls.last()?.map { it.date })

        UpdateProfileUseCase(env.profile).setNotificationsEnabled(false).requireSuccess()
        advanceUntilIdle()
        assertEquals(null, scheduler.calls.last())
        scope.cancel()
    }

    @Test
    fun syncNowReschedulesFromTheCurrentData() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val scheduler = RecordingScheduler()
        val sync = TripReminderSync(env.trips, env.profile, scheduler, env.time)
        env.givenTrip(start = LocalDate(2026, 4, 1), end = LocalDate(2026, 4, 3))

        sync.syncNow()
        assertEquals(listOf<List<TripReminder>?>(null), scheduler.calls) // notifications off -> cancel

        // As after a reboot: notifications on, nothing collecting the flows, one explicit sync.
        UpdateProfileUseCase(env.profile).setNotificationsEnabled(true).requireSuccess()
        sync.syncNow()
        assertEquals(listOf(LocalDate(2026, 3, 31)), scheduler.calls.last()?.map { it.date })
    }
}
