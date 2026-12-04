package com.manihq.tripmate.domain.usecase

import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.SavedPlace
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.SavedPlaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class SearchDestinationsUseCase(private val destinations: DestinationRepository) {
    /** An empty query returns the whole catalogue, best rated first. */
    operator fun invoke(query: String): Flow<List<Destination>> = destinations.searchDestinations(query)
}

class GetDestinationDetailsUseCase(private val destinations: DestinationRepository) {
    operator fun invoke(destinationId: String): Flow<Destination?> = destinations.observeDestination(destinationId)
}

class RefreshDestinationsUseCase(private val destinations: DestinationRepository) {
    suspend operator fun invoke(): AppResult<Int> = destinations.refreshDestinations()
}

class SaveDestinationUseCase(private val saved: SavedPlaceRepository) {
    suspend operator fun invoke(destination: Destination): AppResult<SavedPlace> = saved.saveDestination(destination)
}

class RemoveSavedDestinationUseCase(private val saved: SavedPlaceRepository) {
    suspend operator fun invoke(destinationId: String): AppResult<Unit> = saved.removeSavedDestination(destinationId)
}

/** Saves an unsaved destination or removes a saved one; returns the new saved state. */
class ToggleSavedDestinationUseCase(
    private val save: SaveDestinationUseCase,
    private val remove: RemoveSavedDestinationUseCase,
) {
    suspend operator fun invoke(destination: Destination): AppResult<Boolean> =
        if (destination.isSaved) remove(destination.id).map { false } else save(destination).map { true }
}

data class SavedDestination(val place: SavedPlace, val destination: Destination)

/** Saved places joined with their destination (for photos and ratings), most recently saved first. */
class GetSavedDestinationsUseCase(
    private val saved: SavedPlaceRepository,
    private val destinations: DestinationRepository,
) {
    operator fun invoke(): Flow<List<SavedDestination>> =
        combine(saved.observeSavedPlaces(), destinations.observeDestinations()) { places, all ->
            val byId = all.associateBy { it.id }
            places.mapNotNull { place -> byId[place.destinationId]?.let { SavedDestination(place, it) } }
        }
}
