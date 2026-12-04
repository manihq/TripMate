package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.HomeOverview
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.model.UserProfile
import com.manihq.tripmate.domain.usecase.GetHomeOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetProfileUseCase
import com.manihq.tripmate.domain.usecase.GetSavedDestinationsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.InitializeAppUseCase
import com.manihq.tripmate.domain.usecase.RefreshDestinationsUseCase
import com.manihq.tripmate.domain.usecase.ToggleSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.UpdateProfileUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Activity-level state: the theme chosen in Settings. */
class AppViewModel(getProfile: GetProfileUseCase) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = getProfile()
        .map { it.themeMode }
        .catch { emit(ThemeMode.SYSTEM) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)
}

// region Splash

data class SplashState(val error: String? = null, val isLoading: Boolean = true) : UiState
sealed interface SplashEvent : UiEvent {
    /** [demoName] is set only for debug screenshot launches: onboarding is completed with that name. */
    data class Start(val demoName: String? = null) : SplashEvent
    data object Retry : SplashEvent
}
sealed interface SplashEffect : UiEffect {
    data object GoToOnboarding : SplashEffect
    data object GoToHome : SplashEffect
}

class SplashViewModel(
    private val initializeApp: InitializeAppUseCase,
    private val getProfile: GetProfileUseCase,
    private val updateProfile: UpdateProfileUseCase,
) : BaseViewModel<SplashState, SplashEvent, SplashEffect>(SplashState()) {

    private var started = false
    private var demoName: String? = null

    override fun onEvent(event: SplashEvent) {
        when (event) {
            is SplashEvent.Start -> if (!started) {
                started = true
                demoName = event.demoName
                start()
            }
            SplashEvent.Retry -> start()
        }
    }

    private fun start() {
        setState { SplashState(isLoading = true) }
        viewModelScope.launch {
            when (val result = initializeApp()) {
                is AppResult.Failure -> setState { SplashState(error = result.error.toMessage(), isLoading = false) }
                is AppResult.Success -> {
                    demoName?.let { updateProfile.completeOnboarding(it) }
                    val onboarded = runCatching { getProfile().first().hasCompletedOnboarding }.getOrDefault(false)
                    sendEffect(if (onboarded) SplashEffect.GoToHome else SplashEffect.GoToOnboarding)
                }
            }
        }
    }
}

// endregion

// region Onboarding

data class OnboardingState(val page: Int = 0, val name: String = "", val isSaving: Boolean = false, val error: String? = null) : UiState {
    val isLastPage: Boolean get() = page == PAGE_COUNT - 1

    companion object { const val PAGE_COUNT = 3 }
}

sealed interface OnboardingEvent : UiEvent {
    data class PageChanged(val page: Int) : OnboardingEvent
    data class NameChanged(val name: String) : OnboardingEvent
    data object Next : OnboardingEvent
    data object Finish : OnboardingEvent
}

sealed interface OnboardingEffect : UiEffect { data object Finished : OnboardingEffect }

class OnboardingViewModel(
    private val updateProfile: UpdateProfileUseCase,
) : BaseViewModel<OnboardingState, OnboardingEvent, OnboardingEffect>(OnboardingState()) {

    override fun onEvent(event: OnboardingEvent) {
        when (event) {
            is OnboardingEvent.PageChanged -> setState { copy(page = event.page) }
            is OnboardingEvent.NameChanged -> setState { copy(name = event.name.take(40), error = null) }
            OnboardingEvent.Next -> setState { copy(page = (page + 1).coerceAtMost(OnboardingState.PAGE_COUNT - 1)) }
            OnboardingEvent.Finish -> finish()
        }
    }

    private fun finish() {
        if (currentState.isSaving) return
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            val name = currentState.name.trim().ifEmpty { "Traveler" }
            when (val result = updateProfile.completeOnboarding(name)) {
                is AppResult.Success -> sendEffect(OnboardingEffect.Finished)
                is AppResult.Failure -> setState { copy(isSaving = false, error = result.error.toMessage()) }
            }
        }
    }
}

// endregion

// region Home

data class HomeState(
    val content: ContentState<HomeOverview> = ContentState.Loading,
    val query: String = "",
    val isRefreshing: Boolean = false,
    val message: String? = null,
) : UiState

sealed interface HomeEvent : UiEvent {
    data class QueryChanged(val query: String) : HomeEvent
    data object SearchSubmitted : HomeEvent
    data object Refresh : HomeEvent
    data object MessageShown : HomeEvent
    data class ToggleSaved(val destination: Destination) : HomeEvent
}

sealed interface HomeEffect : UiEffect { data class OpenExplore(val query: String) : HomeEffect }

