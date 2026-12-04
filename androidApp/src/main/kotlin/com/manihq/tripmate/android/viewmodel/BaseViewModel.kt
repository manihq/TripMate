package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.ViewModel
import com.manihq.tripmate.core.AppError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/** Immutable snapshot rendered by a screen. */
interface UiState

/** Something the user did (tap, text change, retry). */
interface UiEvent

/** A one-off instruction for the UI (navigate, show a snackbar) that must be handled exactly once. */
interface UiEffect

/**
 * Unidirectional data flow: the screen sends [UiEvent]s to [onEvent], renders [state], and handles [effects].
 * Effects go through a [Channel] so each is delivered once, even across configuration changes, instead of
 * being replayed like state would be.
 */
abstract class BaseViewModel<S : UiState, E : UiEvent, F : UiEffect>(initialState: S) : ViewModel() {

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<S> = _state.asStateFlow()

    private val _effects = Channel<F>(Channel.BUFFERED)
    val effects: Flow<F> = _effects.receiveAsFlow()

    abstract fun onEvent(event: E)

    protected val currentState: S get() = _state.value

    protected fun setState(reducer: S.() -> S) = _state.update(reducer)

    protected fun sendEffect(effect: F) {
        _effects.trySend(effect)
    }
}

/** Generic loading / success / empty / error wrapper for screens that show one piece of content. */
sealed interface ContentState<out T> {
    data object Loading : ContentState<Nothing>
    data object Empty : ContentState<Nothing>
    data class Success<T>(val data: T) : ContentState<T>
    data class Error(val message: String) : ContentState<Nothing>
}

/** Converts an error into the user-facing message; internal details never reach the UI. */
fun AppError.toMessage(): String = userMessage
