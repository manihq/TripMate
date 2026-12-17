package com.manihq.tripmate.domain

import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.calculation.FixedRateCurrencyConverter
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.Settlement
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpenseCalculatorTest {

    private val converter = FixedRateCurrencyConverter(mapOf(Currency.USD to 1.0, Currency.EUR to 0.5, Currency.JPY to 100.0))
    private val calculator = ExpenseCalculator(converter)

    private fun expense(
        amountMinor: Long,
        paidBy: String,
        currency: Currency = Currency.USD,
        category: ExpenseCategory = ExpenseCategory.FOOD,
        splitBetween: List<String> = emptyList(),
    ) = Expense(
        id = "e-$amountMinor-$paidBy",
        tripId = "t",
        title = "x",
        amount = Money(amountMinor, currency),
        category = category,
        paidBy = paidBy,
        date = LocalDate(2026, 1, 1),
        notes = "",
        splitBetween = splitBetween,
        createdAt = 0,
    )

    @Test
    fun totalConvertsForeignCurrencies() {
        // 10.00 EUR at 0.5 EUR/USD = 20.00 USD; 1,000 JPY at 100 JPY/USD = 10.00 USD.
        val total = calculator.total(
            listOf(expense(1_000, "A"), expense(1_000, "A", Currency.EUR), expense(1_000, "A", Currency.JPY)),
            Currency.USD,
        )
        assertEquals(Money(4_000, Currency.USD), total)
    }

    @Test
    fun totalOfNoExpensesIsZero() {
        assertEquals(Money.zero(Currency.EUR), calculator.total(emptyList(), Currency.EUR))
    }

    @Test
    fun summaryGroupsByCategoryLargestFirst() {
        val summary = calculator.summarize(
            listOf(
                expense(1_000, "A", category = ExpenseCategory.FOOD),
                expense(3_000, "A", category = ExpenseCategory.TRANSPORT),
                expense(1_000, "B", category = ExpenseCategory.FOOD),
            ),
            Currency.USD,
        )
        assertEquals(Money(5_000, Currency.USD), summary.total)
        assertEquals(listOf(ExpenseCategory.TRANSPORT, ExpenseCategory.FOOD), summary.byCategory.map { it.category })
        assertEquals(0.6, summary.byCategory.first().fraction, 1e-9)
        assertEquals(3, summary.expenseCount)
    }

    @Test
    fun budgetReportsRemainingAndPercentage() {
        val budget = calculator.budget(Money(10_000, Currency.USD), listOf(expense(2_500, "A"), expense(5_000, "B")))
        assertEquals(Money(2_500, Currency.USD), budget.remaining)
        assertEquals(75, budget.usagePercent)
        assertEquals(false, budget.isOverBudget)
    }

    @Test
    fun budgetOverspendIsNegativeRemaining() {
        val budget = calculator.budget(Money(1_000, Currency.USD), listOf(expense(1_500, "A")))
        assertTrue(budget.isOverBudget)
        assertEquals(Money(-500, Currency.USD), budget.remaining)
        assertEquals(150, budget.usagePercent)
    }

    @Test
    fun zeroBudgetHasZeroUsage() {
        assertEquals(0, calculator.budget(Money(0, Currency.USD), listOf(expense(100, "A"))).usagePercent)
    }

    @Test
    fun sharesAlwaysSumToTheAmount() {
        assertEquals(listOf(334L, 333L, 333L), calculator.shares(1_000, 3))
        for (amount in listOf(1L, 7L, 100L, 99_999L)) {
            for (count in 1..7) {
                val shares = calculator.shares(amount, count)
                assertEquals(amount, shares.sum())
                assertTrue(shares.max() - shares.min() <= 1)
            }
        }
    }

    @Test
    fun splitEquallyBetweenAllTravelers() {
        // A pays 90 for everyone; B pays 30 for everyone. Total 120, share 40 each.
        val result = calculator.split(listOf(expense(9_000, "A"), expense(3_000, "B")), listOf("A", "B", "C"), Currency.USD)
        val net = result.balances.associate { it.traveler to it.net.minor }
        assertEquals(mapOf("A" to 5_000L, "B" to -1_000L, "C" to -4_000L), net)
        assertEquals(0L, net.values.sum())
        assertEquals(
            listOf(Settlement("C", "A", Money(4_000, Currency.USD)), Settlement("B", "A", Money(1_000, Currency.USD))),
            result.settlements,
        )
    }

    @Test
    fun splitRespectsSubsetOfParticipants() {
        // B buys souvenirs only for B and C.
        val result = calculator.split(listOf(expense(2_000, "B", splitBetween = listOf("B", "C"))), listOf("A", "B", "C"), Currency.USD)
        val share = result.balances.associate { it.traveler to it.share.minor }
        assertEquals(mapOf("A" to 0L, "B" to 1_000L, "C" to 1_000L), share)
        assertEquals(listOf(Settlement("C", "B", Money(1_000, Currency.USD))), result.settlements)
    }

    @Test
    fun splitWithUnevenAmountStillBalances() {
        val result = calculator.split(listOf(expense(1_000, "A")), listOf("A", "B", "C"), Currency.USD)
        assertEquals(0L, result.balances.sumOf { it.net.minor })
        assertEquals(666L, result.settlements.sumOf { it.amount.minor })
    }

    @Test
    fun everyoneEvenProducesNoSettlements() {
        val result = calculator.split(listOf(expense(1_000, "A"), expense(1_000, "B")), listOf("A", "B"), Currency.USD)
        assertTrue(result.settlements.isEmpty())
    }

    // Trip from 1 to 10 January 2026 (10 days) with a 1,000.00 USD budget.
    private val start = LocalDate(2026, 1, 1)
    private val end = LocalDate(2026, 1, 10)
    private val tripBudget = Money(100_000, Currency.USD)

    @Test
    fun paceMidTripAveragesElapsedDaysAndProjects() {
        // 400.00 spent by the end of day 4: 100.00/day, projected 1,000.00, 600.00 left over 6 days.
        val pace = calculator.pace(tripBudget, listOf(expense(40_000, "A")), start, end, LocalDate(2026, 1, 4))
        assertEquals(4, pace.daysElapsed)
        assertEquals(6, pace.daysRemaining)
        assertEquals(Money(10_000, Currency.USD), pace.averagePerDay)
        assertEquals(Money(10_000, Currency.USD), pace.dailyAllowance)
        assertEquals(Money(100_000, Currency.USD), pace.projectedTotal)
        assertTrue(pace.isOnTrack)
    }

    @Test
    fun paceFlagsOverspendingBeforeTheBudgetRunsOut() {
        // 600.00 after 3 days is still under budget, but projects to 2,000.00.
        val pace = calculator.pace(tripBudget, listOf(expense(60_000, "A")), start, end, LocalDate(2026, 1, 3))
        assertEquals(Money(200_000, Currency.USD), pace.projectedTotal)
        assertEquals(Money(5_714, Currency.USD), pace.dailyAllowance) // 400.00 / 7, rounded down
        assertTrue(!pace.isOnTrack)
    }

    @Test
    fun paceBeforeTheTripUsesPrepaidSpending() {
        val pace = calculator.pace(tripBudget, listOf(expense(30_000, "A")), start, end, LocalDate(2025, 12, 20))
        assertEquals(0, pace.daysElapsed)
        assertEquals(Money.zero(Currency.USD), pace.averagePerDay)
        assertEquals(Money(30_000, Currency.USD), pace.projectedTotal)
        assertEquals(Money(7_000, Currency.USD), pace.dailyAllowance) // 700.00 over 10 days
    }

    @Test
    fun paceAfterTheTripCountsEveryDayAndHasNoAllowance() {
        val pace = calculator.pace(tripBudget, listOf(expense(120_000, "A")), start, end, LocalDate(2026, 2, 1))
        assertEquals(10, pace.daysElapsed)
        assertEquals(0, pace.daysRemaining)
        assertEquals(Money(120_000, Currency.USD), pace.projectedTotal)
        assertEquals(Money.zero(Currency.USD), pace.dailyAllowance)
        assertTrue(!pace.isOnTrack)
    }

    @Test
    fun paceConvertsForeignCurrencyExpensesAndHandlesNoBudget() {
        // 10.00 EUR at 0.5 EUR/USD = 20.00 USD on day 1 of 10.
        val pace = calculator.pace(Money.zero(Currency.USD), listOf(expense(1_000, "A", Currency.EUR)), start, end, start)
        assertEquals(Money(2_000, Currency.USD), pace.averagePerDay)
        assertEquals(Money(20_000, Currency.USD), pace.projectedTotal)
        assertEquals(Money.zero(Currency.USD), pace.dailyAllowance)
        assertTrue(pace.isOnTrack)
    }
}
