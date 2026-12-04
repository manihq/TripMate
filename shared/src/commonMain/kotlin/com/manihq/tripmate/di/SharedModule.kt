package com.manihq.tripmate.di

import com.manihq.tripmate.core.DefaultDispatcherProvider
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.SystemTimeProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.core.UuidGenerator
import com.manihq.tripmate.data.datasource.DestinationRemoteDataSource
import com.manihq.tripmate.data.datasource.FakeDestinationRemoteDataSource
import com.manihq.tripmate.data.datasource.KtorDestinationRemoteDataSource
import com.manihq.tripmate.data.local.DatabaseDriverFactory
import com.manihq.tripmate.data.local.DatabaseSeeder
import com.manihq.tripmate.data.local.createDatabase
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.data.remote.ApiService
import com.manihq.tripmate.data.remote.HttpClientFactory
import com.manihq.tripmate.data.remote.KtorApiService
import com.manihq.tripmate.data.repository.DestinationRepositoryImpl
import com.manihq.tripmate.data.repository.ExpenseRepositoryImpl
import com.manihq.tripmate.data.repository.ItineraryRepositoryImpl
import com.manihq.tripmate.data.repository.ProfileRepositoryImpl
import com.manihq.tripmate.data.repository.SavedPlaceRepositoryImpl
import com.manihq.tripmate.data.repository.TripRepositoryImpl
import com.manihq.tripmate.domain.calculation.CurrencyConverter
import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.calculation.FixedRateCurrencyConverter
import com.manihq.tripmate.domain.repository.DestinationRepository
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.ItineraryRepository
import com.manihq.tripmate.domain.repository.ProfileRepository
import com.manihq.tripmate.domain.repository.SavedPlaceRepository
import com.manihq.tripmate.domain.repository.Seeder
import com.manihq.tripmate.domain.repository.TripRepository
import com.manihq.tripmate.domain.usecase.AddExpenseUseCase
import com.manihq.tripmate.domain.usecase.AddItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.CalculateTotalExpensesUseCase
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.domain.usecase.DeleteExpenseUseCase
import com.manihq.tripmate.domain.usecase.DeleteItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.DeleteTripUseCase
import com.manihq.tripmate.domain.usecase.ExportExpensesCsvUseCase
import com.manihq.tripmate.domain.usecase.GetDestinationDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetNearbyDestinationsUseCase
import com.manihq.tripmate.domain.usecase.GetExpenseOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetExpensesUseCase
import com.manihq.tripmate.domain.usecase.GetHomeOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetItineraryUseCase
import com.manihq.tripmate.domain.usecase.GetProfileUseCase
import com.manihq.tripmate.domain.usecase.GetSavedDestinationsUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.InitializeAppUseCase
import com.manihq.tripmate.domain.usecase.RefreshDestinationsUseCase
import com.manihq.tripmate.domain.usecase.RemoveSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.ReorderItineraryUseCase
import com.manihq.tripmate.domain.usecase.SaveDestinationUseCase
import com.manihq.tripmate.domain.usecase.SearchDestinationsUseCase
import com.manihq.tripmate.domain.usecase.SplitExpenseUseCase
import com.manihq.tripmate.domain.usecase.ToggleSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.TripReminderSync
import com.manihq.tripmate.domain.usecase.UpdateExpenseUseCase
import com.manihq.tripmate.domain.usecase.UpdateItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.UpdateProfileUseCase
import com.manihq.tripmate.domain.usecase.UpdateTripUseCase
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Provided by androidMain / iosMain: the SQLite driver factory and the Ktor engine. This is the only
 * expect/actual in the DI graph; everything else is plain constructor injection through interfaces.
 */
expect val platformModule: Module

fun coreModule(config: ApiConfig): Module = module {
    single<DispatcherProvider> { DefaultDispatcherProvider }
    single<TimeProvider> { SystemTimeProvider() }
    single<IdGenerator> { UuidGenerator }
    single { config }
}

val dataModule: Module = module {
    single { createDatabase(get<DatabaseDriverFactory>().createDriver()) }
    single { HttpClientFactory.create(engine = get(), config = get()) }
    single<ApiService> { KtorApiService(get()) }
    single<DestinationRemoteDataSource> {
        val config = get<ApiConfig>()
        if (config.isConfigured) KtorDestinationRemoteDataSource(get()) else FakeDestinationRemoteDataSource()
    }
    singleOf(::TripRepositoryImpl) bind TripRepository::class
    singleOf(::ItineraryRepositoryImpl) bind ItineraryRepository::class
    singleOf(::ExpenseRepositoryImpl) bind ExpenseRepository::class
    singleOf(::DestinationRepositoryImpl) bind DestinationRepository::class
    singleOf(::SavedPlaceRepositoryImpl) bind SavedPlaceRepository::class
    singleOf(::ProfileRepositoryImpl) bind ProfileRepository::class
    singleOf(::DatabaseSeeder) bind Seeder::class
}

val domainModule: Module = module {
    single<CurrencyConverter> { FixedRateCurrencyConverter() }
    singleOf(::ExpenseCalculator)

    factoryOf(::InitializeAppUseCase)
    factoryOf(::GetHomeOverviewUseCase)
    factoryOf(::GetProfileUseCase)
    factoryOf(::UpdateProfileUseCase)

    factoryOf(::CreateTripUseCase)
    factoryOf(::GetTripsUseCase)
    factoryOf(::GetTripDetailsUseCase)
    factoryOf(::UpdateTripUseCase)
    factoryOf(::DeleteTripUseCase)

    factoryOf(::AddItineraryItemUseCase)
    factoryOf(::UpdateItineraryItemUseCase)
    factoryOf(::DeleteItineraryItemUseCase)
    factoryOf(::GetItineraryUseCase)
    factoryOf(::ReorderItineraryUseCase)

    factoryOf(::AddExpenseUseCase)
    factoryOf(::UpdateExpenseUseCase)
    factoryOf(::DeleteExpenseUseCase)
    factoryOf(::GetExpensesUseCase)
    factoryOf(::GetExpenseOverviewUseCase)
    factoryOf(::CalculateTotalExpensesUseCase)
    factoryOf(::SplitExpenseUseCase)

    factoryOf(::SearchDestinationsUseCase)
    factoryOf(::GetDestinationDetailsUseCase)
    factoryOf(::RefreshDestinationsUseCase)
    factoryOf(::SaveDestinationUseCase)
    factoryOf(::RemoveSavedDestinationUseCase)
    factoryOf(::ToggleSavedDestinationUseCase)
    factoryOf(::GetSavedDestinationsUseCase)

    factoryOf(::GetNearbyDestinationsUseCase)
    factoryOf(::ExportExpensesCsvUseCase)
    // Requires a TripReminderScheduler from the platform (androidMain module / iOS app at start-up).
    singleOf(::TripReminderSync)
}

fun sharedModules(config: ApiConfig): List<Module> = listOf(coreModule(config), platformModule, dataModule, domainModule)

/** Entry point for both apps. Android adds androidContext() and its ViewModel module via [appDeclaration]. */
fun initKoin(config: ApiConfig, appDeclaration: KoinAppDeclaration = {}): KoinApplication = startKoin {
    appDeclaration()
    modules(sharedModules(config))
}
