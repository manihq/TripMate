package com.manihq.tripmate.core

/**
 * Every failure that can reach the presentation layer. Internal exception details are kept in [cause]
 * for logging only; [userMessage] is the text that is safe to show to people.
 */
sealed class AppError(open val cause: Throwable? = null) {

    abstract val userMessage: String

    data class Database(override val cause: Throwable? = null) : AppError(cause) {
        override val userMessage: String = "We couldn't access your saved trips. Please try again."
    }

    data class Network(val kind: NetworkErrorKind, override val cause: Throwable? = null) : AppError(cause) {
        override val userMessage: String = when (kind) {
            NetworkErrorKind.NO_CONNECTION -> "You're offline. Showing the destinations saved on this device."
            NetworkErrorKind.TIMEOUT -> "The server took too long to respond. Please try again."
            NetworkErrorKind.SERVER -> "The destination service is having trouble right now."
            NetworkErrorKind.CLIENT -> "The request couldn't be completed."
            NetworkErrorKind.NOT_CONFIGURED -> "Online destination discovery isn't configured."
        }
    }

    data class Serialization(override val cause: Throwable? = null) : AppError(cause) {
        override val userMessage: String = "We received data we couldn't read."
    }

    data class Validation(val errors: List<ValidationError>) : AppError(null) {
        override val userMessage: String = errors.firstOrNull()?.message ?: "Please check the form."
    }

    data class NotFound(val entity: String, val id: String) : AppError(null) {
        override val userMessage: String = "This $entity no longer exists."
    }

    data class Unknown(override val cause: Throwable? = null) : AppError(cause) {
        override val userMessage: String = "Something went wrong. Please try again."
    }
}

enum class NetworkErrorKind { NO_CONNECTION, TIMEOUT, SERVER, CLIENT, NOT_CONFIGURED }

/** A single invalid field with a human-readable explanation. */
data class ValidationError(val field: Field, val message: String) {
    enum class Field {
        TITLE, DESTINATION, START_DATE, END_DATE, DATE_RANGE, BUDGET, CURRENCY, TRAVELERS,
        AMOUNT, PAID_BY, SPLIT_BETWEEN, DATE, TIME_RANGE, CATEGORY,
    }
}

/** Carries an [AppError] through APIs that can only signal failure by throwing, such as [kotlinx.coroutines.flow.Flow]. */
class AppException(val error: AppError) : Exception(error.userMessage, error.cause)

/** Maps any throwable to an [AppError] without losing an error that is already typed. */
fun Throwable.toAppError(): AppError = when (this) {
    is AppException -> error
    is kotlinx.serialization.SerializationException -> AppError.Serialization(this)
    else -> AppError.Unknown(this)
}
