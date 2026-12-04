package com.manihq.tripmate.domain.usecase

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.domain.model.ActivityCategory
import com.manihq.tripmate.domain.model.ItineraryDay
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.repository.ItineraryRepository
import com.manihq.tripmate.domain.repository.TripRepository
import com.manihq.tripmate.domain.validation.ItineraryInput
import com.manihq.tripmate.domain.validation.ItineraryValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

class AddItineraryItemUseCase(
    private val trips: TripRepository,
    private val itinerary: ItineraryRepository,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(input: ItineraryInput): AppResult<ItineraryItem> {
        val trip = when (val result = trips.getTrip(input.tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        val errors = ItineraryValidator.validate(input, trip.startDate, trip.endDate)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        // orderIndex is assigned by the repository (end of the chosen day).
        return itinerary.addItem(input.toItem(id = ids.newId(), orderIndex = 0))
    }
}

class UpdateItineraryItemUseCase(
    private val trips: TripRepository,
    private val itinerary: ItineraryRepository,
) {
    suspend operator fun invoke(itemId: String, input: ItineraryInput): AppResult<ItineraryItem> {
        val existing = when (val result = itinerary.getItem(itemId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        val trip = when (val result = trips.getTrip(existing.tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        val errors = ItineraryValidator.validate(input, trip.startDate, trip.endDate)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        return itinerary.updateItem(input.copy(tripId = existing.tripId).toItem(id = itemId, orderIndex = existing.orderIndex))
    }
}

class DeleteItineraryItemUseCase(private val itinerary: ItineraryRepository) {
    suspend operator fun invoke(itemId: String): AppResult<Unit> = itinerary.deleteItem(itemId)
}

/**
 * The itinerary grouped into days. Every day of the trip is present (so empty days get a tab), plus any
 * day that still has activities after the trip's dates were changed.
 */
class GetItineraryUseCase(
    private val trips: TripRepository,
    private val itinerary: ItineraryRepository,
) {
    operator fun invoke(tripId: String): Flow<List<ItineraryDay>> =
        combine(trips.observeTrip(tripId).filterNotNull(), itinerary.observeItinerary(tripId)) { trip, items ->
            groupByDay(trip, items)
        }

    companion object {
        fun groupByDay(trip: Trip, items: List<ItineraryItem>): List<ItineraryDay> {
            val byDate = items.groupBy { it.date }
            val dates = (trip.days + byDate.keys).distinct().sorted()
            return dates.map { date ->
                ItineraryDay(
                    date = date,
                    dayNumber = date.toEpochDays() - trip.startDate.toEpochDays() + 1,
                    items = byDate[date].orEmpty().sortedWith(compareBy({ it.orderIndex }, { it.startTime })),
                )
            }
        }
    }
}

/** Moves an activity within its day (drag and drop / move up / move down) and persists the new order. */
class ReorderItineraryUseCase(private val itinerary: ItineraryRepository) {

    suspend operator fun invoke(day: ItineraryDay, fromIndex: Int, toIndex: Int): AppResult<Unit> {
        val tripId = day.items.firstOrNull()?.tripId ?: return AppResult.Success(Unit)
        val reordered = move(day.items.map { it.id }, fromIndex, toIndex)
        return itinerary.reorderDay(tripId, day.date, reordered)
    }

    companion object {
        /** Pure list move; indexes outside the list are clamped so a stale UI gesture can't crash. */
        fun <T> move(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
            if (list.isEmpty() || fromIndex !in list.indices) return list
            val target = toIndex.coerceIn(0, list.lastIndex)
            if (target == fromIndex) return list
            return list.toMutableList().apply { add(target, removeAt(fromIndex)) }
        }
    }
}

private fun ItineraryInput.toItem(id: String, orderIndex: Int): ItineraryItem = ItineraryItem(
    id = id,
    tripId = tripId,
    title = title.trim(),
    description = description.trim(),
    location = location.trim(),
    date = requireNotNull(date),
    startTime = startTime,
    endTime = endTime,
    category = ActivityCategory.valueOf(categoryName),
    notes = notes.trim(),
    orderIndex = orderIndex,
)
