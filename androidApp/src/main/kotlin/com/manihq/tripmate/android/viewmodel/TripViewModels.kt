package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.viewModelScope
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripDetails
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.domain.usecase.DeleteTripUseCase
import com.manihq.tripmate.domain.usecase.GetDestinationDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetProfileUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.SearchDestinationsUseCase
import com.manihq.tripmate.domain.usecase.UpdateTripUseCase
import com.manihq.tripmate.domain.validation.TripInput
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

// region Trips list

enum class TripFilter(val label: String) { UPCOMING("Upcoming"), COMPLETED("Completed") }

data class TripsState(
    val filter: TripFilter = TripFilter.UPCOMING,
    val content: ContentState<List<Trip>> = ContentState.Loading,
) : UiState

sealed interface TripsEvent : UiEvent { data class FilterSelected(val filter: TripFilter) : TripsEvent }
sealed interface TripsEffect : UiEffect

class TripsViewModel(private val getTrips: GetTripsUseCase) : BaseViewModel<TripsState, TripsEvent, TripsEffect>(TripsState()) {

    private val filter = MutableStateFlow(TripFilter.UPCOMING)

    init {
        viewModelScope.launch {
            combine(filter, getTrips()) { selected, trips -> selected to visibleTrips(selected, trips) }
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { (selected, visible) ->
                    setState { copy(filter = selected, content = if (visible.isEmpty()) ContentState.Empty else ContentState.Success(visible)) }
                }
        }
    }

    private fun visibleTrips(filter: TripFilter, trips: List<Trip>): List<Trip> = when (filter) {
        // Ongoing trips are shown at the top of "Upcoming".
        TripFilter.UPCOMING -> trips.filter { it.status != TripStatus.COMPLETED }
            .sortedWith(compareBy<Trip>({ it.status != TripStatus.ONGOING }, { it.startDate }))
        TripFilter.COMPLETED -> trips.filter { it.status == TripStatus.COMPLETED }.sortedByDescending { it.startDate }
    }

    override fun onEvent(event: TripsEvent) {
        when (event) {
            is TripsEvent.FilterSelected -> {
                filter.value = event.filter
            }
        }
    }
}

// endregion

// region Create / edit trip

data class TripFormState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val title: String = "",
    val description: String = "",
    val destination: String = "",
    val destinationId: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val budget: String = "",
    val currency: Currency = Currency.USD,
    val travelers: List<String> = emptyList(),
    val travelerDraft: String = "",
    val coverImage: String? = null,
    val suggestions: List<Destination> = emptyList(),
    val errors: Map<ValidationError.Field, String> = emptyMap(),
    val isSaving: Boolean = false,
    val message: String? = null,
) : UiState

sealed interface TripFormEvent : UiEvent {
    data class TitleChanged(val value: String) : TripFormEvent
    data class DescriptionChanged(val value: String) : TripFormEvent
    data class DestinationChanged(val value: String) : TripFormEvent
    data class DestinationPicked(val destination: Destination) : TripFormEvent
    data class DatesChanged(val start: LocalDate?, val end: LocalDate?) : TripFormEvent
    data class BudgetChanged(val value: String) : TripFormEvent
    data class CurrencyChanged(val currency: Currency) : TripFormEvent
    data class TravelerDraftChanged(val value: String) : TripFormEvent
    data object AddTraveler : TripFormEvent
    data class RemoveTraveler(val name: String) : TripFormEvent
    data class CoverImageChanged(val uri: String?) : TripFormEvent
    data object Save : TripFormEvent
    data object MessageShown : TripFormEvent
}

sealed interface TripFormEffect : UiEffect { data class Saved(val tripId: String, val isNew: Boolean) : TripFormEffect }

