package com.manihq.tripmate.android.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.manihq.tripmate.android.screens.AddExpenseScreen
import com.manihq.tripmate.android.screens.AddItineraryScreen
import com.manihq.tripmate.android.screens.CreateTripScreen
import com.manihq.tripmate.android.screens.DestinationDetailsScreen
import com.manihq.tripmate.android.screens.DestinationsScreen
import com.manihq.tripmate.android.screens.ExpensesScreen
import com.manihq.tripmate.android.screens.HomeScreen
import com.manihq.tripmate.android.screens.ItineraryScreen
import com.manihq.tripmate.android.screens.OnboardingScreen
import com.manihq.tripmate.android.screens.ProfileScreen
import com.manihq.tripmate.android.screens.SavedPlacesScreen
import com.manihq.tripmate.android.screens.SettingsScreen
import com.manihq.tripmate.android.screens.SplashScreen
import com.manihq.tripmate.android.screens.TripDetailsScreen
import com.manihq.tripmate.android.screens.TripsScreen
import kotlinx.datetime.LocalDate

@Composable
fun TripMateNavHost(navController: NavHostController = rememberNavController(), debugScreen: String? = null) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { currentDestination.isTopLevel(it) }

    // Debug screenshot launches open one screen once Home is showing (see DebugLaunchOptions).
    var debugRouteApplied by rememberSaveable { mutableStateOf(debugScreen == null) }
    LaunchedEffect(currentDestination, debugRouteApplied) {
        if (!debugRouteApplied && currentDestination?.hasRoute(HomeRoute::class) == true) {
            debugRouteApplied = true
            val route = debugScreen?.let(DebugLaunchOptions::routeFor)
            val tab = TopLevelDestination.entries.firstOrNull { it.route == route }
            when {
                route == null || route == HomeRoute -> Unit
                tab != null -> navController.navigateToTab(tab)
                else -> navController.navigate(route)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(visible = showBottomBar, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination.isTopLevel(destination)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(destination) },
                            icon = { Icon(if (selected) destination.selectedIcon else destination.unselectedIcon, contentDescription = null) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = SplashRoute,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 } },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 12 } },
        ) {
            composable<SplashRoute> {
                SplashScreen(
                    demoName = if (debugScreen != null) DebugLaunchOptions.DEMO_NAME else null,
                    onOnboarding = { navController.navigate(OnboardingRoute) { popUpTo(SplashRoute) { inclusive = true } } },
                    onHome = { navController.navigate(HomeRoute) { popUpTo(SplashRoute) { inclusive = true } } },
                )
            }
            composable<OnboardingRoute> {
                OnboardingScreen(onFinished = { navController.navigate(HomeRoute) { popUpTo(OnboardingRoute) { inclusive = true } } })
            }

            composable<HomeRoute> {
                HomeScreen(
                    onTripClick = { navController.navigate(TripDetailsRoute(it)) },
                    onDestinationClick = { navController.navigate(DestinationDetailsRoute(it)) },
                    onCreateTrip = { navController.navigate(TripFormRoute()) },
                    onSearch = { query -> navController.navigate(ExploreRoute(query)) { launchSingleTop = true } },
                    onSeeAllTrips = { navController.navigateToTab(TopLevelDestination.TRIPS) },
                    onSeeAllDestinations = { navController.navigateToTab(TopLevelDestination.EXPLORE) },
                    onSaved = { navController.navigateToTab(TopLevelDestination.SAVED) },
                )
            }
            composable<TripsRoute> {
                TripsScreen(
                    onTripClick = { navController.navigate(TripDetailsRoute(it)) },
                    onCreateTrip = { navController.navigate(TripFormRoute()) },
                )
            }
            composable<ExploreRoute> { entry ->
                DestinationsScreen(
                    initialQuery = entry.toRoute<ExploreRoute>().query,
                    onDestinationClick = { navController.navigate(DestinationDetailsRoute(it)) },
                )
            }
            composable<SavedRoute> {
                SavedPlacesScreen(
                    onDestinationClick = { navController.navigate(DestinationDetailsRoute(it)) },
                    onExplore = { navController.navigateToTab(TopLevelDestination.EXPLORE) },
                )
            }
            composable<ProfileRoute> {
                ProfileScreen(onSettings = { navController.navigate(SettingsRoute) })
            }

            composable<TripDetailsRoute> { entry ->
                val route = entry.toRoute<TripDetailsRoute>()
                TripDetailsScreen(
                    tripId = route.tripId,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(TripFormRoute(tripId = route.tripId)) },
                    onItinerary = { date -> navController.navigate(ItineraryRoute(route.tripId, date?.toString())) },
                    onExpenses = { navController.navigate(ExpensesRoute(route.tripId)) },
                    onAddExpense = { navController.navigate(ExpenseFormRoute(route.tripId)) },
                    onAddActivity = { navController.navigate(ActivityFormRoute(route.tripId)) },
                    onDestination = { navController.navigate(DestinationDetailsRoute(it)) },
                )
            }
            composable<TripFormRoute> { entry ->
                val route = entry.toRoute<TripFormRoute>()
                CreateTripScreen(
                    tripId = route.tripId,
                    destinationId = route.destinationId,
                    onClose = { navController.popBackStack() },
                    onSaved = { tripId, isNew ->
                        if (isNew) {
                            navController.navigate(TripDetailsRoute(tripId)) { popUpTo<TripFormRoute> { inclusive = true } }
                        } else {
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable<ItineraryRoute> { entry ->
                val route = entry.toRoute<ItineraryRoute>()
                ItineraryScreen(
                    tripId = route.tripId,
                    initialDate = route.date?.let(LocalDate::parse),
                    onBack = { navController.popBackStack() },
                    onAddActivity = { date -> navController.navigate(ActivityFormRoute(route.tripId, date = date?.toString())) },
                    onEditActivity = { itemId -> navController.navigate(ActivityFormRoute(route.tripId, itemId = itemId)) },
                )
            }
            composable<ActivityFormRoute> { entry ->
                val route = entry.toRoute<ActivityFormRoute>()
                AddItineraryScreen(
                    tripId = route.tripId,
                    itemId = route.itemId,
                    presetDate = route.date?.let(LocalDate::parse),
                    onClose = { navController.popBackStack() },
                )
            }
            composable<ExpensesRoute> { entry ->
                val route = entry.toRoute<ExpensesRoute>()
                ExpensesScreen(
                    tripId = route.tripId,
                    onBack = { navController.popBackStack() },
                    onAddExpense = { navController.navigate(ExpenseFormRoute(route.tripId)) },
                    onEditExpense = { navController.navigate(ExpenseFormRoute(route.tripId, it)) },
                )
            }
            composable<ExpenseFormRoute> { entry ->
                val route = entry.toRoute<ExpenseFormRoute>()
                AddExpenseScreen(tripId = route.tripId, expenseId = route.expenseId, onClose = { navController.popBackStack() })
            }
            composable<DestinationDetailsRoute> { entry ->
                val route = entry.toRoute<DestinationDetailsRoute>()
                DestinationDetailsScreen(
                    destinationId = route.destinationId,
                    onBack = { navController.popBackStack() },
                    onPlanTrip = { navController.navigate(TripFormRoute(destinationId = route.destinationId)) },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun NavDestination?.isTopLevel(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.route::class) } == true

/** Standard bottom-navigation behaviour: one copy of each tab, state saved and restored when switching. */
private fun NavHostController.navigateToTab(destination: TopLevelDestination) {
    navigate(destination.route) {
        // Home is the root once the splash/onboarding screens have been popped.
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
