package com.manihq.tripmate.domain.usecase

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.IdGenerator
import com.manihq.tripmate.core.TimeProvider
import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.model.BudgetPace
import com.manihq.tripmate.domain.model.BudgetSummary
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.ExpenseSummary
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.SplitResult
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.repository.ExpenseRepository
import com.manihq.tripmate.domain.repository.TripRepository
import com.manihq.tripmate.domain.validation.ExpenseInput
import com.manihq.tripmate.domain.validation.ExpenseValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.datetime.LocalDate

class AddExpenseUseCase(
    private val trips: TripRepository,
    private val expenses: ExpenseRepository,
    private val ids: IdGenerator,
    private val time: TimeProvider,
) {
    suspend operator fun invoke(input: ExpenseInput): AppResult<Expense> {
        val trip = when (val result = trips.getTrip(input.tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        val errors = ExpenseValidator.validate(input, trip.travelers, trip.startDate, trip.endDate)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        return expenses.addExpense(input.toExpense(id = ids.newId(), trip = trip, createdAt = time.nowEpochMillis()))
    }
}

class UpdateExpenseUseCase(
    private val trips: TripRepository,
    private val expenses: ExpenseRepository,
) {
    suspend operator fun invoke(expenseId: String, input: ExpenseInput): AppResult<Expense> {
        val existing = when (val result = expenses.getExpense(expenseId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        val trip = when (val result = trips.getTrip(existing.tripId)) {
            is AppResult.Failure -> return result
            is AppResult.Success -> result.data
        }
        // A traveler removed from the trip may still be the payer of an older expense; keep that valid.
        val knownPeople = (trip.travelers + existing.paidBy + existing.splitBetween).distinct()
        val errors = ExpenseValidator.validate(input, knownPeople, trip.startDate, trip.endDate)
        if (errors.isNotEmpty()) return AppResult.Failure(AppError.Validation(errors))
        return expenses.updateExpense(input.toExpense(id = existing.id, trip = trip, createdAt = existing.createdAt))
    }
}

class DeleteExpenseUseCase(private val expenses: ExpenseRepository) {
    suspend operator fun invoke(expenseId: String): AppResult<Unit> = expenses.deleteExpense(expenseId)
}

class GetExpensesUseCase(private val expenses: ExpenseRepository) {
    operator fun invoke(tripId: String): Flow<List<Expense>> = expenses.observeExpenses(tripId)
}

/** Total of a list of expenses in a target currency (foreign-currency expenses are converted). */
class CalculateTotalExpensesUseCase(private val calculator: ExpenseCalculator) {
    operator fun invoke(expenses: List<Expense>, currency: Currency): Money = calculator.total(expenses, currency)
    fun summary(expenses: List<Expense>, currency: Currency): ExpenseSummary = calculator.summarize(expenses, currency)
    fun budget(budget: Money, expenses: List<Expense>): BudgetSummary = calculator.budget(budget, expenses)

    /** Average spend per day so far, the daily allowance for the days left and the projected trip total. */
    fun pace(trip: Trip, expenses: List<Expense>, today: LocalDate): BudgetPace =
        calculator.pace(trip.totalBudget, expenses, trip.startDate, trip.endDate, today)
}

/** Who paid what, each traveler's fair share, and who should pay whom to settle up. */
class SplitExpenseUseCase(private val calculator: ExpenseCalculator) {
    operator fun invoke(expenses: List<Expense>, travelers: List<String>, currency: Currency): SplitResult =
        calculator.split(expenses, travelers, currency)
}

/** Everything the expenses screen shows, recomputed whenever the trip or its expenses change. */
data class ExpenseOverview(
    val trip: Trip,
    val expenses: List<Expense>,
    val summary: ExpenseSummary,
    val budget: BudgetSummary,
    val split: SplitResult,
)

class GetExpenseOverviewUseCase(
    private val trips: TripRepository,
    private val expenses: ExpenseRepository,
    private val calculator: ExpenseCalculator,
) {
    operator fun invoke(tripId: String): Flow<ExpenseOverview> =
        combine(trips.observeTrip(tripId).filterNotNull(), expenses.observeExpenses(tripId)) { trip, list ->
            ExpenseOverview(
                trip = trip,
                expenses = list,
                summary = calculator.summarize(list, trip.currency),
                budget = calculator.budget(trip.totalBudget, list),
                split = calculator.split(list, trip.travelers, trip.currency),
            )
        }
}

private fun ExpenseInput.toExpense(id: String, trip: Trip, createdAt: Long): Expense {
    val currency = requireNotNull(Currency.fromCode(currencyCode))
    return Expense(
        id = id,
        tripId = trip.id,
        title = title.trim(),
        amount = Money.ofMajor(requireNotNull(amountMajor), currency),
        category = ExpenseCategory.valueOf(categoryName),
        paidBy = paidBy,
        date = requireNotNull(date),
        notes = notes.trim(),
        // Splitting between everyone is stored as an empty list so new travelers are included automatically.
        splitBetween = if (splitBetween.toSet() == trip.travelers.toSet()) emptyList() else splitBetween.distinct(),
        createdAt = createdAt,
    )
}
