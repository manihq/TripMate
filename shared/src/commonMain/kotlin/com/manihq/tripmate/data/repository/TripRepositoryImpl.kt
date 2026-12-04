package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppException
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.data.mapper.EntityMappers.encodeList
import com.manihq.tripmate.data.mapper.EntityMappers.toDomain
import com.manihq.tripmate.data.mapper.EntityMappers.toStored
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TripRepositoryImpl(
    database: TripMateDatabase,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : TripRepository {

    private val queries = database.tripEntityQueries

    override fun observeTrips(): Flow<List<Trip>> =
        queries.selectAll().asFlow().mapToList(dispatchers.io)
            .map { rows -> val today = time.today(); rows.map { it.toDomain(today) } }
            .mapDatabaseErrors()

    override fun observeTrip(id: String): Flow<Trip?> =
        queries.selectById(id).asFlow().mapToOneOrNull(dispatchers.io)
            .map { it?.toDomain(time.today()) }
            .mapDatabaseErrors()

    override suspend fun getTrip(id: String): AppResult<Trip> = dbCall(dispatchers.io) {
        queries.selectById(id).executeAsOneOrNull()?.toDomain(time.today()) ?: throw notFound(id)
    }

    override suspend fun createTrip(trip: Trip): AppResult<Trip> = dbCall(dispatchers.io) {
        val now = time.nowEpochMillis()
        queries.insert(
            id = trip.id,
            title = trip.title,
            description = trip.description,
            destination = trip.destination,
            destination_id = trip.destinationId,
            start_date = trip.startDate.toStored(),
            end_date = trip.endDate.toStored(),
            cover_image = trip.coverImage,
            total_budget_minor = trip.totalBudget.minor,
            currency = trip.currency.code,
            travelers = encodeList(trip.travelers),
            created_at = trip.createdAt.takeIf { it > 0 } ?: now,
            updated_at = now,
        )
        queries.selectById(trip.id).executeAsOne().toDomain(time.today())
    }

    override suspend fun updateTrip(trip: Trip): AppResult<Trip> = dbCall(dispatchers.io) {
        queries.transactionWithResult {
            queries.selectById(trip.id).executeAsOneOrNull() ?: throw notFound(trip.id)
            queries.update(
                title = trip.title,
                description = trip.description,
                destination = trip.destination,
                destinationId = trip.destinationId,
                startDate = trip.startDate.toStored(),
                endDate = trip.endDate.toStored(),
                coverImage = trip.coverImage,
                totalBudgetMinor = trip.totalBudget.minor,
                currency = trip.currency.code,
                travelers = encodeList(trip.travelers),
                updatedAt = time.nowEpochMillis(),
                id = trip.id,
            )
            queries.selectById(trip.id).executeAsOne().toDomain(time.today())
        }
    }

    override suspend fun deleteTrip(id: String): AppResult<Unit> = dbCall(dispatchers.io) {
        queries.transaction {
            queries.selectById(id).executeAsOneOrNull() ?: throw notFound(id)
            // Itinerary items and expenses are removed by ON DELETE CASCADE.
            queries.deleteById(id)
        }
    }

    private fun notFound(id: String) = AppException(AppError.NotFound("trip", id))
}
