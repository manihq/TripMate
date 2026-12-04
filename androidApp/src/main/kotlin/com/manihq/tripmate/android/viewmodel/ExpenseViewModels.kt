package com.manihq.tripmate.android.viewmodel

import androidx.lifecycle.viewModelScope
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.ValidationError
import com.manihq.tripmate.domain.export.CsvExport
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.usecase.AddExpenseUseCase
import com.manihq.tripmate.domain.usecase.DeleteExpenseUseCase
import com.manihq.tripmate.domain.usecase.ExpenseOverview
import com.manihq.tripmate.domain.usecase.ExportExpensesCsvUseCase
import com.manihq.tripmate.domain.usecase.GetExpenseOverviewUseCase
import com.manihq.tripmate.domain.usecase.UpdateExpenseUseCase
import com.manihq.tripmate.domain.validation.ExpenseInput
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

// region Expenses overview

enum class ExpenseTab(val label: String) { HISTORY("History"), BREAKDOWN("Breakdown"), SPLIT("Split") }

data class ExpensesState(
    val overview: ContentState<ExpenseOverview> = ContentState.Loading,
    val tab: ExpenseTab = ExpenseTab.HISTORY,
    val pendingDelete: Expense? = null,
    val message: String? = null,
) : UiState

sealed interface ExpensesEvent : UiEvent {
    data class TabSelected(val tab: ExpenseTab) : ExpensesEvent
    data class DeleteRequested(val expense: Expense) : ExpensesEvent
    data object DeleteDismissed : ExpensesEvent
    data object DeleteConfirmed : ExpensesEvent
    data object MessageShown : ExpensesEvent
    data object Export : ExpensesEvent
}

sealed interface ExpensesEffect : UiEffect {
    data class ShareCsv(val export: CsvExport) : ExpensesEffect
}

class ExpensesViewModel(
    private val tripId: String,
    getOverview: GetExpenseOverviewUseCase,
    private val deleteExpense: DeleteExpenseUseCase,
    private val exportCsv: ExportExpensesCsvUseCase,
) : BaseViewModel<ExpensesState, ExpensesEvent, ExpensesEffect>(ExpensesState()) {

    init {
        viewModelScope.launch {
            getOverview(tripId)
                .catch { setState { copy(overview = ContentState.Error(it.toAppErrorMessage())) } }
                .collect { overview -> setState { copy(overview = ContentState.Success(overview)) } }
        }
    }

    override fun onEvent(event: ExpensesEvent) {
        when (event) {
            is ExpensesEvent.TabSelected -> setState { copy(tab = event.tab) }
            is ExpensesEvent.DeleteRequested -> setState { copy(pendingDelete = event.expense) }
            ExpensesEvent.DeleteDismissed -> setState { copy(pendingDelete = null) }
            ExpensesEvent.DeleteConfirmed -> {
                val expense = currentState.pendingDelete ?: return
                setState { copy(pendingDelete = null) }
                viewModelScope.launch {
                    when (val result = deleteExpense(expense.id)) {
                        is AppResult.Success -> setState { copy(message = "Deleted “${expense.title}”") }
                        is AppResult.Failure -> setState { copy(message = result.error.toMessage()) }
                    }
                }
            }
            ExpensesEvent.MessageShown -> setState { copy(message = null) }
            ExpensesEvent.Export -> viewModelScope.launch {
                when (val result = exportCsv(tripId)) {
                    is AppResult.Success -> sendEffect(ExpensesEffect.ShareCsv(result.data))
                    is AppResult.Failure -> setState { copy(message = result.error.toMessage()) }
                }
            }
        }
    }
}

// endregion

// region Add / edit expense

data class ExpenseFormState(
    val isEditing: Boolean = false,
    val trip: Trip? = null,
    val title: String = "",
    val amount: String = "",
    val currency: Currency = Currency.USD,
    val category: ExpenseCategory = ExpenseCategory.FOOD,
    val paidBy: String = "",
    val date: LocalDate? = null,
    val notes: String = "",
    val splitBetween: Set<String> = emptySet(),
    val errors: Map<ValidationError.Field, String> = emptyMap(),
    val isSaving: Boolean = false,
    val message: String? = null,
) : UiState {
    val people: List<String> get() = trip?.travelers.orEmpty()
}

