package com.manihq.tripmate.core

import kotlin.coroutines.cancellation.CancellationException

/**
 * Result type returned by every use case. A sealed class (not an interface) so that Swift sees concrete
 * `AppResultSuccess` / `AppResultFailure` classes; [getOrNull] and [errorOrNull] avoid generic casts in Swift.
 */
sealed class AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()

    val isSuccess: Boolean get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): AppError? = (this as? Failure)?.error

    inline fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Failure -> this
    }

    inline fun onSuccess(action: (T) -> Unit): AppResult<T> {
        if (this is Success) action(data)
        return this
    }

    inline fun onFailure(action: (AppError) -> Unit): AppResult<T> {
        if (this is Failure) action(error)
        return this
    }
}

/**
 * Runs [block], converting thrown exceptions into [AppResult.Failure]. Cancellation is rethrown so that
 * structured concurrency keeps working; nothing is silently swallowed because the error is returned.
 */
inline fun <T> appResultOf(onError: (Throwable) -> AppError = { it.toAppError() }, block: () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Failure(onError(e))
    }
