package com.manihq.tripmate.data

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.NetworkErrorKind
import com.manihq.tripmate.data.datasource.FakeDestinationRemoteDataSource
import com.manihq.tripmate.data.local.SeedData
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.usecase.GetSavedDestinationsUseCase
import com.manihq.tripmate.domain.usecase.InitializeAppUseCase
import com.manihq.tripmate.domain.usecase.RefreshDestinationsUseCase
import com.manihq.tripmate.domain.usecase.UpdateProfileUseCase
import com.manihq.tripmate.testing.TestEnvironment
import com.manihq.tripmate.testing.requireFailure
import com.manihq.tripmate.testing.requireSuccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DestinationAndProfileTest {

    @Test
    fun seederRunsOnlyOnce() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        assertTrue(env.seeder.seedIfNeeded().requireSuccess())
        assertFalse(env.seeder.seedIfNeeded().requireSuccess())

        assertEquals(SeedData.destinations.size, env.destinations.observeDestinations().first().size)
        val trips = env.trips.observeTrips().first()
        assertEquals(SeedData.trips.size, trips.size)
        val kyoto = trips.first { it.id == "seed-trip-kyoto" }
        assertEquals(SeedData.trips.first().activities.size, env.itinerary.observeItinerary(kyoto.id).first().size)
    }

    @Test
    fun refreshFailureKeepsCachedDestinations() = runTest {
        val env = TestEnvironment(
            UnconfinedTestDispatcher(testScheduler),
            remote = FakeDestinationRemoteDataSource(latencyMillis = 0, failWith = NetworkErrorKind.NO_CONNECTION),
        )
        env.seeder.seedIfNeeded().requireSuccess()

        val error = env.destinations.refreshDestinations().requireFailure<AppError.Network>()
        assertEquals(NetworkErrorKind.NO_CONNECTION, error.kind)
        assertEquals(SeedData.destinations.size, env.destinations.observeDestinations().first().size)
    }

    @Test
    fun appStartsFullyOfflineWithBundledContent() = runTest {
        val env = TestEnvironment(
            UnconfinedTestDispatcher(testScheduler),
            remote = FakeDestinationRemoteDataSource(latencyMillis = 0, failWith = NetworkErrorKind.NO_CONNECTION),
        )
        // No network at all: initialisation must still succeed using the local database.
        InitializeAppUseCase(env.seeder, RefreshDestinationsUseCase(env.destinations)).invoke().requireSuccess()
        assertEquals(SeedData.destinations.size, env.destinations.observeDestinations().first().size)
        assertEquals(SeedData.trips.size, env.trips.observeTrips().first().size)
    }

    @Test
    fun savingIsIdempotentAndSurvivesRefresh() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        env.destinations.refreshDestinations().requireSuccess()
        val kyoto = env.destinations.observeDestination("kyoto").first()!!
        assertFalse(kyoto.isSaved)

        env.savedPlaces.saveDestination(kyoto).requireSuccess()
        env.savedPlaces.saveDestination(kyoto).requireSuccess()
        // A refresh upserts every destination; it must not cascade-delete saved places.
        env.destinations.refreshDestinations().requireSuccess()

        val saved = GetSavedDestinationsUseCase(env.savedPlaces, env.destinations)().first()
        assertEquals(listOf("kyoto"), saved.map { it.destination.id })
        assertTrue(env.destinations.observeDestination("kyoto").first()!!.isSaved)

        env.savedPlaces.removeSavedDestination("kyoto").requireSuccess()
        assertTrue(GetSavedDestinationsUseCase(env.savedPlaces, env.destinations)().first().isEmpty())
    }

    @Test
    fun searchMatchesNameCountryAndTags() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        env.destinations.refreshDestinations().requireSuccess()

        assertEquals(setOf("kyoto", "tokyo"), env.destinations.searchDestinations("japan").first().map { it.id }.toSet())
        assertTrue(env.destinations.searchDestinations("Lisb").first().any { it.id == "lisbon" })
        assertTrue(env.destinations.searchDestinations("beach").first().any { it.id == "santorini" })
        assertTrue(env.destinations.searchDestinations("zzzz").first().isEmpty())
        assertEquals(SeedData.destinations.size, env.destinations.searchDestinations("  ").first().size)
    }

    @Test
    fun profileChangesArePersisted() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val defaults = env.profile.observeProfile().first()
        assertFalse(defaults.hasCompletedOnboarding)
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)

        val update = UpdateProfileUseCase(env.profile)
        update.completeOnboarding("  Mani  ").requireSuccess()
        update.setHomeCurrency(Currency.INR).requireSuccess()
        update.setThemeMode(ThemeMode.DARK).requireSuccess()

        val profile = env.profile.observeProfile().first()
        assertEquals("Mani", profile.name)
        assertTrue(profile.hasCompletedOnboarding)
        assertEquals(Currency.INR, profile.homeCurrency)
        assertEquals(ThemeMode.DARK, profile.themeMode)
    }
}
