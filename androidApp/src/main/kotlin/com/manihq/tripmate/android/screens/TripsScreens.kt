package com.manihq.tripmate.android.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.components.BudgetCard
import com.manihq.tripmate.android.components.CollectEffects
import com.manihq.tripmate.android.components.DateRangePickerDialog
import com.manihq.tripmate.android.components.DestinationMap
import com.manihq.tripmate.android.components.DropdownField
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.FormTextField
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.PickerField
import com.manihq.tripmate.android.components.ScrimBrush
import com.manihq.tripmate.android.components.SectionHeader
import com.manihq.tripmate.android.components.StatusBadge
import com.manihq.tripmate.android.components.TravelImage
import com.manihq.tripmate.android.components.TripCard
import com.manihq.tripmate.android.platform.rememberCoverImagePicker
import com.manihq.tripmate.android.util.Formatters
import com.manihq.tripmate.android.viewmodel.ContentState
import com.manihq.tripmate.android.viewmodel.CreateTripViewModel
import com.manihq.tripmate.android.viewmodel.TripDetailsEffect
import com.manihq.tripmate.android.viewmodel.TripDetailsEvent
import com.manihq.tripmate.android.viewmodel.TripDetailsViewModel
import com.manihq.tripmate.android.viewmodel.TripFilter
import com.manihq.tripmate.android.viewmodel.TripFormEffect
import com.manihq.tripmate.android.viewmodel.TripFormEvent
import com.manihq.tripmate.android.viewmodel.TripFormState
import com.manihq.tripmate.android.viewmodel.TripsEvent
import com.manihq.tripmate.android.viewmodel.TripsViewModel
import com.manihq.tripmate.core.ValidationError.Field
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.TripDetails
import kotlinx.datetime.LocalDate
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.background

// region Trips list

@Composable
fun TripsScreen(onTripClick: (String) -> Unit, onCreateTrip: () -> Unit, viewModel: TripsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { LargeTopAppBar(title = { Text("My trips") }, scrollBehavior = scrollBehavior) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreateTrip, icon = { Icon(Icons.Filled.Add, contentDescription = null) }, text = { Text("New trip") })
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                TripFilter.entries.forEachIndexed { index, filter ->
                    SegmentedButton(
                        selected = state.filter == filter,
                        onClick = { viewModel.onEvent(TripsEvent.FilterSelected(filter)) },
                        shape = SegmentedButtonDefaults.itemShape(index, TripFilter.entries.size),
                    ) { Text(filter.label) }
                }
            }
            when (val content = state.content) {
                ContentState.Loading -> LoadingState()
                is ContentState.Error -> ErrorState(content.message)
                ContentState.Empty -> EmptyState(
                    icon = if (state.filter == TripFilter.UPCOMING) Icons.Outlined.FlightTakeoff else Icons.Outlined.History,
                    title = if (state.filter == TripFilter.UPCOMING) "Nothing planned yet" else "No completed trips",
                    message = if (state.filter == TripFilter.UPCOMING) "Your next adventure starts with a name and some dates." else "Trips move here automatically once they end.",
                    actionLabel = if (state.filter == TripFilter.UPCOMING) "Plan a trip" else null,
                    onAction = if (state.filter == TripFilter.UPCOMING) onCreateTrip else null,
                )
                is ContentState.Success -> LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(content.data, key = { it.id }) { trip -> TripCard(trip, onClick = { onTripClick(trip.id) }, modifier = Modifier.animateItem()) }
                }
            }
        }
    }
}

// endregion

// region Create / edit trip

