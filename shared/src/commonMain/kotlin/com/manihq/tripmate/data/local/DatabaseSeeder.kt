package com.manihq.tripmate.data.local

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.mapper.DtoMappers.upsert
import com.manihq.tripmate.data.mapper.EntityMappers.encodeList
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.repository.Seeder

/**
 * Fills an empty database with the destination catalogue and sample trips, exactly once per install.
 * The seed version is stored in PreferenceEntity so later catalogue updates can be applied safely.
 */
class DatabaseSeeder(
    private val database: TripMateDatabase,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : Seeder {
    override suspend fun seedIfNeeded(): AppResult<Boolean> = dbCall(dispatchers.io) {
        val prefs = database.preferenceEntityQueries
        if (prefs.selectByKey(SEED_KEY).executeAsOneOrNull() == SEED_VERSION) return@dbCall false

        val now = time.nowEpochMillis()
        val today = time.today().toEpochDays()
        database.transaction {
            SeedData.destinations.forEach { database.destinationEntityQueries.upsert(it, now) }

            // Sample trips are only added to a database that has no trips of its own.
            if (database.tripEntityQueries.count().executeAsOne() == 0L) {
                SeedData.trips.forEachIndexed { tripIndex, trip ->
                    val start = (today + trip.startOffsetDays).toLong()
                    database.tripEntityQueries.insert(
                        id = trip.id,
                        title = trip.title,
                        description = trip.description,
                        destination = trip.destination,
                        destination_id = trip.destinationId,
                        start_date = start,
                        end_date = start + trip.durationDays - 1,
                        cover_image = null,
                        total_budget_minor = Money.ofMajor(trip.budgetMajor, trip.currency).minor,
                        currency = trip.currency.code,
                        travelers = encodeList(trip.travelers),
                        created_at = now - (SeedData.trips.size - tripIndex) * HOUR_MILLIS,
                        updated_at = now,
                    )
                    val orderByDay = mutableMapOf<Int, Long>()
                    trip.activities.forEachIndexed { index, activity ->
                        val order = orderByDay.getOrElse(activity.dayIndex) { 0L }
                        orderByDay[activity.dayIndex] = order + 1
                        database.itineraryEntityQueries.insert(
                            id = "${trip.id}-activity-$index",
                            trip_id = trip.id,
                            title = activity.title,
                            description = activity.description,
                            location = activity.location,
                            date = start + activity.dayIndex,
                            start_minute = activity.startMinute?.toLong(),
                            end_minute = activity.endMinute?.toLong(),
                            category = activity.category.name,
                            notes = "",
                            order_index = order,
                            created_at = now,
                        )
                    }
                    trip.expenses.forEachIndexed { index, expense ->
                        database.expenseEntityQueries.insert(
                            id = "${trip.id}-expense-$index",
                            trip_id = trip.id,
                            title = expense.title,
                            amount_minor = Money.ofMajor(expense.amountMajor, expense.currency).minor,
                            currency = expense.currency.code,
                            category = expense.category.name,
                            paid_by = expense.paidBy,
                            date = start + expense.dayOffsetFromStart,
                            notes = "",
                            created_at = now - (trip.expenses.size - index) * MINUTE_MILLIS,
                            split_between = encodeList(expense.splitBetween),
                        )
                    }
                }
            }
            prefs.put(SEED_KEY, SEED_VERSION)
        }
        Logger.withTag("Seeder").i { "Seeded database (version $SEED_VERSION)" }
        true
    }

    companion object {
        const val SEED_KEY = "seed_version"
        const val SEED_VERSION = "1"
        private const val HOUR_MILLIS = 3_600_000L
        private const val MINUTE_MILLIS = 60_000L
    }
}
