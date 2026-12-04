package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppException
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.data.mapper.EntityMappers.toDomain
import com.manihq.tripmate.data.mapper.EntityMappers.toStored
import com.manihq.tripmate.data.mapper.EntityMappers.toStoredMinute
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.repository.ItineraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

class ItineraryRepositoryImpl(
    database: TripMateDatabase,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : ItineraryRepository {

    private val queries = database.itineraryEntityQueries

    override fun observeItinerary(tripId: String): Flow<List<ItineraryItem>> =
        queries.selectByTrip(tripId).asFlow().mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }
            .mapDatabaseErrors()

    override suspend fun getItem(id: String): AppResult<ItineraryItem> = dbCall(dispatchers.io) {
        queries.selectById(id).executeAsOneOrNull()?.toDomain() ?: throw notFound(id)
    }

    override suspend fun addItem(item: ItineraryItem): AppResult<ItineraryItem> = dbCall(dispatchers.io) {
        queries.transactionWithResult {
            val nextIndex = queries.maxOrderIndex(item.tripId, item.date.toStored()).executeAsOne() + 1
            queries.insert(
                id = item.id,
                trip_id = item.tripId,
                title = item.title,
                description = item.description,
                location = item.location,
                date = item.date.toStored(),
                start_minute = item.startTime?.toStoredMinute(),
                end_minute = item.endTime?.toStoredMinute(),
                category = item.category.name,
                notes = item.notes,
                order_index = nextIndex,
                created_at = time.nowEpochMillis(),
            )
            queries.selectById(item.id).executeAsOne().toDomain()
        }
    }

    override suspend fun updateItem(item: ItineraryItem): AppResult<ItineraryItem> = dbCall(dispatchers.io) {
        queries.transactionWithResult {
            val existing = queries.selectById(item.id).executeAsOneOrNull()?.toDomain() ?: throw notFound(item.id)
            // Moving an activity to another day appends it to the end of that day.
            val orderIndex = if (existing.date == item.date) {
                existing.orderIndex.toLong()
            } else {
                queries.maxOrderIndex(item.tripId, item.date.toStored()).executeAsOne() + 1
            }
            queries.update(
                title = item.title,
                description = item.description,
                location = item.location,
                date = item.date.toStored(),
                startMinute = item.startTime?.toStoredMinute(),
                endMinute = item.endTime?.toStoredMinute(),
                category = item.category.name,
                notes = item.notes,
                orderIndex = orderIndex,
                id = item.id,
            )
            if (existing.date != item.date) compactDay(item.tripId, existing.date)
            queries.selectById(item.id).executeAsOne().toDomain()
        }
    }

    override suspend fun deleteItem(id: String): AppResult<Unit> = dbCall(dispatchers.io) {
        queries.transaction {
            val existing = queries.selectById(id).executeAsOneOrNull()?.toDomain() ?: throw notFound(id)
            queries.deleteById(id)
            compactDay(existing.tripId, existing.date)
        }
    }

    override suspend fun reorderDay(tripId: String, date: LocalDate, orderedIds: List<String>): AppResult<Unit> =
        dbCall(dispatchers.io) {
            queries.transaction {
                val currentIds = queries.selectByTripAndDate(tripId, date.toStored()).executeAsList().map { it.id }
                if (currentIds.toSet() != orderedIds.toSet() || currentIds.size != orderedIds.size) {
                    throw AppException(
                        AppError.Validation(listOf(ValidationError(ValidationError.Field.DATE, "The day's activities changed. Please try again."))),
                    )
                }
                orderedIds.forEachIndexed { index, id -> queries.updateOrderIndex(index.toLong(), id) }
            }
        }

    /** Rewrites a day's order indexes as 0..n-1 so gaps left by deletes or moves never accumulate. */
    private fun compactDay(tripId: String, date: LocalDate) {
        queries.selectByTripAndDate(tripId, date.toStored()).executeAsList()
            .forEachIndexed { index, row -> if (row.order_index != index.toLong()) queries.updateOrderIndex(index.toLong(), row.id) }
    }

    private fun notFound(id: String) = AppException(AppError.NotFound("activity", id))
}