@Composable
fun CreateTripScreen(
    tripId: String?,
    destinationId: String?,
    onClose: () -> Unit,
    onSaved: (tripId: String, isNew: Boolean) -> Unit,
    viewModel: CreateTripViewModel = koinViewModel(key = "trip-form-$tripId-$destinationId") { parametersOf(tripId, destinationId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is TripFormEffect.Saved -> onSaved(effect.tripId, effect.isNew)
        }
    }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(TripFormEvent.MessageShown) }
    val pickImage = rememberCoverImagePicker { uri -> viewModel.onEvent(TripFormEvent.CoverImageChanged(uri)) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (state.isEditing) "Edit trip" else "New trip") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close") } },
                actions = {
                    TextButton(onClick = { viewModel.onEvent(TripFormEvent.Save) }, enabled = !state.isSaving && !state.isLoading) { Text("Save") }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
        } else {
            TripForm(state, viewModel::onEvent, onPickImage = pickImage, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun TripForm(state: TripFormState, onEvent: (TripFormEvent) -> Unit, onPickImage: () -> Unit, modifier: Modifier = Modifier) {
    var showDates by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(onClick = onPickImage, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().height(160.dp)) {
            Box(Modifier.fillMaxSize()) {
                TravelImage(state.coverImage, contentDescription = "Trip cover photo", modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(ScrimBrush))
                Row(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.coverImage == null) "Add a cover photo" else "Change cover photo", color = Color.White)
                }
            }
        }

        Box {
            FormTextField(
                value = state.destination,
                onValueChange = { onEvent(TripFormEvent.DestinationChanged(it)) },
                label = "Destination",
                placeholder = "City, country",
                leadingIcon = Icons.Outlined.Place,
                error = state.errors[Field.DESTINATION],
            )
            DropdownMenu(expanded = state.suggestions.isNotEmpty(), onDismissRequest = {}, properties = androidx.compose.ui.window.PopupProperties(focusable = false)) {
                state.suggestions.forEach { destination ->
                    DropdownMenuItem(
                        text = { Text("${destination.name}, ${destination.country}") },
                        leadingIcon = { Icon(Icons.Outlined.Map, contentDescription = null) },
                        onClick = { onEvent(TripFormEvent.DestinationPicked(destination)) },
                    )
                }
            }
        }
        FormTextField(
            value = state.title,
            onValueChange = { onEvent(TripFormEvent.TitleChanged(it)) },
            label = "Trip name",
            placeholder = "Summer in Lisbon",
            error = state.errors[Field.TITLE],
        )
        PickerField(
            value = if (state.startDate != null && state.endDate != null) Formatters.dateRange(state.startDate, state.endDate) else "",
            label = "Dates",
            onClick = { showDates = true },
            leadingIcon = Icons.Outlined.DateRange,
            error = state.errors[Field.DATE_RANGE] ?: state.errors[Field.START_DATE] ?: state.errors[Field.END_DATE],
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormTextField(
                value = state.budget,
                onValueChange = { onEvent(TripFormEvent.BudgetChanged(it)) },
                label = "Budget",
                leadingIcon = Icons.Outlined.Payments,
                keyboardType = KeyboardType.Decimal,
                error = state.errors[Field.BUDGET],
                modifier = Modifier.weight(1f),
            )
            DropdownField(
                label = "Currency",
                selected = state.currency,
                options = Currency.entries,
                optionLabel = { it.code },
                onSelected = { onEvent(TripFormEvent.CurrencyChanged(it)) },
                modifier = Modifier.width(130.dp),
            )
        }
        Text("Travelers", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.travelers.forEach { name ->
                InputChip(
                    selected = false,
                    onClick = { onEvent(TripFormEvent.RemoveTraveler(name)) },
                    label = { Text(name) },
                    trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = "Remove $name", modifier = Modifier.size(18.dp)) },
                )
            }
        }
        OutlinedTextField(
            value = state.travelerDraft,
            onValueChange = { onEvent(TripFormEvent.TravelerDraftChanged(it)) },
            label = { Text("Add a traveler") },
            singleLine = true,
            isError = state.errors[Field.TRAVELERS] != null,
            supportingText = state.errors[Field.TRAVELERS]?.let { { Text(it) } },
            trailingIcon = {
                IconButton(onClick = { onEvent(TripFormEvent.AddTraveler) }, enabled = state.travelerDraft.isNotBlank()) {
                    Icon(Icons.Filled.Add, contentDescription = "Add traveler")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onEvent(TripFormEvent.AddTraveler) }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        )
        FormTextField(
            value = state.description,
            onValueChange = { onEvent(TripFormEvent.DescriptionChanged(it)) },
            label = "Notes (optional)",
            singleLine = false,
            minLines = 3,
            imeAction = ImeAction.Default,
        )
        Button(
            onClick = { onEvent(TripFormEvent.Save) },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (state.isEditing) "Save changes" else "Create trip") }
    }

    if (showDates) {
        DateRangePickerDialog(
            start = state.startDate,
            end = state.endDate,
            onDismiss = { showDates = false },
            onConfirm = { start, end -> onEvent(TripFormEvent.DatesChanged(start, end)); showDates = false },
        )
    }
}

// endregion

// region Trip details

