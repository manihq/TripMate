package com.manihq.tripmate.android.navigation

import android.content.Intent
import com.manihq.tripmate.android.BuildConfig

/**
 * Debug-only deep links used by the screenshot workflow (.github/workflows/screenshots.yml):
 *
 *     adb shell am start -n com.manihq.tripmate/com.manihq.tripmate.android.MainActivity --es tripmate.screenshot trip
 *
 * The extra is ignored in release builds.
 */
object DebugLaunchOptions {
    const val EXTRA_SCREEN = "tripmate.screenshot"
    const val DEMO_NAME = "Alex"

    fun screenFrom(intent: Intent?): String? =
        if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_SCREEN)?.takeIf { it.isNotBlank() } else null

    /** Maps a screen name to a route; ids refer to the bundled seed data. */
    fun routeFor(screen: String): Any? = when (screen) {
        "home" -> HomeRoute
        "trips" -> TripsRoute
        "trip" -> TripDetailsRoute("seed-trip-kyoto")
        "itinerary" -> ItineraryRoute("seed-trip-kyoto")
        "expenses" -> ExpensesRoute("seed-trip-lisbon")
        "explore" -> ExploreRoute()
        "destination" -> DestinationDetailsRoute("santorini")
        "profile" -> ProfileRoute
        else -> null
    }
}
