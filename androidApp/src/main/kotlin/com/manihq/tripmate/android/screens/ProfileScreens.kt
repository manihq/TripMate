package com.manihq.tripmate.android.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manihq.tripmate.android.BuildConfig
import com.manihq.tripmate.android.components.DropdownField
import com.manihq.tripmate.android.components.ErrorState
import com.manihq.tripmate.android.components.FormTextField
import com.manihq.tripmate.android.components.LoadingState
import com.manihq.tripmate.android.components.MessageEffect
import com.manihq.tripmate.android.components.StatTile
import com.manihq.tripmate.android.platform.rememberNotificationPermissionRequest
import com.manihq.tripmate.android.theme.Brand
import com.manihq.tripmate.android.viewmodel.ProfileViewModel
import com.manihq.tripmate.android.viewmodel.SettingsEvent
import com.manihq.tripmate.android.viewmodel.SettingsViewModel
import com.manihq.tripmate.core.AppInfo
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.ThemeMode
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProfileScreen(onSettings: () -> Unit, viewModel: ProfileViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                actions = { IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") } },
            )
        },
    ) { padding ->
        val profile = state.profile
        val stats = state.stats
        when {
            state.error != null -> ErrorState(state.error.orEmpty(), Modifier.padding(padding))
            profile == null || stats == null -> LoadingState(Modifier.padding(padding))
            else -> Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(72.dp).background(Brush.linearGradient(listOf(Brand.Ocean, Brand.Sunset)), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(profile.name.firstOrNull()?.uppercase() ?: "T", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    }
                    Spacer(Modifier.size(16.dp))
                    Column {
                        Text(profile.name.ifBlank { "Traveler" }, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                        Text("Home currency: ${profile.homeCurrency.code}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("${stats.totalTrips}", "Trips", Modifier.weight(1f))
                    StatTile("${stats.upcomingTrips}", "Upcoming", Modifier.weight(1f))
                    StatTile("${stats.completedTrips}", "Completed", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("${stats.countries}", "Destinations", Modifier.weight(1f))
                    StatTile("${stats.savedPlaces}", "Saved places", Modifier.weight(1f))
                }
                Card(onClick = onSettings, shape = MaterialTheme.shapes.large) {
                    ListItem(
                        headlineContent = { Text("Settings") },
                        supportingContent = { Text("Theme, currency and notifications") },
                        leadingContent = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                Card(shape = MaterialTheme.shapes.large) {
                    ListItem(
                        headlineContent = { Text("Works offline") },
                        supportingContent = { Text("Trips, itineraries, expenses and saved places are stored on this device.") },
                        leadingContent = { Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar) { viewModel.onEvent(SettingsEvent.MessageShown) }
    val requestNotifications = rememberNotificationPermissionRequest { granted ->
        viewModel.onEvent(if (granted) SettingsEvent.NotificationsToggled(true) else SettingsEvent.NotificationsDenied)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        val profile = state.profile
        if (profile == null) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SettingsSection("Profile", Icons.Outlined.Person) {
                FormTextField(state.nameDraft, { viewModel.onEvent(SettingsEvent.NameChanged(it)) }, "Your name", imeAction = ImeAction.Done)
                TextButton(onClick = { viewModel.onEvent(SettingsEvent.SaveName) }, enabled = state.nameDraft.isNotBlank() && state.nameDraft.trim() != profile.name) {
                    Text("Save name")
                }
            }
            SettingsSection("Appearance", Icons.Outlined.DarkMode) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = profile.themeMode == mode,
                            onClick = { viewModel.onEvent(SettingsEvent.ThemeSelected(mode)) },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    }
                }
            }
            SettingsSection("Currency", Icons.Outlined.Payments) {
                DropdownField(
                    label = "Default currency for new trips",
                    selected = profile.homeCurrency,
                    options = Currency.entries,
                    optionLabel = { "${it.code} · ${it.displayName}" },
                    onSelected = { viewModel.onEvent(SettingsEvent.CurrencySelected(it)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SettingsSection("Notifications", Icons.Outlined.Notifications) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Trip reminders", style = MaterialTheme.typography.bodyLarge)
                        Text("A reminder the day before each trip starts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = profile.notificationsEnabled,
                        onCheckedChange = { enabled -> if (enabled) requestNotifications() else viewModel.onEvent(SettingsEvent.NotificationsToggled(false)) },
                    )
                }
            }
            SettingsSection("About", Icons.Outlined.Info) {
                Text("${AppInfo.NAME} ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                Text(AppInfo.TAGLINE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        content()
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}
