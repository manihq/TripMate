package com.manihq.tripmate.android.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.components.DestinationCard
import com.manihq.tripmate.android.components.DestinationMap
import com.manihq.tripmate.android.platform.rememberApproximateLocationRequest
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.RatingPill
import com.manihq.tripmate.android.components.ScrimBrush
import com.manihq.tripmate.android.components.TravelImage
import com.manihq.tripmate.android.theme.Brand
import com.manihq.tripmate.android.viewmodel.ContentState
import com.manihq.tripmate.android.viewmodel.DestinationDetailsEvent
import com.manihq.tripmate.android.viewmodel.DestinationDetailsViewModel
import com.manihq.tripmate.android.viewmodel.DestinationsEvent
import com.manihq.tripmate.android.viewmodel.DestinationsViewModel
import com.manihq.tripmate.android.viewmodel.SavedPlacesEvent
import com.manihq.tripmate.android.viewmodel.SavedPlacesViewModel
import com.manihq.tripmate.domain.model.Destination
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

// region Explore

@Composable
fun DestinationsScreen(
    initialQuery: String,
    onDestinationClick: (String) -> Unit,
    viewModel: DestinationsViewModel = koinViewModel(key = "explore-$initialQuery") { parametersOf(initialQuery) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(DestinationsEvent.MessageShown) }
    val scope = rememberCoroutineScope()
    val locate = rememberApproximateLocationRequest { point -> viewModel.onEvent(DestinationsEvent.LocationResult(point)) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.onEvent(DestinationsEvent.Refresh) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.statusBarsPadding(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Text("Explore", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                        Text("Hand-picked places for your next trip", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = { viewModel.onEvent(DestinationsEvent.QueryChanged(it)) },
                            placeholder = { Text("City, country or vibe (beach, food…)") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onEvent(DestinationsEvent.QueryChanged("")) }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        FilterChip(
                            selected = state.distances != null,
                            onClick = {
                                if (state.distances != null) {
                                    viewModel.onEvent(DestinationsEvent.ClearNearMe)
                                } else {
                                    viewModel.onEvent(DestinationsEvent.LocatingStarted)
                                    scope.launch { locate() }
                                }
                            },
                            enabled = !state.isLocating,
                            label = { Text(if (state.isLocating) "Locating…" else "Near me") },
                            leadingIcon = { Icon(Icons.Outlined.NearMe, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
                when (val content = state.content) {
                    ContentState.Loading -> item(span = { GridItemSpan(maxLineSpan) }) { LoadingState(Modifier.height(240.dp)) }
                    is ContentState.Error -> item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorState(content.message, onRetry = { viewModel.onEvent(DestinationsEvent.Refresh) })
                    }
                    ContentState.Empty -> item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(Icons.Outlined.SearchOff, "No matches", "Try another city, country or a tag like “beach” or “food”.")
                    }
                    is ContentState.Success -> items(content.data, key = { it.id }) { destination ->
                        Column {
                            DestinationCard(
                                destination = destination,
                                onClick = { onDestinationClick(destination.id) },
                                onToggleSaved = { viewModel.onEvent(DestinationsEvent.ToggleSaved(destination)) },
                            )
                            state.distances?.get(destination.id)?.let { distance ->
                                Text("$distance away", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// endregion

// region Destination details

@Composable
fun DestinationDetailsScreen(
    destinationId: String,
    onBack: () -> Unit,
    onPlanTrip: () -> Unit,
    viewModel: DestinationDetailsViewModel = koinViewModel(key = "destination-$destinationId") { parametersOf(destinationId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(DestinationDetailsEvent.MessageShown) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        when (val content = state.content) {
            ContentState.Loading, ContentState.Empty -> LoadingState(Modifier.padding(padding))
            is ContentState.Error -> Column(Modifier.padding(padding)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                ErrorState(content.message)
            }
            is ContentState.Success -> DestinationDetailsContent(
                destination = content.data,
                onBack = onBack,
                onToggleSaved = { viewModel.onEvent(DestinationDetailsEvent.ToggleSaved) },
                onPlanTrip = onPlanTrip,
            )
        }
    }
}

@Composable
private fun DestinationDetailsContent(destination: Destination, onBack: () -> Unit, onToggleSaved: () -> Unit, onPlanTrip: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(360.dp)) {
                TravelImage(destination.imageUrl, contentDescription = "Photo of ${destination.name}", modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(ScrimBrush))
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.statusBarsPadding().padding(8.dp).background(Color.Black.copy(alpha = 0.3f), CircleShape),
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    RatingPill(destination.rating)
                    Spacer(Modifier.height(8.dp))
                    Text(destination.name, style = MaterialTheme.typography.displaySmall, color = Color.White, modifier = Modifier.semantics { heading() })
                    Text(destination.country, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f))
                }
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(destination.description, style = MaterialTheme.typography.bodyLarge)
                Card(shape = MaterialTheme.shapes.large) {
                    ListItem(
                        headlineContent = { Text("Best time to visit") },
                        supportingContent = { Text(destination.bestSeason.ifBlank { "All year" }) },
                        leadingContent = { Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = Brand.Sunset) },
                    )
                    ListItem(
                        headlineContent = { Text("Coordinates") },
                        supportingContent = { Text("%.4f, %.4f".format(destination.latitude, destination.longitude)) },
                        leadingContent = { Icon(Icons.Outlined.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    )
                }
                if (destination.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        destination.tags.forEach { tag -> AssistChip(onClick = {}, label = { Text(tag.replaceFirstChar { it.uppercase() }) }) }
                    }
                }
                DestinationMap(destination.name, destination.latitude, destination.longitude)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = onToggleSaved, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(if (destination.isSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = null, tint = if (destination.isSaved) Brand.Sunset else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(if (destination.isSaved) "Saved" else "Save")
            }
            Button(onClick = onPlanTrip, modifier = Modifier.weight(1.4f).height(52.dp)) {
                Icon(Icons.Outlined.FlightTakeoff, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Plan a trip")
            }
        }
    }
}

// endregion

// region Saved places

@Composable
fun SavedPlacesScreen(onDestinationClick: (String) -> Unit, onExplore: () -> Unit, viewModel: SavedPlacesViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(SavedPlacesEvent.MessageShown) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = { TopAppBar(title = { Text("Saved places") }) }) { padding ->
        when (val content = state.content) {
            ContentState.Loading -> LoadingState(Modifier.padding(padding))
            is ContentState.Error -> ErrorState(content.message, Modifier.padding(padding))
            ContentState.Empty -> EmptyState(
                icon = Icons.Outlined.FavoriteBorder,
                title = "Nothing saved yet",
                message = "Tap the heart on any destination to keep it here, even offline.",
                actionLabel = "Explore destinations",
                onAction = onExplore,
                modifier = Modifier.padding(padding),
            )
            is ContentState.Success -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(padding),
            ) {
                items(content.data, key = { it.place.id }) { saved ->
                    Card(onClick = { onDestinationClick(saved.destination.id) }, shape = MaterialTheme.shapes.large, modifier = Modifier.animateItem()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TravelImage(saved.destination.imageUrl, contentDescription = null, modifier = Modifier.size(96.dp).clip(MaterialTheme.shapes.large))
                            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                                Text(saved.place.name, style = MaterialTheme.typography.titleMedium)
                                Text(saved.place.location, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(saved.place.category.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.onEvent(SavedPlacesEvent.Remove(saved.destination.id, saved.place.name)) }) {
                                Icon(Icons.Filled.Favorite, contentDescription = "Remove ${saved.place.name} from saved", tint = Brand.Sunset)
                            }
                        }
                    }
                }
            }
        }
    }
}

// endregion
