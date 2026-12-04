package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.viewModelScope
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.domain.model.ActivityCategory
import com.manihq.tripmate.domain.model.ItineraryDay
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.usecase.AddItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.DeleteItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.GetItineraryUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.ReorderItineraryUseCase
import com.manihq.tripmate.domain.usecase.UpdateItineraryItemUseCase
import com.manihq.tripmate.domain.validation.ItineraryInput
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

// region Itinerary timeline

data class ItineraryState(
    val days: List<ItineraryDay> = emptyList(),
    val selectedDayIndex: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val pendingDelete: ItineraryItem? = null,
    val message: String? = null,
) : UiState {
    val selectedDay: ItineraryDay? get() = days.getOrNull(selectedDayIndex)
}

sealed interface ItineraryEvent : UiEvent {
    data class DaySelected(val index: Int) : ItineraryEvent
    data class Move(val fromIndex: Int, val toIndex: Int) : ItineraryEvent
    data class DeleteRequested(val item: ItineraryItem) : ItineraryEvent
    data object DeleteDismissed : ItineraryEvent
    data object DeleteConfirmed : ItineraryEvent
    data object MessageShown : ItineraryEvent
}

sealed interface ItineraryEffect : UiEffect

class ItineraryViewModel(
    tripId: String,
    getItinerary: GetItineraryUseCase,
    private val reorder: ReorderItineraryUseCase,
    private val deleteItem: DeleteItineraryItemUseCase,
    initialDate: LocalDate?,
) : BaseViewModel<ItineraryState, ItineraryEvent, ItineraryEffect>(ItineraryState()) {

    private var initialDayApplied = initialDate == null
    private val initialDate = initialDate

    init {
        viewModelScope.launch {
            getItinerary(tripId)
                .catch { setState { copy(isLoading = false, error = it.toAppErrorMessage()) } }
                .collect { days ->
                    setState {
                        val index = if (!initialDayApplied) days.indexOfFirst { it.date == initialDate }.coerceAtLeast(0) else selectedDayIndex
                        copy(days = days, isLoading = false, error = null, selectedDayIndex = index.coerceIn(0, (days.size - 1).coerceAtLeast(0)))
                    }
                    initialDayApplied = true
                }
        }
    }

    override fun onEvent(event: ItineraryEvent) {
        when (event) {
            is ItineraryEvent.DaySelected -> setState { copy(selectedDayIndex = event.index) }
            is ItineraryEvent.Move -> move(event.fromIndex, event.toIndex)
            is ItineraryEvent.DeleteRequested -> setState { copy(pendingDelete = event.item) }
            ItineraryEvent.DeleteDismissed -> setState { copy(pendingDelete = null) }
            ItineraryEvent.DeleteConfirmed -> delete()
            ItineraryEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun move(from: Int, to: Int) {
        val day = currentState.selectedDay ?: return
        viewModelScope.launch {
            reorder(day, from, to).onFailure { error -> setState { copy(message = error.toMessage()) } }
        }
    }

    private fun delete() {
        val item = currentState.pendingDelete ?: return
        setState { copy(pendingDelete = null) }
        viewModelScope.launch {
            deleteItem(item.id).onFailure { error -> setState { copy(message = error.toMessage()) } }
        }
    }
}

// endregion

// region Add / edit activity

data class ActivityFormState(
    val isEditing: Boolean = false,
    val trip: Trip? = null,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val date: LocalDate? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val category: ActivityCategory = ActivityCategory.SIGHTSEEING,
    val notes: String = "",
    val errors: Map<ValidationError.Field, String> = emptyMap(),
    val isSaving: Boolean = false,
    val message: String? = null,
) : UiState

sealed interface ActivityFormEvent : UiEvent {
    data class TitleChanged(val value: String) : ActivityFormEvent
    data class DescriptionChanged(val value: String) : ActivityFormEvent
    data class LocationChanged(val value: String) : ActivityFormEvent
    data class DateChanged(val value: LocalDate) : ActivityFormEvent
    data class StartTimeChanged(val value: LocalTime?) : ActivityFormEvent
    data class EndTimeChanged(val value: LocalTime?) : ActivityFormEvent
    data class CategoryChanged(val value: ActivityCategory) : ActivityFormEvent
    data class NotesChanged(val value: String) : ActivityFormEvent
    data object Save : ActivityFormEvent
    data object MessageShown : ActivityFormEvent
}

sealed interface ActivityFormEffect : UiEffect { data object Saved : ActivityFormEffect }

class AddItineraryViewModel(
    private val tripId: String,
    private val itemId: String?,
    presetDate: LocalDate?,
    private val getTripDetails: GetTripDetailsUseCase,
    private val getItinerary: GetItineraryUseCase,
    private val addItem: AddItineraryItemUseCase,
    private val updateItem: UpdateItineraryItemUseCase,
) : BaseViewModel<ActivityFormState, ActivityFormEvent, ActivityFormEffect>(ActivityFormState(isEditing = itemId != null, date = presetDate)) {

    init {
        viewModelScope.launch {
            val trip = getTripDetails(tripId).firstOrNull()?.trip
            if (trip == null) {
                setState { copy(message = AppError.NotFound("trip", tripId).userMessage) }
                return@launch
            }
            setState { copy(trip = trip, date = date ?: trip.startDate) }
            if (itemId != null) {
                val item = getItinerary(tripId).firstOrNull()?.flatMap { it.items }?.firstOrNull { it.id == itemId }
                if (item == null) {
                    setState { copy(message = AppError.NotFound("activity", itemId).userMessage) }
                } else {
                    setState {
                        copy(
                            title = item.title, description = item.description, location = item.location, date = item.date,
                            startTime = item.startTime, endTime = item.endTime, category = item.category, notes = item.notes,
                        )
                    }
                }
            }
        }
    }

    override fun onEvent(event: ActivityFormEvent) {
        when (event) {
            is ActivityFormEvent.TitleChanged -> setState { copy(title = event.value, errors = errors - ValidationError.Field.TITLE) }
            is ActivityFormEvent.DescriptionChanged -> setState { copy(description = event.value) }
            is ActivityFormEvent.LocationChanged -> setState { copy(location = event.value) }
            is ActivityFormEvent.DateChanged -> setState { copy(date = event.value, errors = errors - ValidationError.Field.DATE) }
            is ActivityFormEvent.StartTimeChanged -> setState { copy(startTime = event.value, errors = errors - ValidationError.Field.TIME_RANGE) }
            is ActivityFormEvent.EndTimeChanged -> setState { copy(endTime = event.value, errors = errors - ValidationError.Field.TIME_RANGE) }
            is ActivityFormEvent.CategoryChanged -> setState { copy(category = event.value) }
            is ActivityFormEvent.NotesChanged -> setState { copy(notes = event.value) }
            ActivityFormEvent.Save -> save()
            ActivityFormEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun save() {
        if (currentState.isSaving) return
        val s = currentState
        val input = ItineraryInput(
            tripId = tripId, title = s.title, description = s.description, location = s.location, date = s.date,
            startTime = s.startTime, endTime = s.endTime, categoryName = s.category.name, notes = s.notes,
        )
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            val result = if (itemId == null) addItem(input) else updateItem(itemId, input)
            when (result) {
                is AppResult.Success -> sendEffect(ActivityFormEffect.Saved)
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
