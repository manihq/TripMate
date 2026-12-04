package com.manihq.tripmate.android.di

import com.manihq.tripmate.android.viewmodel.AddExpenseViewModel
import com.manihq.tripmate.android.viewmodel.AddItineraryViewModel
import com.manihq.tripmate.android.viewmodel.AppViewModel
import com.manihq.tripmate.android.viewmodel.CreateTripViewModel
import com.manihq.tripmate.android.viewmodel.DestinationDetailsViewModel
import com.manihq.tripmate.android.viewmodel.DestinationsViewModel
import com.manihq.tripmate.android.viewmodel.ExpensesViewModel
import com.manihq.tripmate.android.viewmodel.HomeViewModel
import com.manihq.tripmate.android.viewmodel.ItineraryViewModel
import com.manihq.tripmate.android.viewmodel.OnboardingViewModel
import com.manihq.tripmate.android.viewmodel.ProfileViewModel
import com.manihq.tripmate.android.viewmodel.SavedPlacesViewModel
import com.manihq.tripmate.android.viewmodel.SettingsViewModel
import com.manihq.tripmate.android.viewmodel.SplashViewModel
import com.manihq.tripmate.android.viewmodel.TripDetailsViewModel
import com.manihq.tripmate.android.viewmodel.TripsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Android presentation layer. ViewModels only receive shared use cases (plus navigation arguments). */
val appModule = module {
    viewModelOf(::AppViewModel)
    viewModelOf(::SplashViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::TripsViewModel)
    viewModelOf(::SavedPlacesViewModel)

    viewModel { params -> CreateTripViewModel(params[0], params[1], get(), get(), get(), get(), get(), get()) }
    viewModel { params -> TripDetailsViewModel(params[0], get(), get()) }
    viewModel { params -> ItineraryViewModel(params[0], get(), get(), get(), params[1]) }
    viewModel { params -> AddItineraryViewModel(params[0], params[1], params[2], get(), get(), get(), get()) }
    viewModel { params -> ExpensesViewModel(params[0], get(), get(), get()) }
    viewModel { params -> AddExpenseViewModel(params[0], params[1], get(), get(), get()) }
    viewModel { params -> DestinationsViewModel(params[0], get(), get(), get(), get()) }
    viewModel { params -> DestinationDetailsViewModel(params[0], get(), get()) }
}
