package com.manihq.tripmate.ios

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.toAppError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Handle returned to Swift; calling [cancel] stops the underlying coroutine. */
interface Cancellable {
    fun cancel()
}

/**
 * Bridges a Kotlin [Flow] to Swift callbacks.
 *
 * Kotlin/Native exports `Flow` as an opaque protocol that Swift can't iterate, so each subscription runs in
 * its own coroutine on the main dispatcher and calls back on the main thread. Swift owns the returned
 * [Cancellable] and cancels it when the view disappears (see SharedStateAdapter.swift). No third-party
 * interop library is needed, and cancellation is explicit and lifecycle-safe.
 */
class FlowWrapper<T : Any> internal constructor(private val flow: Flow<T>) {

    fun subscribe(onEach: (T) -> Unit, onError: (AppError) -> Unit): Cancellable {
        val scope: CoroutineScope = MainScope()
        flow
            .onEach { onEach(it) }
            .catch { onError(it.toAppError()) }
            .launchIn(scope)
        return object : Cancellable {
            override fun cancel() = scope.cancel()
        }
    }
}

/** Same as [FlowWrapper] for flows of nullable values (e.g. "trip may have been deleted"). */
class NullableFlowWrapper<T : Any> internal constructor(private val flow: Flow<T?>) {

    fun subscribe(onEach: (T?) -> Unit, onError: (AppError) -> Unit): Cancellable {
        val scope: CoroutineScope = MainScope()
        flow
            .onEach { onEach(it) }
            .catch { onError(it.toAppError()) }
            .launchIn(scope)
        return object : Cancellable {
            override fun cancel() = scope.cancel()
        }
    }
}

internal fun <T : Any> Flow<T>.wrap(): FlowWrapper<T> = FlowWrapper(this)
internal fun <T : Any> Flow<T?>.wrapNullable(): NullableFlowWrapper<T> = NullableFlowWrapper(this)
