package com.manihq.tripmate.domain.usecase

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripDetails
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.ItineraryRepository
import com.manihq.tripmate.domain.repository.TripRepository
import com.manihq.tripmate.domain.validation.TripInput
import com.manihq.tripmate.domain.validation.TripValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class CreateTripUseCase(
    private val trips: TripRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(input: TripInput): AppResult<Trip> {
        val errors = TripValidator.validate(input)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        return trips.createTrip(input.toTrip(id = ids.newId(), createdAt = time.nowEpochMillis(), today = time))
    }
}

class UpdateTripUseCase(
    private val trips: TripRepository,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(tripId: String, input: TripInput): AppResult<Trip> {
        val errors = TripValidator.validate(input)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        val existing = when (val result = trips.getTrip(tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        return trips.updateTrip(input.toTrip(id = existing.id, createdAt = existing.createdAt, today = time))
    }
}

class DeleteTripUseCase(private val trips: TripRepository) {
    suspend operator fun invoke(tripId: String): AppResult<Unit> = trips.deleteTrip(tripId)
}

/** All trips, soonest first. Use [TripStatus] on each trip to split upcoming / ongoing / completed. */
class GetTripsUseCase(private val trips: TripRepository) {
    operator fun invoke(): Flow<List<Trip>> = trips.observeTrips()

    fun byStatus(status: TripStatus): Flow<List<Trip>> = trips.observeTrips().map { list ->
        val filtered = list.filter { it.status == status }
        // Completed trips read best most-recent-first.
        if (status == TripStatus.COMPLETED) filtered.sortedByDescending { it.startDate } else filtered
    }
}

/** Assembles the trip details screen: trip, destination, budget, expense summary and itinerary preview. */
class GetTripDetailsUseCase(
    private val trips: TripRepository,
    private val itinerary: ItineraryRepository,
    private val expenses: ExpenseRepository,
    private val destinations: DestinationRepository,
    private val calculator: ExpenseCalculator,
) {
    operator fun invoke(tripId: String): Flow<TripDetails?> =
        trips.observeTrip(tripId).flatMapLatest { trip ->
            if (trip == null) {
                flowOf(null)
            } else {
                val destinationFlow = trip.destinationId?.let { destinations.observeDestination(it) } ?: flowOf(null)
                combine(
                    itinerary.observeItinerary(tripId),
                    expenses.observeExpenses(tripId),
                    destinationFlow,
                ) { items, tripExpenses, destination ->
                    TripDetails(
                        trip = trip,
                        destination = destination,
                        budget = calculator.budget(trip.totalBudget, tripExpenses),
                        expenseSummary = calculator.summarize(tripExpenses, trip.currency),
                        itineraryPreview = items.take(PREVIEW_SIZE),
                        itineraryCount = items.size,
                        recentExpenses = tripExpenses.take(PREVIEW_SIZE),
                    )
                }
            }
        }

    companion object {
        const val PREVIEW_SIZE = 3
    }
}

private fun TripInput.toTrip(id: String, createdAt: Long, today: TimeProvider): Trip {
    // Called only after validation, so the non-null assertions below cannot fail.
    val start = requireNotNull(startDate)
    val end = requireNotNull(endDate)
    val currency = requireNotNull(Currency.fromCode(currencyCode))
    return Trip(
        id = id,
        title = title.trim(),
        description = description.trim(),
        destination = destination.trim(),
        destinationId = destinationId,
        startDate = start,
        endDate = end,
        coverImage = coverImage?.takeIf { it.isNotBlank() },
        totalBudget = Money.ofMajor(requireNotNull(budgetMajor), currency),
        travelers = TripValidator.normalizeTravelers(travelers),
        status = TripStatus.resolve(start, end, today.today()),
        createdAt = createdAt,
    )
}
