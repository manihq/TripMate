package com.manihq.tripmate.domain.repository

import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.SavedPlace
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/*
 * Repository contracts. The local database is the source of truth: observe* functions emit whenever the
 * underlying tables change. Flows signal failures by throwing AppException; one-shot writes return AppResult.
 */

interface TripRepository {
    fun observeTrips(): Flow<List<Trip>>
    fun observeTrip(id: String): Flow<Trip?>
    suspend fun getTrip(id: String): AppResult<Trip>
    suspend fun createTrip(trip: Trip): AppResult<Trip>
    suspend fun updateTrip(trip: Trip): AppResult<Trip>
    suspend fun deleteTrip(id: String): AppResult<Unit>
}

interface ItineraryRepository {
    fun observeItinerary(tripId: String): Flow<List<ItineraryItem>>
    suspend fun getItem(id: String): AppResult<ItineraryItem>
    /** Appends the item at the end of its day; the stored [ItineraryItem.orderIndex] is assigned here. */
    suspend fun addItem(item: ItineraryItem): AppResult<ItineraryItem>
    suspend fun updateItem(item: ItineraryItem): AppResult<ItineraryItem>
    suspend fun deleteItem(id: String): AppResult<Unit>
    /** Persists a new order for one day's items in a single transaction. */
    suspend fun reorderDay(tripId: String, date: LocalDate, orderedIds: List<String>): AppResult<Unit>
}

interface ExpenseRepository {
    fun observeExpenses(tripId: String): Flow<List<Expense>>
    fun observeRecentExpenses(limit: Int): Flow<List<Expense>>
    suspend fun getExpense(id: String): AppResult<Expense>
    suspend fun addExpense(expense: Expense): AppResult<Expense>
    suspend fun updateExpense(expense: Expense): AppResult<Expense>
    suspend fun deleteExpense(id: String): AppResult<Unit>
}

interface DestinationRepository {
    fun observeDestinations(): Flow<List<Destination>>
    fun searchDestinations(query: String): Flow<List<Destination>>
    fun observeDestination(id: String): Flow<Destination?>
    /**
     * Fetches destinations from the remote data source and stores them locally. Local data stays visible
     * if this fails, so callers can treat a failure as "showing cached data".
     */
    suspend fun refreshDestinations(): AppResult<Int>
}

interface SavedPlaceRepository {
    fun observeSavedPlaces(): Flow<List<SavedPlace>>
    fun observeSavedDestinationIds(): Flow<Set<String>>
    suspend fun saveDestination(destination: Destination): AppResult<SavedPlace>
    suspend fun removeSavedDestination(destinationId: String): AppResult<Unit>
}

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile>
    suspend fun updateProfile(transform: (UserProfile) -> UserProfile): AppResult<UserProfile>
}

/** Populates a fresh install with bundled content. Idempotent. */
interface Seeder {
    suspend fun seedIfNeeded(): AppResult<Boolean>
}
