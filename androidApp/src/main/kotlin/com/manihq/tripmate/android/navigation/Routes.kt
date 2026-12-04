package com.manihq.tripmate.android.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

/*
 * Type-safe Navigation Compose routes. Arguments are plain strings/ids; dates travel as ISO-8601 strings.
 */

@Serializable data object SplashRoute
@Serializable data object OnboardingRoute

@Serializable data object HomeRoute
@Serializable data object TripsRoute
@Serializable data class ExploreRoute(val query: String = "")
@Serializable data object SavedRoute
@Serializable data object ProfileRoute

@Serializable data class TripDetailsRoute(val tripId: String)
@Serializable data class TripFormRoute(val tripId: String? = null, val destinationId: String? = null)
@Serializable data class ItineraryRoute(val tripId: String, val date: String? = null)
@Serializable data class ActivityFormRoute(val tripId: String, val itemId: String? = null, val date: String? = null)
@Serializable data class ExpensesRoute(val tripId: String)
@Serializable data class ExpenseFormRoute(val tripId: String, val expenseId: String? = null)
@Serializable data class DestinationDetailsRoute(val destinationId: String)
@Serializable data object SettingsRoute

/** The five tabs of the bottom navigation bar. */
enum class TopLevelDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: Any,
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, HomeRoute),
    TRIPS("Trips", Icons.Filled.Luggage, Icons.Outlined.Luggage, TripsRoute),
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore, ExploreRoute()),
    SAVED("Saved", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, SavedRoute),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, ProfileRoute),
}
