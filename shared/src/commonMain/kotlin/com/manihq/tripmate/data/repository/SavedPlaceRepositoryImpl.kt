package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.data.mapper.EntityMappers.toDomain
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.PlaceCategory
import com.manihq.tripmate.domain.model.SavedPlace
import com.manihq.tripmate.domain.repository.SavedPlaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SavedPlaceRepositoryImpl(
    database: TripMateDatabase,
    private val ids: IdGenerator,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : SavedPlaceRepository {

    private val queries = database.savedPlaceEntityQueries

    override fun observeSavedPlaces(): Flow<List<SavedPlace>> =
        queries.selectAll().asFlow().mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }
            .mapDatabaseErrors()

    override fun observeSavedDestinationIds(): Flow<Set<String>> =
        queries.selectSavedDestinationIds().asFlow().mapToList(dispatchers.io)
            .map { it.toSet() }
            .mapDatabaseErrors()

    override suspend fun saveDestination(destination: Destination): AppResult<SavedPlace> = dbCall(dispatchers.io) {
        queries.transactionWithResult {
            // UNIQUE(destination_id) + INSERT OR IGNORE makes saving idempotent (double taps are harmless).
            queries.insertOrIgnore(
                id = ids.newId(),
                destination_id = destination.id,
                name = destination.name,
                location = destination.country,
                category = PlaceCategory.fromTags(destination.tags).name,
                saved_at = time.nowEpochMillis(),
            )
            queries.selectAll().executeAsList().first { it.destination_id == destination.id }.toDomain()
        }
    }

    override suspend fun removeSavedDestination(destinationId: String): AppResult<Unit> = dbCall(dispatchers.io) {
        queries.deleteByDestination(destinationId)
    }
}
