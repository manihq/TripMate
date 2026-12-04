package com.manihq.tripmate.data.local

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppException
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.appResultOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext

private val log = Logger.withTag("Database")

/** Runs a database write off the main thread and turns failures into [AppError.Database] (typed errors pass through). */
internal suspend fun <T> dbCall(dispatcher: CoroutineDispatcher, block: suspend () -> T): AppResult<T> =
    withContext(dispatcher) {
        appResultOf(onError = { throwable ->
            if (throwable is AppException) {
                throwable.error
            } else {
                log.e(throwable) { "Database operation failed" }
                AppError.Database(throwable)
            }
        }) { block() }
    }

/** Rethrows query failures as [AppException] so observers receive a typed, user-safe error. */
internal fun <T> Flow<T>.mapDatabaseErrors(): Flow<T> = catch { throwable ->
    log.e(throwable) { "Database query failed" }
    throw AppException(if (throwable is AppException) throwable.error else AppError.Database(throwable))
}