class HomeViewModel(
    private val getHome: GetHomeOverviewUseCase,
    private val refreshDestinations: RefreshDestinationsUseCase,
    private val toggleSaved: ToggleSavedDestinationUseCase,
) : BaseViewModel<HomeState, HomeEvent, HomeEffect>(HomeState()) {

    init { observe() }

    private fun observe() {
        viewModelScope.launch {
            getHome()
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { overview -> setState { copy(content = ContentState.Success(overview)) } }
        }
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.QueryChanged -> setState { copy(query = event.query) }
            HomeEvent.SearchSubmitted -> sendEffect(HomeEffect.OpenExplore(currentState.query.trim()))
            HomeEvent.Refresh -> refresh()
            HomeEvent.MessageShown -> setState { copy(message = null) }
            is HomeEvent.ToggleSaved -> viewModelScope.launch {
                toggleSaved(event.destination).onFailure { error -> setState { copy(message = error.toMessage()) } }
            }
        }
    }

    private fun refresh() {
        if (currentState.isRefreshing) return
        setState { copy(isRefreshing = true) }
        viewModelScope.launch {
            val result = refreshDestinations()
            setState { copy(isRefreshing = false, message = (result as? AppResult.Failure)?.error?.toMessage()) }
            if (currentState.content is ContentState.Error) observe()
        }
    }
}

// endregion

// region Profile & Settings

data class ProfileStats(val totalTrips: Int, val completedTrips: Int, val upcomingTrips: Int, val savedPlaces: Int, val countries: Int)

data class ProfileState(val profile: UserProfile? = null, val stats: ProfileStats? = null, val error: String? = null) : UiState
sealed interface ProfileEvent : UiEvent
sealed interface ProfileEffect : UiEffect

class ProfileViewModel(
    getProfile: GetProfileUseCase,
    getTrips: GetTripsUseCase,
    getSaved: GetSavedDestinationsUseCase,
) : BaseViewModel<ProfileState, ProfileEvent, ProfileEffect>(ProfileState()) {

    init {
        viewModelScope.launch {
            combine(getProfile(), getTrips(), getSaved()) { profile, trips, saved ->
                ProfileState(
                    profile = profile,
                    stats = ProfileStats(
                        totalTrips = trips.size,
                        completedTrips = trips.count { it.status == TripStatus.COMPLETED },
                        upcomingTrips = trips.count { it.status == TripStatus.UPCOMING },
                        savedPlaces = saved.size,
                        countries = trips.map { it.destination.substringAfterLast(',').trim().lowercase() }.distinct().size,
                    ),
                )
            }
                .catch { emit(ProfileState(error = it.toAppErrorMessage())) }
                .collect { newState -> setState { newState } }
        }
    }

    override fun onEvent(event: ProfileEvent) = Unit
}

data class SettingsState(val profile: UserProfile? = null, val nameDraft: String = "", val message: String? = null) : UiState

sealed interface SettingsEvent : UiEvent {
    data class NameChanged(val name: String) : SettingsEvent
    data object SaveName : SettingsEvent
    data class ThemeSelected(val mode: ThemeMode) : SettingsEvent
    data class CurrencySelected(val currency: Currency) : SettingsEvent
    data class NotificationsToggled(val enabled: Boolean) : SettingsEvent
    data object NotificationsDenied : SettingsEvent
    data object MessageShown : SettingsEvent
}

sealed interface SettingsEffect : UiEffect

class SettingsViewModel(
    getProfile: GetProfileUseCase,
    private val updateProfile: UpdateProfileUseCase,
) : BaseViewModel<SettingsState, SettingsEvent, SettingsEffect>(SettingsState()) {

    init {
        viewModelScope.launch {
            getProfile()
                .catch { setState { copy(message = it.toAppErrorMessage()) } }
                .collect { profile ->
                    setState { copy(profile = profile, nameDraft = if (this.profile == null) profile.name else nameDraft) }
                }
        }
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.NameChanged -> setState { copy(nameDraft = event.name.take(40)) }
            SettingsEvent.SaveName -> update("Name updated") { setName(currentState.nameDraft) }
            is SettingsEvent.ThemeSelected -> update(null) { setThemeMode(event.mode) }
            is SettingsEvent.CurrencySelected -> update(null) { setHomeCurrency(event.currency) }
            is SettingsEvent.NotificationsToggled -> update(if (event.enabled) "You'll get a reminder the day before each trip" else null) { setNotificationsEnabled(event.enabled) }
            SettingsEvent.NotificationsDenied -> setState { copy(message = "Allow notifications in system settings to get trip reminders") }
            SettingsEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun update(successMessage: String?, action: suspend UpdateProfileUseCase.() -> AppResult<UserProfile>) {
        viewModelScope.launch {
            when (val result = updateProfile.action()) {
                is AppResult.Success -> successMessage?.let { msg -> setState { copy(message = msg) } }
                is AppResult.Failure -> setState { copy(message = result.error.toMessage()) }
            }
        }
    }
}

// endregion
