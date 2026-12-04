package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.viewModelScope
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.platform.GeoMath
import com.manihq.tripmate.domain.platform.GeoPoint
import com.manihq.tripmate.domain.usecase.GetDestinationDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetNearbyDestinationsUseCase
import com.manihq.tripmate.domain.usecase.GetSavedDestinationsUseCase
import com.manihq.tripmate.domain.usecase.RefreshDestinationsUseCase
import com.manihq.tripmate.domain.usecase.RemoveSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.SavedDestination
import com.manihq.tripmate.domain.usecase.SearchDestinationsUseCase
import com.manihq.tripmate.domain.usecase.ToggleSavedDestinationUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Shared by Explore, details and saved screens: saves/unsaves and reports failures. */
private suspend fun ToggleSavedDestinationUseCase.toggleAndDescribe(destination: Destination): String? =
    when (val result = this(destination)) {
        is AppResult.Success -> if (result.data) "Saved ${destination.name}" else "Removed ${destination.name}"
        is AppResult.Failure -> result.error.toMessage()
    }

// region Explore

data class DestinationsState(
    val query: String = "",
    val content: ContentState<List<Destination>> = ContentState.Loading,
    val isRefreshing: Boolean = false,
    val message: String? = null,
    /** Set while "Near me" is active: distance label per destination id, list sorted nearest first. */
    val distances: Map<String, String>? = null,
    val isLocating: Boolean = false,
) : UiState

sealed interface DestinationsEvent : UiEvent {
    data class QueryChanged(val query: String) : DestinationsEvent
    data class ToggleSaved(val destination: Destination) : DestinationsEvent
    data object Refresh : DestinationsEvent
    data object MessageShown : DestinationsEvent
    data object LocatingStarted : DestinationsEvent
    data class LocationResult(val point: GeoPoint?) : DestinationsEvent
    data object ClearNearMe : DestinationsEvent
}

sealed interface DestinationsEffect : UiEffect

class DestinationsViewModel(
    initialQuery: String,
    private val search: SearchDestinationsUseCase,
    private val refresh: RefreshDestinationsUseCase,
    private val toggleSaved: ToggleSavedDestinationUseCase,
    private val nearby: GetNearbyDestinationsUseCase,
) : BaseViewModel<DestinationsState, DestinationsEvent, DestinationsEffect>(DestinationsState(query = initialQuery)) {

    private sealed interface Mode {
        data class Search(val query: String) : Mode
        data class NearMe(val point: GeoPoint) : Mode
    }

    private val mode = MutableStateFlow<Mode>(Mode.Search(initialQuery))

    init {
        viewModelScope.launch {
            mode.debounce { if (it is Mode.Search) 200L else 0L }
                .distinctUntilChanged()
                .flatMapLatest<Mode, Pair<List<Destination>, Map<String, String>?>> { current ->
                    when (current) {
                        is Mode.Search -> search(current.query.trim()).map { it to null }
                        is Mode.NearMe -> nearby(current.point).map { list ->
                            list.map { it.destination } to list.associate { it.destination.id to GeoMath.formatDistance(it.distanceKm) }
                        }
                    }
                }
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { (list, distances) ->
                    setState { copy(content = if (list.isEmpty()) ContentState.Empty else ContentState.Success(list), distances = distances) }
                }
        }
    }

    override fun onEvent(event: DestinationsEvent) {
        when (event) {
            is DestinationsEvent.QueryChanged -> {
                setState { copy(query = event.query) }
                mode.value = Mode.Search(event.query)
            }
            DestinationsEvent.LocatingStarted -> setState { copy(isLocating = true) }
            is DestinationsEvent.LocationResult -> {
                setState { copy(isLocating = false, message = if (event.point == null) "Location unavailable. Check permission and location settings." else null) }
                event.point?.let { mode.value = Mode.NearMe(it) }
            }
            DestinationsEvent.ClearNearMe -> mode.value = Mode.Search(currentState.query)
            is DestinationsEvent.ToggleSaved -> viewModelScope.launch {
                val message = toggleSaved.toggleAndDescribe(event.destination)
                setState { copy(message = message) }
            }
            DestinationsEvent.Refresh -> {
                if (currentState.isRefreshing) return
                setState { copy(isRefreshing = true) }
                viewModelScope.launch {
                    val result = refresh()
                    setState {
                        copy(
                            isRefreshing = false,
                            message = when (result) {
                                is AppResult.Success -> "Destinations up to date"
                                is AppResult.Failure -> result.error.toMessage()
                            },
                        )
                    }
                }
            }
            DestinationsEvent.MessageShown -> setState { copy(message = null) }
        }
    }
}

// endregion

// region Destination details

data class DestinationDetailsState(val content: ContentState<Destination> = ContentState.Loading, val message: String? = null) : UiState

sealed interface DestinationDetailsEvent : UiEvent {
    data object ToggleSaved : DestinationDetailsEvent
    data object MessageShown : DestinationDetailsEvent
}

sealed interface DestinationDetailsEffect : UiEffect

class DestinationDetailsViewModel(
    private val destinationId: String,
    getDestination: GetDestinationDetailsUseCase,
    private val toggleSaved: ToggleSavedDestinationUseCase,
) : BaseViewModel<DestinationDetailsState, DestinationDetailsEvent, DestinationDetailsEffect>(DestinationDetailsState()) {

    init {
        viewModelScope.launch {
            getDestination(destinationId)
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { destination ->
                    setState {
                        copy(content = destination?.let { ContentState.Success(it) } ?: ContentState.Error(AppError.NotFound("destination", destinationId).userMessage))
                    }
                }
        }
    }

    override fun onEvent(event: DestinationDetailsEvent) {
        when (event) {
            DestinationDetailsEvent.ToggleSaved -> {
                val destination = (currentState.content as? ContentState.Success)?.data ?: return
                viewModelScope.launch { setState { copy(message = null) }; val m = toggleSaved.toggleAndDescribe(destination); setState { copy(message = m) } }
            }
            DestinationDetailsEvent.MessageShown -> setState { copy(message = null) }
        }
    }
}

// endregion

// region Saved places

data class SavedPlacesState(val content: ContentState<List<SavedDestination>> = ContentState.Loading, val message: String? = null) : UiState

sealed interface SavedPlacesEvent : UiEvent {
    data class Remove(val destinationId: String, val name: String) : SavedPlacesEvent
    data object MessageShown : SavedPlacesEvent
}

sealed interface SavedPlacesEffect : UiEffect

class SavedPlacesViewModel(
    getSaved: GetSavedDestinationsUseCase,
    private val remove: RemoveSavedDestinationUseCase,
) : BaseViewModel<SavedPlacesState, SavedPlacesEvent, SavedPlacesEffect>(SavedPlacesState()) {

    init {
        viewModelScope.launch {
            getSaved()
                .catch { setState { copy(content = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { list -> setState { copy(content = if (list.isEmpty()) ContentState.Empty else ContentState.Success(list)) } }
        }
    }

    override fun onEvent(event: SavedPlacesEvent) {
        when (event) {
            is SavedPlacesEvent.Remove -> viewModelScope.launch {
                when (val result = remove(event.destinationId)) {
                    is AppResult.Success -> setState { copy(message = "Removed ${event.name}") }
                    is AppResult.Failure -> setState { copy(message = result.error.toMessage()) }
                }
            }
            SavedPlacesEvent.MessageShown -> setState { copy(message = null) }
        }
    }
}

// endregion
