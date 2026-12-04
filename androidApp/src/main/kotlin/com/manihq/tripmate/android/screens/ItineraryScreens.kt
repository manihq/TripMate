package com.manihq.tripmate.android.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Attractions
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalActivity
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.components.CollectEffects
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.FormTextField
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.PickerField
import com.manihq.tripmate.android.components.SingleDatePickerDialog
import com.manihq.tripmate.android.components.TimePickerDialog
import com.manihq.tripmate.android.util.Formatters
import com.manihq.tripmate.android.viewmodel.ActivityFormEffect
import com.manihq.tripmate.android.viewmodel.ActivityFormEvent
import com.manihq.tripmate.android.viewmodel.ActivityFormState
import com.manihq.tripmate.android.viewmodel.AddItineraryViewModel
import com.manihq.tripmate.android.viewmodel.ItineraryEvent
import com.manihq.tripmate.android.viewmodel.ItineraryViewModel
import com.manihq.tripmate.core.ValidationError.Field
import com.manihq.tripmate.domain.model.ActivityCategory
import com.manihq.tripmate.domain.model.ItineraryItem
import kotlinx.datetime.LocalDate
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

fun ActivityCategory.icon(): ImageVector = when (this) {
    ActivityCategory.SIGHTSEEING -> Icons.Outlined.Attractions
    ActivityCategory.FOOD -> Icons.Outlined.Restaurant
    ActivityCategory.TRANSPORT -> Icons.Outlined.DirectionsBus
    ActivityCategory.LODGING -> Icons.Outlined.Hotel
    ActivityCategory.ACTIVITY -> Icons.Outlined.LocalActivity
    ActivityCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ActivityCategory.OTHER -> Icons.Outlined.Star
}

// region Itinerary

