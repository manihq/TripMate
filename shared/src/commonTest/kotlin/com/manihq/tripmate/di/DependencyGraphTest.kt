package com.manihq.tripmate.di

import com.manihq.tripmate.data.local.DatabaseDriverFactory
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.domain.platform.TripReminder
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import com.manihq.tripmate.domain.usecase.ExportExpensesCsvUseCase
import com.manihq.tripmate.domain.usecase.GetHomeOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.InitializeAppUseCase
import com.manihq.tripmate.domain.usecase.ToggleSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.TripReminderSync
import com.manihq.tripmate.testing.createTestDriver
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull

class DependencyGraphTest {

    @Test
    fun everyUseCaseCanBeResolved() {
        // Replace the platform module with test doubles; everything else is the production graph.
        val testPlatform = module {
            single<DatabaseDriverFactory> { object : DatabaseDriverFactory { override fun createDriver() = createTestDriver() } }
            single<HttpClientEngine> { MockEngine { respondError(HttpStatusCode.ServiceUnavailable) } }
            single<TripReminderScheduler> {
                object : TripReminderScheduler {
                    override fun replaceAll(reminders: List<TripReminder>) = Unit
                    override fun cancelAll() = Unit
                }
            }
        }
        val koin = koinApplication {
            modules(coreModule(ApiConfig()), testPlatform, dataModule, domainModule)
        }.koin

        assertNotNull(koin.get<InitializeAppUseCase>())
        assertNotNull(koin.get<GetHomeOverviewUseCase>())
        assertNotNull(koin.get<GetTripDetailsUseCase>())
        assertNotNull(koin.get<ToggleSavedDestinationUseCase>())
        assertNotNull(koin.get<TripReminderSync>())
        assertNotNull(koin.get<ExportExpensesCsvUseCase>())
        koin.close()
    }
}
