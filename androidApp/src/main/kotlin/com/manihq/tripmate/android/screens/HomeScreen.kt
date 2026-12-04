package com.manihq.tripmate.android.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.components.CollectEffects
import com.manihq.tripmate.android.components.DestinationCard
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.SectionHeader
import com.manihq.tripmate.android.components.TripCard
import com.manihq.tripmate.android.util.Formatters
import com.manihq.tripmate.android.viewmodel.ContentState
import com.manihq.tripmate.android.viewmodel.HomeEffect
import com.manihq.tripmate.android.viewmodel.HomeEvent
import com.manihq.tripmate.android.viewmodel.HomeState
import com.manihq.tripmate.android.viewmodel.HomeViewModel
import com.manihq.tripmate.domain.model.HomeOverview
import com.manihq.tripmate.domain.model.RecentActivity
import java.time.LocalTime
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    onTripClick: (String) -> Unit,
    onDestinationClick: (String) -> Unit,
    onCreateTrip: () -> Unit,
    onSearch: (String) -> Unit,
    onSeeAllTrips: () -> Unit,
    onSeeAllDestinations: () -> Unit,
    onSaved: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is HomeEffect.OpenExplore -> onSearch(effect.query)
        }
    }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(HomeEvent.MessageShown) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.onEvent(HomeEvent.Refresh) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when (val content = state.content) {
                ContentState.Loading -> LoadingState()
                is ContentState.Error -> ErrorState(content.message, onRetry = { viewModel.onEvent(HomeEvent.Refresh) })
                ContentState.Empty -> Unit
                is ContentState.Success -> HomeContent(
                    state = state,
                    overview = content.data,
                    onEvent = viewModel::onEvent,
                    onTripClick = onTripClick,
                    onDestinationClick = onDestinationClick,
                    onCreateTrip = onCreateTrip,
                    onSeeAllTrips = onSeeAllTrips,
                    onSeeAllDestinations = onSeeAllDestinations,
                    onSaved = onSaved,
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeState,
    overview: HomeOverview,
    onEvent: (HomeEvent) -> Unit,
    onTripClick: (String) -> Unit,
    onDestinationClick: (String) -> Unit,
    onCreateTrip: () -> Unit,
    onSeeAllTrips: () -> Unit,
    onSeeAllDestinations: () -> Unit,
    onSaved: () -> Unit,
) {
    val coverByDestination = remember(overview.popularDestinations) { overview.popularDestinations.associate { it.id to it.imageUrl } }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(greeting(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    overview.greetingName.ifBlank { "Traveler" },
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onEvent(HomeEvent.QueryChanged(it)) },
                    placeholder = { Text("Search destinations") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onEvent(HomeEvent.SearchSubmitted) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction(Icons.Outlined.Add, "New trip", onCreateTrip, Modifier.weight(1f))
                QuickAction(Icons.Outlined.Explore, "Explore", onSeeAllDestinations, Modifier.weight(1f))
                QuickAction(Icons.Outlined.FavoriteBorder, "Saved", onSaved, Modifier.weight(1f))
            }
        }
        overview.ongoingTrip?.let { trip ->
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    SectionHeader("Happening now")
                    TripCard(trip, onClick = { onTripClick(trip.id) }, imageUrl = trip.coverImage ?: coverByDestination[trip.destinationId])
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionHeader("Upcoming trips", action = "See all", onAction = onSeeAllTrips)
                if (overview.upcomingTrips.isEmpty()) {
                    EmptyState(
                        icon = Icons.Outlined.FlightTakeoff,
                        title = "No trips planned yet",
                        message = "Create a trip to start planning days, budgets and bookings.",
                        actionLabel = "Plan a trip",
                        onAction = onCreateTrip,
                    )
                }
            }
        }
        if (overview.upcomingTrips.isNotEmpty()) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(overview.upcomingTrips, key = { it.id }) { trip ->
                        TripCard(
                            trip,
                            onClick = { onTripClick(trip.id) },
                            imageUrl = trip.coverImage ?: coverByDestination[trip.destinationId],
                            modifier = Modifier.width(300.dp),
                        )
                    }
                }
            }
        }
        item {
            SectionHeader("Popular destinations", Modifier.padding(horizontal = 20.dp), action = "Explore", onAction = onSeeAllDestinations)
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(overview.popularDestinations, key = { it.id }) { destination ->
                    DestinationCard(
                        destination,
                        onClick = { onDestinationClick(destination.id) },
                        onToggleSaved = { onEvent(HomeEvent.ToggleSaved(destination)) },
                        modifier = Modifier.width(160.dp),
                    )
                }
            }
        }
        if (overview.recentActivity.isNotEmpty()) {
            item { SectionHeader("Recent activity", Modifier.padding(horizontal = 20.dp)) }
            items(overview.recentActivity, key = { "${it::class.simpleName}-${it.timestamp}-${it.tripId}" }) { activity ->
                ActivityRow(activity, onClick = { onTripClick(activity.tripId) })
            }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ActivityRow(activity: RecentActivity, onClick: () -> Unit) {
    val (icon, headline, supporting) = when (activity) {
        is RecentActivity.TripCreated -> Triple(Icons.Outlined.Luggage, "Planned ${activity.trip.title}", Formatters.tripDates(activity.trip))
        is RecentActivity.ExpenseAdded -> Triple(
            Icons.Outlined.ReceiptLong,
            "${activity.expense.title} · ${Formatters.money(activity.expense.amount)}",
            "${activity.tripTitle} · paid by ${activity.expense.paidBy}",
        )
    }
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.background) {
        ListItem(
            headlineContent = { Text(headline) },
            supportingContent = { Text(supporting) },
            leadingContent = {
                Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning,"
    in 12..16 -> "Good afternoon,"
    else -> "Good evening,"
}
