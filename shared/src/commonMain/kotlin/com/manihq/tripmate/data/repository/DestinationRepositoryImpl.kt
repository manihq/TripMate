package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.datasource.DestinationRemoteDataSource
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.data.mapper.DtoMappers.upsert
import com.manihq.tripmate.data.mapper.EntityMappers.toDomain
import com.manihq.tripmate.data.remote.NetworkResult
import com.manihq.tripmate.database.DestinationEntity
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.repository.DestinationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Offline-first: screens always read from SQLite. [refreshDestinations] pulls from the remote data source
 * and upserts into SQLite, which re-emits to every observer. This is a one-way refresh, not a sync.
 */
class DestinationRepositoryImpl(
    private val database: TripMateDatabase,
    private val remote: DestinationRemoteDataSource,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : DestinationRepository {

    private val queries = database.destinationEntityQueries

    private val savedIds: Flow<Set<String>> =
        database.savedPlaceEntityQueries.selectSavedDestinationIds().asFlow().mapToList(dispatchers.io).map { it.toSet() }

    override fun observeDestinations(): Flow<List<Destination>> =
        queries.selectAll().asFlow().mapToList(dispatchers.io).withSavedState()

    override fun searchDestinations(query: String): Flow<List<Destination>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) observeDestinations()
        else queries.search(trimmed).asFlow().mapToList(dispatchers.io).withSavedState()
    }

    override fun observeDestination(id: String): Flow<Destination?> =
        combine(queries.selectById(id).asFlow().mapToOneOrNull(dispatchers.io), savedIds) { row, saved ->
            row?.toDomain(isSaved = row.id in saved)
        }.mapDatabaseErrors()

    override suspend fun refreshDestinations(): AppResult<Int> =
        when (val result = remote.fetchDestinations()) {
            is NetworkResult.Error -> AppResult.Failure(result.error)
            is NetworkResult.Success -> dbCall(dispatchers.io) {
                val now = time.nowEpochMillis()
                queries.transaction { result.data.forEach { queries.upsert(it, now) } }
                result.data.size
            }
        }

    private fun Flow<List<DestinationEntity>>.withSavedState(): Flow<List<Destination>> =
        combine(this, savedIds) { rows, saved -> rows.map { it.toDomain(isSaved = it.id in saved) } }
            .mapDatabaseErrors()
}
