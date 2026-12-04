package com.manihq.tripmate.android.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.LocalActivity
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.components.BudgetCard
import com.manihq.tripmate.android.components.CollectEffects
import com.manihq.tripmate.android.components.DropdownField
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.FormTextField
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.PickerField
import com.manihq.tripmate.android.components.SingleDatePickerDialog
import com.manihq.tripmate.android.components.StatTile
import com.manihq.tripmate.android.theme.CategoryColors
import com.manihq.tripmate.android.util.Formatters
import com.manihq.tripmate.android.viewmodel.AddExpenseViewModel
import com.manihq.tripmate.android.viewmodel.ContentState
import com.manihq.tripmate.android.viewmodel.ExpenseFormEffect
import com.manihq.tripmate.android.viewmodel.ExpenseFormEvent
import com.manihq.tripmate.android.viewmodel.ExpenseFormState
import com.manihq.tripmate.android.viewmodel.ExpenseTab
import com.manihq.tripmate.android.viewmodel.ExpensesEffect
import com.manihq.tripmate.android.platform.CsvShare
import com.manihq.tripmate.android.viewmodel.ExpensesEvent
import com.manihq.tripmate.android.viewmodel.ExpensesViewModel
import com.manihq.tripmate.core.ValidationError.Field
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.ExpenseSummary
import com.manihq.tripmate.domain.model.SplitResult
import com.manihq.tripmate.domain.usecase.ExpenseOverview
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

fun ExpenseCategory.icon(): ImageVector = when (this) {
    ExpenseCategory.ACCOMMODATION -> Icons.Outlined.Hotel
    ExpenseCategory.FOOD -> Icons.Outlined.Restaurant
    ExpenseCategory.TRANSPORT -> Icons.Outlined.DirectionsCar
    ExpenseCategory.ACTIVITIES -> Icons.Outlined.LocalActivity
    ExpenseCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ExpenseCategory.OTHER -> Icons.Outlined.MoreHoriz
}

private fun ExpenseCategory.color() = CategoryColors.palette[ordinal % CategoryColors.palette.size]

// region Expenses

