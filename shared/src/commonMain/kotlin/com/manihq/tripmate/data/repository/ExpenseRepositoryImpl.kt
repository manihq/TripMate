package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppException
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.data.mapper.EntityMappers.encodeList
import com.manihq.tripmate.data.mapper.EntityMappers.toDomain
import com.manihq.tripmate.data.mapper.EntityMappers.toStored
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExpenseRepositoryImpl(
    database: TripMateDatabase,
    private val time: TimeProvider,
    private val dispatchers: DispatcherProvider,
) : ExpenseRepository {

    private val queries = database.expenseEntityQueries

    override fun observeExpenses(tripId: String): Flow<List<Expense>> =
        queries.selectByTrip(tripId).asFlow().mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }
            .mapDatabaseErrors()

    override fun observeRecentExpenses(limit: Int): Flow<List<Expense>> =
        queries.selectRecent(limit.toLong()).asFlow().mapToList(dispatchers.io)
            .map { rows -> rows.map { it.toDomain() } }
            .mapDatabaseErrors()

    override suspend fun getExpense(id: String): AppResult<Expense> = dbCall(dispatchers.io) {
        queries.selectById(id).executeAsOneOrNull()?.toDomain() ?: throw notFound(id)
    }

    override suspend fun addExpense(expense: Expense): AppResult<Expense> = dbCall(dispatchers.io) {
        queries.insert(
            id = expense.id,
            trip_id = expense.tripId,
            title = expense.title,
            amount_minor = expense.amount.minor,
            currency = expense.currency.code,
            category = expense.category.name,
            paid_by = expense.paidBy,
            date = expense.date.toStored(),
            notes = expense.notes,
            created_at = expense.createdAt.takeIf { it > 0 } ?: time.nowEpochMillis(),
            split_between = encodeList(expense.splitBetween),
        )
        queries.selectById(expense.id).executeAsOne().toDomain()
    }

    override suspend fun updateExpense(expense: Expense): AppResult<Expense> = dbCall(dispatchers.io) {
        queries.transactionWithResult {
            queries.selectById(expense.id).executeAsOneOrNull() ?: throw notFound(expense.id)
            queries.update(
                title = expense.title,
                amountMinor = expense.amount.minor,
                currency = expense.currency.code,
                category = expense.category.name,
                paidBy = expense.paidBy,
                date = expense.date.toStored(),
                notes = expense.notes,
                splitBetween = encodeList(expense.splitBetween),
                id = expense.id,
            )
            queries.selectById(expense.id).executeAsOne().toDomain()
        }
    }

    override suspend fun deleteExpense(id: String): AppResult<Unit> = dbCall(dispatchers.io) {
        queries.transaction {
            queries.selectById(id).executeAsOneOrNull() ?: throw notFound(id)
            queries.deleteById(id)
        }
    }

    private fun notFound(id: String) = AppException(AppError.NotFound("expense", id))
}
