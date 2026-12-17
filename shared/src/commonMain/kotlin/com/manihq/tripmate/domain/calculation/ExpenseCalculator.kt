package com.manihq.tripmate.domain.calculation

import com.manihq.tripmate.domain.model.BudgetSummary
import com.manihq.tripmate.domain.model.CategoryTotal
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseSummary
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.Settlement
import com.manihq.tripmate.domain.model.SplitResult
import com.manihq.tripmate.domain.model.TravelerBalance
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Converts between currencies with fixed reference rates (units per 1 USD).
 *
 * TripMate works offline, so it ships with a rate table instead of calling a live FX API. The rates are
 * approximate and are only used to roll foreign-currency expenses up into the trip currency.
 */
interface CurrencyConverter {
    fun convert(money: Money, to: Currency): Money
}

class FixedRateCurrencyConverter(
    private val unitsPerUsd: Map<Currency, Double> = DEFAULT_RATES,
) : CurrencyConverter {

    override fun convert(money: Money, to: Currency): Money {
        if (money.currency == to) return money
        val fromRate = requireNotNull(unitsPerUsd[money.currency]) { "No rate for ${money.currency.code}" }
        val toRate = requireNotNull(unitsPerUsd[to]) { "No rate for ${to.code}" }
        val usd = money.major / fromRate
        return Money((usd * toRate * to.minorUnitsPerMajor).roundToLong(), to)
    }

    companion object {
        val DEFAULT_RATES: Map<Currency, Double> = mapOf(
            Currency.USD to 1.0,
            Currency.EUR to 0.92,
            Currency.GBP to 0.79,
            Currency.INR to 83.5,
            Currency.JPY to 150.0,
            Currency.AUD to 1.52,
            Currency.CAD to 1.36,
            Currency.CHF to 0.88,
            Currency.SGD to 1.34,
            Currency.AED to 3.6725,
            Currency.THB to 36.0,
            Currency.IDR to 15_800.0,
        )
    }
}

/** Pure, stateless expense maths. Kept free of I/O so it can be unit tested exhaustively. */
class ExpenseCalculator(private val converter: CurrencyConverter) {

    fun total(expenses: List<Expense>, currency: Currency): Money =
        expenses.fold(Money.zero(currency)) { acc, expense -> acc + converter.convert(expense.amount, currency) }

    fun summarize(expenses: List<Expense>, currency: Currency): ExpenseSummary {
        val total = total(expenses, currency)
        val byCategory = expenses
            .groupBy { it.category }
            .map { (category, items) ->
                val categoryTotal = total(items, currency)
                val fraction = if (total.minor == 0L) 0.0 else categoryTotal.minor.toDouble() / total.minor
                CategoryTotal(category, categoryTotal, fraction)
            }
            .sortedByDescending { it.total.minor }
        return ExpenseSummary(total, byCategory, expenses.size)
    }

    fun budget(budget: Money, expenses: List<Expense>): BudgetSummary =
        BudgetSummary(budget = budget, spent = total(expenses, budget.currency))

    /**
     * Splits every expense equally between its participants (or all [travelers] when none are listed),
     * then computes each traveler's balance and the transfers that settle the trip.
     *
     * Amounts are split in minor units, so the shares always add up exactly to the expense. When a total
     * doesn't divide evenly, each leftover unit goes to the participant who has received the fewest leftover
     * units so far in this trip (ties go to the earlier participant). Over many expenses the extra cents are
     * spread across travellers instead of always landing on the first one in the list.
     */
    fun split(expenses: List<Expense>, travelers: List<String>, currency: Currency): SplitResult {
        val people = (travelers + expenses.map { it.paidBy } + expenses.flatMap { it.splitBetween }).distinct()
        val paid = people.associateWith { 0L }.toMutableMap()
        val owed = people.associateWith { 0L }.toMutableMap()
        val leftoverUnits = people.associateWith { 0L }.toMutableMap()

        for (expense in expenses) {
            val amount = converter.convert(expense.amount, currency).minor
            val participants = expense.splitBetween.ifEmpty { travelers }.ifEmpty { listOf(expense.paidBy) }
            paid[expense.paidBy] = paid.getValue(expense.paidBy) + amount
            fairShares(amount, participants, leftoverUnits).forEachIndexed { index, share ->
                val person = participants[index]
                owed[person] = owed.getValue(person) + share
            }
        }

        val balances = people.map { person ->
            TravelerBalance(person, Money(paid.getValue(person), currency), Money(owed.getValue(person), currency))
        }
        val total = Money(paid.values.sum(), currency)
        return SplitResult(total, balances, settle(balances, currency))
    }

    /** Divides [amount] into [count] shares that differ by at most one minor unit and sum to [amount]. */
    fun shares(amount: Long, count: Int): List<Long> {
        require(count > 0) { "count must be positive" }
        val base = amount / count
        val remainder = amount % count
        return List(count) { index -> if (index < remainder) base + 1 else base }
    }

    /**
     * Like [shares], but the leftover units go to the [participants] with the fewest entries in
     * [leftoverUnits], which is updated. Negative amounts (refunds) are split the same way, sign flipped.
     */
    private fun fairShares(amount: Long, participants: List<String>, leftoverUnits: MutableMap<String, Long>): List<Long> {
        val count = participants.size
        val sign = if (amount < 0) -1L else 1L
        val absolute = amount * sign
        val base = absolute / count
        val remainder = (absolute % count).toInt()
        val getsExtra = participants.indices
            .sortedWith(compareBy<Int> { leftoverUnits.getValue(participants[it]) }.thenBy { it })
            .take(remainder)
            .toSet()
        getsExtra.forEach { index -> leftoverUnits[participants[index]] = leftoverUnits.getValue(participants[index]) + 1 }
        return List(count) { index -> sign * (if (index in getsExtra) base + 1 else base) }
    }

    /**
     * Greedy settlement: repeatedly match the largest debtor with the largest creditor. This produces at
     * most (n - 1) transfers, which is what people expect from a "who owes whom" screen.
     */
    private fun settle(balances: List<TravelerBalance>, currency: Currency): List<Settlement> {
        val debtors = balances.filter { it.net.minor < 0 }
            .map { it.traveler to -it.net.minor }.sortedByDescending { it.second }.toMutableList()
        val creditors = balances.filter { it.net.minor > 0 }
            .map { it.traveler to it.net.minor }.sortedByDescending { it.second }.toMutableList()
        val settlements = mutableListOf<Settlement>()
        while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
            val (debtor, owes) = debtors.first()
            val (creditor, isOwed) = creditors.first()
            val amount = min(owes, isOwed)
            settlements += Settlement(debtor, creditor, Money(amount, currency))
            debtors[0] = debtor to owes - amount
            creditors[0] = creditor to isOwed - amount
            if (debtors[0].second == 0L) debtors.removeAt(0)
            if (creditors[0].second == 0L) creditors.removeAt(0)
            debtors.sortByDescending { it.second }
            creditors.sortByDescending { it.second }
        }
        return settlements
    }
}
