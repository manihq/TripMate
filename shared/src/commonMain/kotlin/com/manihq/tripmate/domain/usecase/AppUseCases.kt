package com.manihq.tripmate.domain.usecase

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.HomeOverview
import com.manihq.tripmate.domain.model.RecentActivity
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.model.UserProfile
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.ProfileRepository
import com.manihq.tripmate.domain.repository.Seeder
import com.manihq.tripmate.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Seeds the database on first launch, then tries to refresh destinations. Safe to call on every start. */
class InitializeAppUseCase(
    private val seeder: Seeder,
    private val refreshDestinations: RefreshDestinationsUseCase,
) {
    suspend operator fun invoke(): AppResult<Unit> {
        val seeded = seeder.seedIfNeeded()
        if (seeded is AppResult.Failure) return seeded
        // A failed refresh is not fatal: the app keeps working with the local catalogue.
        refreshDestinations().onFailure { Logger.withTag("Init").w { "Destination refresh skipped: ${it::class.simpleName}" } }
        return AppResult.Success(Unit)
    }
}

class GetHomeOverviewUseCase(
    private val trips: TripRepository,
    private val destinations: DestinationRepository,
    private val expenses: ExpenseRepository,
    private val profile: ProfileRepository,
) {
    operator fun invoke(): Flow<HomeOverview> = combine(
        profile.observeProfile(),
        trips.observeTrips(),
        destinations.observeDestinations(),
        expenses.observeRecentExpenses(RECENT_LIMIT),
    ) { user, allTrips, allDestinations, recentExpenses ->
        val titles = allTrips.associate { it.id to it.title }
        val activity = (
            allTrips.map<Trip, RecentActivity> { RecentActivity.TripCreated(it) } +
                recentExpenses.map { RecentActivity.ExpenseAdded(it, titles[it.tripId].orEmpty()) }
            ).sortedByDescending { it.timestamp }.take(RECENT_LIMIT)
        HomeOverview(
            greetingName = user.name,
            upcomingTrips = allTrips.filter { it.status == TripStatus.UPCOMING },
            ongoingTrip = allTrips.firstOrNull { it.status == TripStatus.ONGOING },
            popularDestinations = allDestinations.take(POPULAR_LIMIT),
            recentActivity = activity,
        )
    }

    companion object {
        const val RECENT_LIMIT = 5
        const val POPULAR_LIMIT = 8
    }
}

class GetProfileUseCase(private val profile: ProfileRepository) {
    operator fun invoke(): Flow<UserProfile> = profile.observeProfile()
}

/** Explicit, Swift-friendly setters instead of a generic transform lambda. */
class UpdateProfileUseCase(private val profile: ProfileRepository) {
    suspend fun setName(name: String): AppResult<UserProfile> = profile.updateProfile { it.copy(name = name) }
    suspend fun setHomeCurrency(currency: Currency): AppResult<UserProfile> = profile.updateProfile { it.copy(homeCurrency = currency) }
    suspend fun setThemeMode(mode: ThemeMode): AppResult<UserProfile> = profile.updateProfile { it.copy(themeMode = mode) }
    suspend fun setNotificationsEnabled(enabled: Boolean): AppResult<UserProfile> = profile.updateProfile { it.copy(notificationsEnabled = enabled) }
    suspend fun completeOnboarding(name: String): AppResult<UserProfile> =
        profile.updateProfile { it.copy(name = name, hasCompletedOnboarding = true) }
}
