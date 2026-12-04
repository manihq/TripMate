package com.manihq.tripmate.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Dispatchers are injected so tests can run on a single test dispatcher. */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

object DefaultDispatcherProvider : DispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

/** Source of "now" and "today" so date-dependent logic (trip status, validation) is testable. */
interface TimeProvider {
    fun nowEpochMillis(): Long
    fun today(): LocalDate
}

class SystemTimeProvider(
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : TimeProvider {
    override fun nowEpochMillis(): Long = clock.now().toEpochMilliseconds()
    override fun today(): LocalDate = clock.todayIn(timeZone())
}

fun interface IdGenerator {
    fun newId(): String
}

@OptIn(ExperimentalUuidApi::class)
object UuidGenerator : IdGenerator {
    override fun newId(): String = Uuid.random().toString()
}
