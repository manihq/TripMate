package com.manihq.tripmate.domain.platform

import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus
import kotlinx.datetime.LocalDate
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Platform capabilities that shared business logic depends on. Shared code decides *what* should happen;
 * androidMain / the iOS app decide *how*, by implementing these interfaces (dependency injection rather than
 * expect/actual, so tests can use simple fakes).
 */

/** A local notification to show on [date] at [hour]:[minute] in the device's time zone. */
data class TripReminder(
    val id: String,
    val tripId: String,
    val title: String,
    val body: String,
    val date: LocalDate,
    val hour: Int,
    val minute: Int,
)

/** Schedules local notifications. Android: AlarmManager; iOS: UNUserNotificationCenter. */
interface TripReminderScheduler {
    /** Replaces every reminder previously scheduled by the app with [reminders]. */
    fun replaceAll(reminders: List<TripReminder>)
    fun cancelAll()
}

/** Decides which trips get a reminder: upcoming trips, the day before they start, at 9:00. */
object TripReminderPlanner {
    const val REMINDER_HOUR = 9
    const val ID_PREFIX = "trip-reminder-"

    fun plan(trips: List<Trip>, today: LocalDate): List<TripReminder> =
        trips
            .filter { it.status == TripStatus.UPCOMING }
            .mapNotNull { trip ->
                val reminderDate = LocalDate.fromEpochDays(trip.startDate.toEpochDays() - 1)
                // A trip starting tomorrow gets a reminder today only if it's still useful (handled by the
                // platform: past trigger times are skipped). Trips starting today are already "ongoing".
                if (reminderDate < today) return@mapNotNull null
                TripReminder(
                    id = ID_PREFIX + trip.id,
                    tripId = trip.id,
                    title = "${trip.title} starts tomorrow",
                    body = "${trip.destination} · ${trip.durationDays} ${if (trip.durationDays == 1) "day" else "days"}. Your itinerary is ready offline.",
                    date = reminderDate,
                    hour = REMINDER_HOUR,
                    minute = 0,
                )
            }
            .sortedBy { it.date }
}

/** A point on Earth, in degrees. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0) { "latitude out of range" }
        require(longitude in -180.0..180.0) { "longitude out of range" }
    }
}

data class NearbyDestination(val destination: Destination, val distanceKm: Double)

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0088

    /** Great-circle distance using the haversine formula. */
    fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = a.latitude.toRadians()
        val lat2 = b.latitude.toRadians()
        val dLat = (b.latitude - a.latitude).toRadians()
        val dLon = (b.longitude - a.longitude).toRadians()
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** "850 m", "12 km", "1,240 km" — identical on both platforms. */
    fun formatDistance(km: Double): String = when {
        km < 1 -> "${(km * 1000).toInt()} m"
        km < 10 -> "${(km * 10).toInt() / 10.0} km"
        else -> km.toLong().toString().reversed().chunked(3).joinToString(",").reversed() + " km"
    }

    private fun Double.toRadians(): Double = this * kotlin.math.PI / 180.0
}
