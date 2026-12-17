package com.manihq.tripmate.domain.model

import kotlinx.datetime.LocalDate

/** Planned budget versus actual spending, all in the trip currency. */
data class BudgetSummary(
    val budget: Money,
    val spent: Money,
) {
    val remaining: Money get() = budget - spent
    val isOverBudget: Boolean get() = spent > budget

    /** Share of the budget used, 0.0..∞ (above 1.0 when over budget). 0 when no budget was set. */
    val usageFraction: Double
        get() = if (budget.minor <= 0) 0.0 else spent.minor.toDouble() / budget.minor.toDouble()

    /** Whole-number percentage for labels, e.g. 73. */
    val usagePercent: Int get() = kotlin.math.round(usageFraction * 100).toInt()
}

/**
 * How fast a trip's budget is being spent, measured against the days that have passed.
 *
 * All amounts are in the trip currency. Before the trip starts no days have elapsed, so the average and
 * projection fall back to what was already spent (prepaid flights, hotels); after it ends every day counts.
 */
data class BudgetPace(
    val budget: Money,
    val spent: Money,
    /** Trip days that have started, 0..[totalDays]. Today counts as elapsed. */
    val daysElapsed: Int,
    val totalDays: Int,
    /** Spending per elapsed day. Zero before the trip starts. */
    val averagePerDay: Money,
    /** What can still be spent per remaining day without going over budget. Zero when none is left. */
    val dailyAllowance: Money,
    /** The trip total if spending continues at [averagePerDay] for every day of the trip. */
    val projectedTotal: Money,
) {
    val daysRemaining: Int get() = totalDays - daysElapsed

    /** True when no budget was set or the projection stays within it. */
    val isOnTrack: Boolean get() = budget.minor <= 0 || projectedTotal <= budget
}

data class CategoryTotal(val category: ExpenseCategory, val total: Money, val fraction: Double)

data class ExpenseSummary(
    val total: Money,
    val byCategory: List<CategoryTotal>,
    val expenseCount: Int,
)

/** What one traveler paid, what their share was, and the difference (positive = is owed money). */
data class TravelerBalance(val traveler: String, val paid: Money, val share: Money) {
    val net: Money get() = paid - share
}

/** "from pays to the amount" — the minimal set of transfers that settles the trip. */
data class Settlement(val from: String, val to: String, val amount: Money)

data class SplitResult(
    val total: Money,
    val balances: List<TravelerBalance>,
    val settlements: List<Settlement>,
)

data class ItineraryDay(val date: LocalDate, val dayNumber: Int, val items: List<ItineraryItem>)

/** Everything the trip details screen needs, assembled in shared code so both UIs stay thin. */
data class TripDetails(
    val trip: Trip,
    val destination: Destination?,
    val budget: BudgetSummary,
    val expenseSummary: ExpenseSummary,
    val itineraryPreview: List<ItineraryItem>,
    val itineraryCount: Int,
    val recentExpenses: List<Expense>,
)

sealed class RecentActivity {
    abstract val timestamp: Long
    abstract val tripId: String

    data class TripCreated(val trip: Trip) : RecentActivity() {
        override val timestamp: Long get() = trip.createdAt
        override val tripId: String get() = trip.id
    }

    data class ExpenseAdded(val expense: Expense, val tripTitle: String) : RecentActivity() {
        override val timestamp: Long get() = expense.createdAt
        override val tripId: String get() = expense.tripId
    }
}

data class HomeOverview(
    val greetingName: String,
    val upcomingTrips: List<Trip>,
    val ongoingTrip: Trip?,
    val popularDestinations: List<Destination>,
    val recentActivity: List<RecentActivity>,
)