@Composable
fun ExpensesScreen(
    tripId: String,
    onBack: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (String) -> Unit,
    viewModel: ExpensesViewModel = koinViewModel(key = "expenses-$tripId") { parametersOf(tripId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(ExpensesEvent.MessageShown) }
    val context = LocalContext.current
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is ExpensesEffect.ShareCsv -> CsvShare.share(context, effect.export)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Expenses") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = { viewModel.onEvent(ExpensesEvent.Export) }, enabled = state.overview is ContentState.Success) {
                        Icon(Icons.Outlined.IosShare, contentDescription = "Export expenses as CSV")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAddExpense, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text("Add expense") })
        },
    ) { padding ->
        when (val content = state.overview) {
            ContentState.Loading, ContentState.Empty -> LoadingState(Modifier.padding(padding))
            is ContentState.Error -> ErrorState(content.message, Modifier.padding(padding))
            is ContentState.Success -> ExpensesContent(
                overview = content.data,
                tab = state.tab,
                onTab = { viewModel.onEvent(ExpensesEvent.TabSelected(it)) },
                onEdit = onEditExpense,
                onDelete = { viewModel.onEvent(ExpensesEvent.DeleteRequested(it)) },
                onAdd = onAddExpense,
                modifier = Modifier.padding(padding),
            )
        }
    }

    state.pendingDelete?.let { expense ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(ExpensesEvent.DeleteDismissed) },
            title = { Text("Delete “${expense.title}”?") },
            text = { Text("${Formatters.money(expense.amount)} paid by ${expense.paidBy} will be removed from the totals.") },
            confirmButton = { TextButton(onClick = { viewModel.onEvent(ExpensesEvent.DeleteConfirmed) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { viewModel.onEvent(ExpensesEvent.DeleteDismissed) }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ExpensesContent(
    overview: ExpenseOverview,
    tab: ExpenseTab,
    onTab: (ExpenseTab) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (Expense) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BudgetCard(overview.budget)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Formatters.moneyCompact(overview.summary.total), "Total spent", Modifier.weight(1f))
                    StatTile("${overview.summary.expenseCount}", "Expenses", Modifier.weight(1f))
                    val perPerson = if (overview.trip.travelers.isEmpty()) overview.summary.total
                    else com.manihq.tripmate.domain.model.Money(overview.summary.total.minor / overview.trip.travelers.size, overview.trip.currency)
                    StatTile(Formatters.moneyCompact(perPerson), "Per person", Modifier.weight(1f))
                }
            }
        }
        item {
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                ExpenseTab.entries.forEach { entry -> Tab(selected = tab == entry, onClick = { onTab(entry) }, text = { Text(entry.label) }) }
            }
        }
        if (overview.expenses.isEmpty()) {
            item {
                EmptyState(Icons.Outlined.ReceiptLong, "No expenses yet", "Add your first expense to see totals, categories and who owes whom.", actionLabel = "Add expense", onAction = onAdd)
            }
        } else {
            when (tab) {
                ExpenseTab.HISTORY -> items(overview.expenses, key = { it.id }) { expense ->
                    ExpenseRow(expense, overview.trip.currency, onClick = { onEdit(expense.id) }, onDelete = { onDelete(expense) })
                }
                ExpenseTab.BREAKDOWN -> item { CategoryBreakdown(overview.summary) }
                ExpenseTab.SPLIT -> item { SplitSection(overview.split) }
            }
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, tripCurrency: Currency, onClick: () -> Unit, onDelete: () -> Unit) {
    val split = if (expense.splitBetween.isEmpty()) "everyone" else expense.splitBetween.joinToString()
    ListItem(
        headlineContent = { Text(expense.title) },
        supportingContent = { Text("${Formatters.shortDate(expense.date)} · ${expense.paidBy} paid · split with $split") },
        leadingContent = {
            Box(Modifier.size(40.dp).background(expense.category.color().copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(expense.category.icon(), contentDescription = expense.category.label, tint = expense.category.color())
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(Formatters.money(expense.amount), style = MaterialTheme.typography.titleSmall)
                    if (expense.currency != tripCurrency) Text(expense.currency.code, style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete ${expense.title}") }
            }
        },
        modifier = Modifier.clickable(onClickLabel = "Edit ${expense.title}", onClick = onClick).padding(horizontal = 4.dp),
    )
    HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun CategoryBreakdown(summary: ExpenseSummary) {
    val colors = summary.byCategory.map { it.category.color() }
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(180.dp).semantics {
                    contentDescription = summary.byCategory.joinToString { "${it.category.label} ${(it.fraction * 100).toInt()} percent" }
                },
            ) {
                val stroke = 28.dp.toPx()
                var start = -90f
                summary.byCategory.forEachIndexed { index, category ->
                    val sweep = (category.fraction * 360f).toFloat()
                    drawArc(
                        color = colors[index],
                        startAngle = start,
                        sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                        useCenter = false,
                        style = Stroke(width = stroke),
                        topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formatters.moneyCompact(summary.total), style = MaterialTheme.typography.titleLarge)
            }
        }
        summary.byCategory.forEachIndexed { index, category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(colors[index], CircleShape))
                Spacer(Modifier.width(12.dp))
                Text(category.category.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("${(category.fraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Text(Formatters.money(category.total), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun SplitSection(split: SplitResult) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Balances", style = MaterialTheme.typography.titleMedium)
        Card(shape = MaterialTheme.shapes.large) {
            split.balances.forEach { balance ->
                ListItem(
                    headlineContent = { Text(balance.traveler) },
                    supportingContent = { Text("Paid ${Formatters.money(balance.paid)} · share ${Formatters.money(balance.share)}") },
                    trailingContent = {
                        val net = balance.net
                        Text(
                            when {
                                net.minor > 0 -> "gets back ${Formatters.money(net)}"
                                net.minor < 0 -> "owes ${Formatters.money(com.manihq.tripmate.domain.model.Money(-net.minor, net.currency))}"
                                else -> "settled"
                            },
                            color = when {
                                net.minor > 0 -> MaterialTheme.colorScheme.primary
                                net.minor < 0 -> MaterialTheme.colorScheme.secondary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
            }
        }
        Text("Settle up", style = MaterialTheme.typography.titleMedium)
        if (split.settlements.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Everyone is even.")
            }
        } else {
            split.settlements.forEach { settlement ->
                Card(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(settlement.from, style = MaterialTheme.typography.titleSmall)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "pays", modifier = Modifier.padding(horizontal = 8.dp).size(18.dp))
                        Text(settlement.to, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(Formatters.money(settlement.amount), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

// endregion

// region Add / edit expense

@Composable
fun AddExpenseScreen(
    tripId: String,
    expenseId: String?,
    onClose: () -> Unit,
    viewModel: AddExpenseViewModel = koinViewModel(key = "expense-$tripId-$expenseId") { parametersOf(tripId, expenseId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectEffects(viewModel.effects) { if (it == ExpenseFormEffect.Saved) onClose() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(ExpenseFormEvent.MessageShown) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (state.isEditing) "Edit expense" else "New expense") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close") } },
                actions = { TextButton(onClick = { viewModel.onEvent(ExpenseFormEvent.Save) }, enabled = !state.isSaving && state.trip != null) { Text("Save") } },
            )
        },
    ) { padding ->
        if (state.trip == null) LoadingState(Modifier.padding(padding)) else ExpenseForm(state, viewModel::onEvent, Modifier.padding(padding))
    }
}

@Composable
private fun ExpenseForm(state: ExpenseFormState, onEvent: (ExpenseFormEvent) -> Unit, modifier: Modifier = Modifier) {
    var showDate by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            FormTextField(
                value = state.amount,
                onValueChange = { onEvent(ExpenseFormEvent.AmountChanged(it)) },
                label = "Amount",
                prefix = state.currency.symbol,
                keyboardType = KeyboardType.Decimal,
                error = state.errors[Field.AMOUNT],
                modifier = Modifier.weight(1f),
            )
            DropdownField("Currency", state.currency, Currency.entries, { it.code }, { onEvent(ExpenseFormEvent.CurrencyChanged(it)) }, Modifier.width(130.dp))
        }
        FormTextField(state.title, { onEvent(ExpenseFormEvent.TitleChanged(it)) }, "What was it for?", error = state.errors[Field.TITLE])
        Text("Category", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpenseCategory.entries.forEach { category ->
                FilterChip(
                    selected = state.category == category,
                    onClick = { onEvent(ExpenseFormEvent.CategoryChanged(category)) },
                    label = { Text(category.label) },
                    leadingIcon = { Icon(category.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }
        DropdownField(
            label = "Paid by",
            selected = state.paidBy,
            options = state.people,
            optionLabel = { it },
            onSelected = { onEvent(ExpenseFormEvent.PaidByChanged(it)) },
            error = state.errors[Field.PAID_BY],
            modifier = Modifier.fillMaxWidth(),
        )
        PickerField(
            value = state.date?.let(Formatters::date).orEmpty(),
            label = "Date",
            onClick = { showDate = true },
            leadingIcon = Icons.Outlined.DateRange,
            error = state.errors[Field.DATE],
        )
        Text("Split between", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.people.forEach { person ->
                FilterChip(selected = person in state.splitBetween, onClick = { onEvent(ExpenseFormEvent.SplitToggled(person)) }, label = { Text(person) })
            }
        }
        state.amount.toDoubleOrNull()?.takeIf { it > 0 && state.splitBetween.isNotEmpty() }?.let { amount ->
            val each = com.manihq.tripmate.domain.model.Money.ofMajor(amount / state.splitBetween.size, state.currency)
            Text("≈ ${Formatters.money(each)} each", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.errors[Field.SPLIT_BETWEEN]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        FormTextField(state.notes, { onEvent(ExpenseFormEvent.NotesChanged(it)) }, "Notes", singleLine = false, minLines = 2, imeAction = ImeAction.Default)
        Button(onClick = { onEvent(ExpenseFormEvent.Save) }, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (state.isEditing) "Save changes" else "Add expense")
        }
    }

    if (showDate) {
        SingleDatePickerDialog(
            initial = state.date,
            range = null,
            onDismiss = { showDate = false },
            onConfirm = { onEvent(ExpenseFormEvent.DateChanged(it)); showDate = false },
        )
    }
}

// endregion