sealed interface ExpenseFormEvent : UiEvent {
    data class TitleChanged(val value: String) : ExpenseFormEvent
    data class AmountChanged(val value: String) : ExpenseFormEvent
    data class CurrencyChanged(val value: Currency) : ExpenseFormEvent
    data class CategoryChanged(val value: ExpenseCategory) : ExpenseFormEvent
    data class PaidByChanged(val value: String) : ExpenseFormEvent
    data class DateChanged(val value: LocalDate) : ExpenseFormEvent
    data class NotesChanged(val value: String) : ExpenseFormEvent
    data class SplitToggled(val person: String) : ExpenseFormEvent
    data object Save : ExpenseFormEvent
    data object MessageShown : ExpenseFormEvent
}

sealed interface ExpenseFormEffect : UiEffect { data object Saved : ExpenseFormEffect }

class AddExpenseViewModel(
    private val tripId: String,
    private val expenseId: String?,
    private val getOverview: GetExpenseOverviewUseCase,
    private val addExpense: AddExpenseUseCase,
    private val updateExpense: UpdateExpenseUseCase,
) : BaseViewModel<ExpenseFormState, ExpenseFormEvent, ExpenseFormEffect>(ExpenseFormState(isEditing = expenseId != null)) {

    init {
        viewModelScope.launch {
            val overview = getOverview(tripId).firstOrNull()
            if (overview == null) {
                setState { copy(message = AppError.NotFound("trip", tripId).userMessage) }
                return@launch
            }
            val trip = overview.trip
            val existing = expenseId?.let { id -> overview.expenses.firstOrNull { it.id == id } }
            setState {
                if (existing != null) {
                    copy(
                        trip = trip, title = existing.title, amount = existing.amount.major.toString(), currency = existing.currency,
                        category = existing.category, paidBy = existing.paidBy, date = existing.date, notes = existing.notes,
                        splitBetween = existing.splitBetween.ifEmpty { trip.travelers }.toSet(),
                    )
                } else {
                    copy(
                        trip = trip, currency = trip.currency, paidBy = trip.travelers.firstOrNull().orEmpty(),
                        date = trip.startDate, splitBetween = trip.travelers.toSet(),
                        message = if (expenseId != null) AppError.NotFound("expense", expenseId).userMessage else null,
                    )
                }
            }
        }
    }

    override fun onEvent(event: ExpenseFormEvent) {
        when (event) {
            is ExpenseFormEvent.TitleChanged -> setState { copy(title = event.value, errors = errors - ValidationError.Field.TITLE) }
            is ExpenseFormEvent.AmountChanged -> setState {
                copy(amount = event.value.filter { it.isDigit() || it == '.' }.take(12), errors = errors - ValidationError.Field.AMOUNT)
            }
            is ExpenseFormEvent.CurrencyChanged -> setState { copy(currency = event.value) }
            is ExpenseFormEvent.CategoryChanged -> setState { copy(category = event.value) }
            is ExpenseFormEvent.PaidByChanged -> setState { copy(paidBy = event.value, errors = errors - ValidationError.Field.PAID_BY) }
            is ExpenseFormEvent.DateChanged -> setState { copy(date = event.value, errors = errors - ValidationError.Field.DATE) }
            is ExpenseFormEvent.NotesChanged -> setState { copy(notes = event.value) }
            is ExpenseFormEvent.SplitToggled -> setState {
                val updated = if (event.person in splitBetween) splitBetween - event.person else splitBetween + event.person
                // At least one person must share the cost.
                if (updated.isEmpty()) this else copy(splitBetween = updated, errors = errors - ValidationError.Field.SPLIT_BETWEEN)
            }
            ExpenseFormEvent.Save -> save()
            ExpenseFormEvent.MessageShown -> setState { copy(message = null) }
        }
    }

    private fun save() {
        if (currentState.isSaving) return
        val s = currentState
        val input = ExpenseInput(
            tripId = tripId,
            title = s.title,
            amountMajor = s.amount.toDoubleOrNull(),
            currencyCode = s.currency.code,
            categoryName = s.category.name,
            paidBy = s.paidBy,
            date = s.date,
            notes = s.notes,
            // Keep the trip's traveler order so splits are deterministic.
            splitBetween = s.people.filter { it in s.splitBetween },
        )
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            val result = if (expenseId == null) addExpense(input) else updateExpense(expenseId, input)
            when (result) {
                is AppResult.Success -> sendEffect(ExpenseFormEffect.Saved)
                is AppResult.Failure -> setState {
                    val error = result.error
                    if (error is AppError.Validation) copy(isSaving = false, errors = error.errors.byField())
                    else copy(isSaving = false, message = error.toMessage())
                }
            }
        }
    }
}

// endregion