@Composable
fun TripDetailsScreen(
    tripId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onItinerary: (LocalDate?) -> Unit,
    onExpenses: () -> Unit,
    onAddExpense: () -> Unit,
    onAddActivity: () -> Unit,
    onDestination: (String) -> Unit,
    viewModel: TripDetailsViewModel = koinViewModel(key = "trip-details-$tripId") { parametersOf(tripId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectEffects(viewModel.effects) { if (it == TripDetailsEffect.Deleted) onBack() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(TripDetailsEvent.MessageShown) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        when (val content = state.content) {
            ContentState.Loading, ContentState.Empty -> LoadingState(Modifier.padding(padding))
            is ContentState.Error -> Column(Modifier.padding(padding)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                ErrorState(content.message)
            }
            is ContentState.Success -> TripDetailsContent(
                details = content.data,
                onBack = onBack,
                onEdit = onEdit,
                onDelete = { viewModel.onEvent(TripDetailsEvent.DeleteRequested) },
                onItinerary = onItinerary,
                onExpenses = onExpenses,
                onAddExpense = onAddExpense,
                onAddActivity = onAddActivity,
                onDestination = onDestination,
            )
        }
    }

    if (state.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(TripDetailsEvent.DeleteDismissed) },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text("Delete this trip?") },
            text = { Text("Its itinerary and expenses will be deleted too. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(TripDetailsEvent.DeleteConfirmed) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { viewModel.onEvent(TripDetailsEvent.DeleteDismissed) }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TripDetailsContent(
    details: TripDetails,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onItinerary: (LocalDate?) -> Unit,
    onExpenses: () -> Unit,
    onAddExpense: () -> Unit,
    onAddActivity: () -> Unit,
    onDestination: (String) -> Unit,
) {
    val trip = details.trip
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(300.dp)) {
                TravelImage(trip.coverImage ?: details.destination?.imageUrl, contentDescription = "Cover photo for ${trip.title}", modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(ScrimBrush))
                Row(Modifier.fillMaxWidth().padding(top = 36.dp, start = 8.dp, end = 8.dp)) {
                    HeroIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                    Spacer(Modifier.weight(1f))
                    HeroIconButton(Icons.Outlined.Edit, "Edit trip", onEdit)
                    HeroIconButton(Icons.Outlined.Delete, "Delete trip", onDelete)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    StatusBadge(trip.status)
                    Spacer(Modifier.height(8.dp))
                    Text(trip.title, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text(trip.destination, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f))
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(Icons.Outlined.DateRange, Formatters.tripDates(trip))
                InfoRow(Icons.Outlined.Place, details.destination?.let { "${it.name}, ${it.country} · best ${it.bestSeason}" } ?: trip.destination) {
                    details.destination?.let { destination -> onDestination(destination.id) }
                }
                if (trip.travelers.isNotEmpty()) InfoRow(Icons.Outlined.FlightTakeoff, trip.travelers.joinToString(" · "))
                if (trip.description.isNotBlank()) {
                    Text(trip.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                details.destination?.let { destination ->
                    DestinationMap(destination.name, destination.latitude, destination.longitude, Modifier.padding(top = 8.dp))
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader("Budget", action = "Expenses", onAction = onExpenses)
                BudgetCard(details.budget, onClick = onExpenses)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader("Itinerary", action = if (details.itineraryCount > 0) "See all ${details.itineraryCount}" else null, onAction = { onItinerary(null) })
                if (details.itineraryPreview.isEmpty()) {
                    EmptyState(Icons.Outlined.Schedule, "No activities yet", "Add sights, meals and transfers to build your days.", actionLabel = "Add activity", onAction = onAddActivity)
                } else {
                    Card(shape = MaterialTheme.shapes.large) {
                        details.itineraryPreview.forEach { item ->
                            ListItem(
                                headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = {
                                    Text(listOfNotNull(Formatters.weekday(item.date), Formatters.timeRange(item.startTime, item.endTime), item.location.ifBlank { null }).joinToString(" · "))
                                },
                                leadingContent = { Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = { onItinerary(null) }, modifier = Modifier.fillMaxWidth()) { Text("Open itinerary") }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader("Expenses", action = "Add", onAction = onAddExpense)
                if (details.recentExpenses.isEmpty()) {
                    EmptyState(Icons.Outlined.ReceiptLong, "No expenses yet", "Log what you spend to track the budget and split costs.", actionLabel = "Add expense", onAction = onAddExpense)
                } else {
                    Card(onClick = onExpenses, shape = MaterialTheme.shapes.large) {
                        details.recentExpenses.forEach { expense ->
                            ListItem(
                                headlineContent = { Text(expense.title) },
                                supportingContent = { Text("${expense.category.label} · ${expense.paidBy}") },
                                trailingContent = { Text(Formatters.money(expense.amount), style = MaterialTheme.typography.titleSmall) },
                            )
                        }
                        Text(
                            "Total ${Formatters.money(details.expenseSummary.total)} across ${details.expenseSummary.expenseCount} expenses",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.background(Color.Black.copy(alpha = 0.3f), androidx.compose.foundation.shape.CircleShape)) {
        Icon(icon, contentDescription = description, tint = Color.White)
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: (() -> Unit)? = null) {
    val rowModifier = if (onClick != null) Modifier.fillMaxWidth().padding(vertical = 2.dp) else Modifier.fillMaxWidth()
    Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        if (onClick != null) {
            TextButton(onClick = onClick, contentPadding = PaddingValues(0.dp)) { Text(text, style = MaterialTheme.typography.bodyLarge) }
        } else {
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

// endregion
