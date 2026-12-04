package com.manihq.tripmate.android.viewmodel

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.core.toAppError

/** Logs the throwable (developer detail) and returns the user-safe message for it. */
fun Throwable.toAppErrorMessage(): String {
    Logger.withTag("UI").e(this) { "Flow failed" }
    return toAppError().userMessage
}

/** Field → message map used by the forms to show errors under the right input. */
fun List<ValidationError>.byField(): Map<ValidationError.Field, String> =
    groupBy { it.field }.mapValues { (_, errors) -> errors.first().message }