@OptIn(FlowPreview::class)
class CreateTripViewModel(
    private val tripId: String?,
    private val presetDestinationId: String?,
    private val createTrip: CreateTripUseCase,
    private val updateTrip: UpdateTripUseCase,
    private val getTripDetails: GetTripDetailsUseCase,
    private val searchDestinations: SearchDestinationsUseCase,
    private val getDestination: GetDestinationDetailsUseCase,
    private val getProfile: GetProfileUseCase,
) : BaseViewModel<TripFormState, TripFormEvent, TripFormEffect>(TripFormState(isEditing = tripId != null, isLoading = tripId != null)) {

    private val destinationQuery = MutableStateFlow("")

    init {
        viewModelScope.launch { prefill() }
        viewModelScope.launch {
            destinationQuery.debounce(250).flatMapLatest { searchDestinations(it) }
                .catch { /* Suggestions are optional; the field still accepts free text. */ }
                .collect { results ->
                    val query = currentState.destination.trim()
                    val visible = if (query.length < 2 || currentState.destinationId != null) emptyList() else results.take(5)
                    setState { copy(suggestions = visible) }
                }
        }
    }

    private suspend fun prefill() {
        if (tripId != null) {
            val details = getTripDetails(tripId).firstOrNull()
            if (details == null) {
                setState { copy(isLoading = false, message = AppError.NotFound("trip", tripId).userMessage) }
                return
            }
            val trip = details.trip
            setState {
                copy(
                    isLoading = false,
                    title = trip.title,
                    description = trip.description,
                    destination = trip.destination,
                    destinationId = trip.destinationId,
                    startDate = trip.startDate,
                    endDate = trip.endDate,
                    budget = trip.totalBudget.major.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() },
                    currency = trip.currency,
                    travelers = trip.travelers,
                    coverImage = trip.coverImage,
                )
            }
        } else {
            val profile = runCatching { getProfile().first() }.getOrNull()
            setState {
                copy(
                    currency = profile?.homeCurrency ?: Currency.USD,
                    travelers = listOf(profile?.name?.takeIf { it.isNotBlank() } ?: "You"),
                )
            }
            presetDestinationId?.let { id ->
                getDestination(id).firstOrNull()?.let { destination -> onEvent(TripFormEvent.DestinationPicked(destination)) }
            }
        }
    }

    override fun onEvent(event: TripFormEvent) {
        when (event) {
            is TripFormEvent.TitleChanged -> setState { copy(title = event.value, errors = errors - ValidationError.Field.TITLE) }
            is TripFormEvent.DescriptionChanged -> setState { copy(description = event.value) }
            is TripFormEvent.DestinationChanged -> {
                setState { copy(destination = event.value, destinationId = null, errors = errors - ValidationError.Field.DESTINATION) }
                destinationQuery.value = event.value
            }
            is TripFormEvent.DestinationPicked -> setState {
                copy(
                    destination = "${event.destination.name}, ${event.destination.country}",
                    destinationId = event.destination.id,
                    coverImage = coverImage ?: event.destination.imageUrl,
                    title = title.ifBlank { "Trip to ${event.destination.name}" },
                    suggestions = emptyList(),
                    errors = errors - ValidationError.Field.DESTINATION,
                )
            }
            is TripFormEvent.DatesChanged -> setState {
                copy(
                    startDate = event.start,
                    endDate = event.end,
                    errors = errors - ValidationError.Field.START_DATE - ValidationError.Field.END_DATE - ValidationError.Field.DATE_RANGE,
                )
            }
            is TripFormEvent.BudgetChanged -> setState {
                copy(budget = event.value.filter { it.isDigit() || it == '.' }.take(12), errors = errors - ValidationError.Field.BUDGET)
            }
            is TripFormEvent.CurrencyChanged -> setState { copy(currency = event.currency) }
            is TripFormEvent.TravelerDraftChanged -> setState { copy(travelerDraft = event.value.take(30)) }
            TripFormEvent.AddTraveler -> setState {
                val name = travelerDraft.trim()
                if (name.isEmpty() || travelers.any { it.equals(name, ignoreCase = true) }) copy(travelerDraft = "")
                else copy(travelers = travelers + name, travelerDraft = "", errors = errors - ValidationError.Field.TRAVELERS)
            }
            is TripFormEvent.RemoveTraveler -> setState { copy(travelers = travelers - event.name) }
            is TripFormEvent.CoverImageChanged -> setState { copy(coverImage = event.uri) }
            TripFormEvent.Save -> save()
            TripFormEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun save() {
        if (currentState.isSaving) return
        val s = currentState
        val pendingTraveler = s.travelerDraft.trim().takeIf { it.isNotEmpty() }
        val input = TripInput(
            title = s.title,
            description = s.description,
            destination = s.destination,
            destinationId = s.destinationId,
            startDate = s.startDate,
            endDate = s.endDate,
            budgetMajor = s.budget.ifBlank { "0" }.toDoubleOrNull(),
            currencyCode = s.currency.code,
            travelers = s.travelers + listOfNotNull(pendingTraveler),
            coverImage = s.coverImage,
        )
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            val result = if (tripId == null) createTrip(input) else updateTrip(tripId, input)
            when (result) {
                is AppResult.Success -> sendEffect(TripFormEffect.Saved(result.data.id, isNew = tripId == null))
                is AppResult.Failure -> setState {
                    val error = result.error
                    if (error is AppError.Validation) copy(isSaving = false, errors = error.errors.byField())
                    else copy(isSaving = false, message = error.toMessage())
                }
            }
        }
    }
}

// endregion

// region Trip details

data class TripDetailsState(
    val content: ContentState<TripDetails> = ContentState.Loading,
    val showDeleteConfirmation: Boolean = false,
    val message: String? = null,
) : UiState

sealed interface TripDetailsEvent : UiEvent {
    data object DeleteRequested : TripDetailsEvent
    data object DeleteDismissed : TripDetailsEvent
    data object DeleteConfirmed : TripDetailsEvent
    data object MessageShown : TripDetailsEvent
}

sealed interface TripDetailsEffect : UiEffect { data object Deleted : TripDetailsEffect }

class TripDetailsViewModel(
    private val tripId: String,
    getTripDetails: GetTripDetailsUseCase,
    private val deleteTrip: DeleteTripUseCase,
) : BaseViewModel<TripDetailsState, TripDetailsEvent, TripDetailsEffect>(TripDetailsState()) {

    private var isDeleting = false

    init {
        viewModelScope.launch {
            getTripDetails(tripId)
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { details ->
                    // A null emission after deleting is expected; the screen is closing.
                    if (details == null && !isDeleting) setState { copy(content = ContentState.Error(AppError.NotFound("trip", tripId).userMessage)) }
                    if (details != null) setState { copy(content = ContentState.Success(details)) }
                }
        }
    }

    override fun onEvent(event: TripDetailsEvent) {
        when (event) {
            TripDetailsEvent.DeleteRequested -> setState { copy(showDeleteConfirmation = true) }
            TripDetailsEvent.DeleteDismissed -> setState { copy(showDeleteConfirmation = false) }
            TripDetailsEvent.DeleteConfirmed -> delete()
            TripDetailsEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun delete() {
        if (isDeleting) return
        isDeleting = true
        setState { copy(showDeleteConfirmation = false) }
        viewModelScope.launch {
            when (val result = deleteTrip(tripId)) {
                is AppResult.Success -> sendEffect(TripDetailsEffect.Deleted)
                is AppResult.Failure -> {
                    isDeleting = false
                    setState { copy(message = result.error.toMessage()) }
                }
            }
        }
    }
}

// endregion