@Composable
fun ItineraryScreen(
    tripId: String,
    initialDate: LocalDate?,
    onBack: () -> Unit,
    onAddActivity: (LocalDate?) -> Unit,
    onEditActivity: (String) -> Unit,
    viewModel: ItineraryViewModel = koinViewModel(key = "itinerary-$tripId") { parametersOf(tripId, initialDate) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(ItineraryEvent.MessageShown) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Itinerary") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddActivity(state.selectedDay?.date) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add activity") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading -> LoadingState()
                state.error != null -> ErrorState(state.error.orEmpty())
                else -> {
                    if (state.days.isNotEmpty()) {
                        ScrollableTabRow(selectedTabIndex = state.selectedDayIndex, edgePadding = 16.dp) {
                            state.days.forEachIndexed { index, day ->
                                Tab(
                                    selected = index == state.selectedDayIndex,
                                    onClick = { viewModel.onEvent(ItineraryEvent.DaySelected(index)) },
                                    text = {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Day ${day.dayNumber}", style = MaterialTheme.typography.labelLarge)
                                            Text(Formatters.shortDate(day.date), style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    val day = state.selectedDay
                    if (day == null || day.items.isEmpty()) {
                        EmptyState(
                            icon = Icons.Outlined.Schedule,
                            title = "A free day",
                            message = "Nothing planned for ${day?.let { Formatters.weekday(it.date) } ?: "this day"} yet.",
                            actionLabel = "Add activity",
                            onAction = { onAddActivity(day?.date) },
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp)) {
                            itemsIndexed(day.items, key = { _, item -> item.id }) { index, item ->
                                TimelineItem(
                                    item = item,
                                    isFirst = index == 0,
                                    isLast = index == day.items.lastIndex,
                                    onEdit = { onEditActivity(item.id) },
                                    onDelete = { viewModel.onEvent(ItineraryEvent.DeleteRequested(item)) },
                                    onMoveUp = if (index > 0) ({ viewModel.onEvent(ItineraryEvent.Move(index, index - 1)) }) else null,
                                    onMoveDown = if (index < day.items.lastIndex) ({ viewModel.onEvent(ItineraryEvent.Move(index, index + 1)) }) else null,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(ItineraryEvent.DeleteDismissed) },
            title = { Text("Delete “${item.title}”?") },
            confirmButton = { TextButton(onClick = { viewModel.onEvent(ItineraryEvent.DeleteConfirmed) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { viewModel.onEvent(ItineraryEvent.DeleteDismissed) }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TimelineItem(
    item: ItineraryItem,
    isFirst: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) {
                // Reordering is available to TalkBack users through custom actions.
                customActions = listOfNotNull(
                    onMoveUp?.let { action -> CustomAccessibilityAction("Move earlier") { action(); true } },
                    onMoveDown?.let { action -> CustomAccessibilityAction("Move later") { action(); true } },
                    CustomAccessibilityAction("Edit") { onEdit(); true },
                    CustomAccessibilityAction("Delete") { onDelete(); true },
                )
            },
    ) {
        Column(Modifier.width(56.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(2.dp).height(12.dp).background(if (isFirst) androidx.compose.ui.graphics.Color.Transparent else lineColor))
            Box(
                Modifier.size(36.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(item.category.icon(), contentDescription = item.category.label, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp)) }
            Box(Modifier.width(2.dp).weight(1f).background(if (isLast) androidx.compose.ui.graphics.Color.Transparent else lineColor))
        }
        Card(onClick = onEdit, modifier = Modifier.weight(1f).padding(bottom = 14.dp), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Formatters.timeRange(item.startTime, item.endTime)?.let {
                            Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                    }
                    Column {
                        IconButton(onClick = { onMoveUp?.invoke() }, enabled = onMoveUp != null, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move earlier")
                        }
                        IconButton(onClick = { onMoveDown?.invoke() }, enabled = onMoveDown != null, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move later")
                        }
                    }
                }
                if (item.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text(item.location, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, end = 12.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit ${item.title}") }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete ${item.title}") }
                }
            }
        }
    }
}

// endregion

// region Add / edit activity

@Composable
fun AddItineraryScreen(
    tripId: String,
    itemId: String?,
    presetDate: LocalDate?,
    onClose: () -> Unit,
    viewModel: AddItineraryViewModel = koinViewModel(key = "activity-$tripId-$itemId-$presetDate") { parametersOf(tripId, itemId, presetDate) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectEffects(viewModel.effects) { if (it == ActivityFormEffect.Saved) onClose() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(ActivityFormEvent.MessageShown) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (state.isEditing) "Edit activity" else "New activity") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close") } },
                actions = { TextButton(onClick = { viewModel.onEvent(ActivityFormEvent.Save) }, enabled = !state.isSaving) { Text("Save") } },
            )
        },
    ) { padding ->
        ActivityForm(state, viewModel::onEvent, Modifier.padding(padding))
    }
}

@Composable
private fun ActivityForm(state: ActivityFormState, onEvent: (ActivityFormEvent) -> Unit, modifier: Modifier = Modifier) {
    var picker by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FormTextField(state.title, { onEvent(ActivityFormEvent.TitleChanged(it)) }, "What are you doing?", error = state.errors[Field.TITLE])
        Text("Category", style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActivityCategory.entries.forEach { category ->
                FilterChip(
                    selected = state.category == category,
                    onClick = { onEvent(ActivityFormEvent.CategoryChanged(category)) },
                    label = { Text(category.label) },
                    leadingIcon = { Icon(category.icon(), contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }
        PickerField(
            value = state.date?.let(Formatters::weekday).orEmpty(),
            label = "Day",
            onClick = { picker = "date" },
            leadingIcon = Icons.Outlined.DateRange,
            error = state.errors[Field.DATE],
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PickerField(state.startTime?.let(Formatters::time).orEmpty(), "Start", { picker = "start" }, Modifier.weight(1f), leadingIcon = Icons.Outlined.Schedule)
            PickerField(
                state.endTime?.let(Formatters::time).orEmpty(), "End", { picker = "end" }, Modifier.weight(1f),
                error = state.errors[Field.TIME_RANGE], leadingIcon = Icons.Outlined.Schedule,
            )
        }
        FormTextField(state.location, { onEvent(ActivityFormEvent.LocationChanged(it)) }, "Location", leadingIcon = Icons.Outlined.Place)
        FormTextField(state.description, { onEvent(ActivityFormEvent.DescriptionChanged(it)) }, "Details", singleLine = false, minLines = 2, imeAction = ImeAction.Default)
        FormTextField(state.notes, { onEvent(ActivityFormEvent.NotesChanged(it)) }, "Notes / booking reference", singleLine = false, minLines = 2, imeAction = ImeAction.Default)
        Button(onClick = { onEvent(ActivityFormEvent.Save) }, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (state.isEditing) "Save changes" else "Add to itinerary")
        }
    }

    when (picker) {
        "date" -> SingleDatePickerDialog(
            initial = state.date,
            range = state.trip?.let { it.startDate..it.endDate },
            onDismiss = { picker = null },
            onConfirm = { onEvent(ActivityFormEvent.DateChanged(it)); picker = null },
        )
        "start" -> TimePickerDialog(
            initial = state.startTime, title = "Start time", onDismiss = { picker = null },
            onClear = { onEvent(ActivityFormEvent.StartTimeChanged(null)); picker = null },
            onConfirm = { onEvent(ActivityFormEvent.StartTimeChanged(it)); picker = null },
        )
        "end" -> TimePickerDialog(
            initial = state.endTime, title = "End time", onDismiss = { picker = null },
            onClear = { onEvent(ActivityFormEvent.EndTimeChanged(null)); picker = null },
            onConfirm = { onEvent(ActivityFormEvent.EndTimeChanged(it)); picker = null },
        )
    }
}

// endregion
