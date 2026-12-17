package com.manihq.tripmate.domain.usecase

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.domain.export.CsvExport
import com.manihq.tripmate.domain.export.ExpenseCsvBuilder
import com.manihq.tripmate.domain.platform.GeoMath
import com.manihq.tripmate.domain.platform.GeoPoint
import com.manihq.tripmate.domain.platform.NearbyDestination
import com.manihq.tripmate.domain.platform.TripReminderPlanner
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.ProfileRepository
import com.manihq.tripmate.domain.repository.TripRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** Destinations sorted by distance from [GeoPoint], nearest first. */
class GetNearbyDestinationsUseCase(private val destinations: DestinationRepository) {
    operator fun invoke(from: GeoPoint): Flow<List<NearbyDestination>> =
        destinations.observeDestinations().map { list ->
            list.map { NearbyDestination(it, GeoMath.distanceKm(from, GeoPoint(it.latitude, it.longitude))) }
                .sortedBy { it.distanceKm }
        }
}

/** Builds the expenses CSV for a trip; the platform writes it to a file and opens the share sheet. */
class ExportExpensesCsvUseCase(
    private val trips: TripRepository,
    private val expenses: ExpenseRepository,
) {
    suspend operator fun invoke(tripId: String): AppResult<CsvExport> {
        val trip = when (val result = trips.getTrip(tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        return com.manihq.tripmate.core.appResultOf { ExpenseCsvBuilder.build(trip, expenses.observeExpenses(tripId).first()) }
    }
}

/**
 * Keeps scheduled trip reminders in step with the data: whenever trips or the notification setting change,
 * the full set of reminders is recomputed and handed to the platform scheduler.
 */
class TripReminderSync(
    private val trips: TripRepository,
    private val profile: ProfileRepository,
    private val scheduler: TripReminderScheduler,
    private val time: TimeProvider,
) {
    fun start(scope: CoroutineScope): Job =
        combine(trips.observeTrips(), profile.observeProfile().map { it.notificationsEnabled }) { allTrips, enabled ->
            if (enabled) TripReminderPlanner.plan(allTrips, time.today()) else null
        }
            .distinctUntilChanged()
            .onEach { reminders -> if (reminders == null) scheduler.cancelAll() else scheduler.replaceAll(reminders) }
            .catch { Logger.withTag("Reminders").e(it) { "Reminder sync stopped" } }
            .launchIn(scope)

    /**
     * Recomputes and reschedules all reminders once, from the current data. Used when the platform drops
     * scheduled alarms without the app running, e.g. after a reboot or a time-zone change on Android.
     */
    suspend fun syncNow() {
        val enabled = profile.observeProfile().first().notificationsEnabled
        if (enabled) scheduler.replaceAll(TripReminderPlanner.plan(trips.observeTrips().first(), time.today())) else scheduler.cancelAll()
    }
}
