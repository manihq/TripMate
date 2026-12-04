package com.manihq.tripmate.data

import app.cash.turbine.test
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.usecase.DeleteExpenseUseCase
import com.manihq.tripmate.domain.usecase.GetExpenseOverviewUseCase
import com.manihq.tripmate.domain.usecase.UpdateExpenseUseCase
import com.manihq.tripmate.testing.TestEnvironment
import com.manihq.tripmate.testing.expenseInput
import com.manihq.tripmate.testing.requireFailure
import com.manihq.tripmate.testing.requireSuccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpenseFlowsTest {

    @Test
    fun invalidAmountIsRejectedWithFieldError() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val error = env.addExpense(expenseInput(trip.id, "Taxi", -3.0, "Asha", Currency.USD, trip.startDate))
            .requireFailure<AppError.Validation>()
        assertEquals(ValidationError.Field.AMOUNT, error.errors.single().field)
    }

    @Test
    fun expenseOverviewUpdatesWhenExpensesChange() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip(budget = 300.0, travelers = listOf("Asha", "Ben", "Chen"))
        GetExpenseOverviewUseCase(env.trips, env.expenses, env.calculator)(trip.id).test {
            assertEquals(Money.zero(Currency.USD), awaitItem().summary.total)

            env.givenExpense(trip, "Hotel", 90.0, "Asha")
            val overview = awaitItem()
            assertEquals(Money(9_000, Currency.USD), overview.summary.total)
            assertEquals(30, overview.budget.usagePercent)
            assertEquals(2, overview.split.settlements.size)
            assertTrue(overview.split.settlements.all { it.to == "Asha" && it.amount == Money(3_000, Currency.USD) })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun foreignCurrencyExpenseIsConvertedIntoTripCurrency() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip(currency = Currency.USD)
        env.givenExpense(trip, "Ramen", 1_500.0, "Asha", currency = Currency.JPY)

        val overview = GetExpenseOverviewUseCase(env.trips, env.expenses, env.calculator)(trip.id).first()
        assertEquals(Money(1_000, Currency.USD), overview.summary.total) // 1,500 JPY at 150 JPY/USD
        assertEquals(Money(1_500, Currency.JPY), overview.expenses.single().amount)
    }

    @Test
    fun updateAndDeleteExpense() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip()
        val expense = env.givenExpense(trip, "Lunch", 20.0, "Asha")

        val updated = UpdateExpenseUseCase(env.trips, env.expenses)(
            expense.id,
            expenseInput(trip.id, "Lunch for two", 24.0, "Ben", Currency.USD, trip.startDate, splitBetween = listOf("Asha", "Ben")),
        ).requireSuccess()
        assertEquals("Lunch for two", updated.title)
        assertEquals(Money(2_400, Currency.USD), updated.amount)
        assertEquals(listOf("Asha", "Ben"), updated.splitBetween)

        DeleteExpenseUseCase(env.expenses)(expense.id).requireSuccess()
        assertTrue(env.expenses.observeExpenses(trip.id).first().isEmpty())
    }

    @Test
    fun splittingBetweenEveryoneIsStoredAsEveryone() = runTest {
        val env = TestEnvironment(UnconfinedTestDispatcher(testScheduler))
        val trip = env.givenTrip(travelers = listOf("Asha", "Ben"))
        val expense = env.addExpense(
            expenseInput(trip.id, "Taxi", 10.0, "Asha", Currency.USD, trip.startDate, splitBetween = listOf("Ben", "Asha")),
        ).requireSuccess()
        assertTrue(expense.splitBetween.isEmpty())
    }
}
