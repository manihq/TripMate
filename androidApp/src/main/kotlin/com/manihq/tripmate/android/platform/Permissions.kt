package com.manihq.tripmate.android.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.manihq.tripmate.domain.platform.GeoPoint
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * Returns a callback that asks for the notification permission (Android 13+) only when the user turns
 * reminders on, then reports whether notifications may be shown.
 */
@Composable
fun rememberNotificationPermissionRequest(onResult: (granted: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
    return {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            onResult(true)
        } else {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * Returns a callback that asks for approximate location (only when "Near me" is tapped), then delivers the
 * device's current position, or null if permission was denied or no fix is available.
 */
@Composable
fun rememberApproximateLocationRequest(onResult: (GeoPoint?) -> Unit): suspend () -> Unit {
    val context = LocalContext.current
    // Remembered so the permission callback reaches the request that is waiting for it across recompositions.
    val pending = remember { PendingPermission() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> pending.complete(granted) }
    return {
        val granted = hasCoarseLocation(context) || suspendCancellableCoroutine { continuation ->
            pending.callback = { result -> if (continuation.isActive) continuation.resume(result) }
            launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        onResult(if (granted) currentLocation(context) else null)
    }
}

private class PendingPermission {
    var callback: ((Boolean) -> Unit)? = null
    fun complete(granted: Boolean) {
        callback?.invoke(granted)
        callback = null
    }
}

private fun hasCoarseLocation(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** One-shot location from the platform LocationManager (no Google Play services dependency). */
@SuppressLint("MissingPermission") // Callers check ACCESS_COARSE_LOCATION first.
private suspend fun currentLocation(context: Context): GeoPoint? {
    if (!hasCoarseLocation(context)) return null
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
        .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
    val fresh: Location? = suspendCancellableCoroutine { continuation ->
        val signal = androidx.core.os.CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        LocationManagerCompat.getCurrentLocation(manager, provider, signal, Executors.newSingleThreadExecutor()) { location ->
            if (continuation.isActive) continuation.resume(location)
        }
    }
    val location = fresh ?: manager.getLastKnownLocation(provider) ?: return null
    return GeoPoint(location.latitude, location.longitude)
}
