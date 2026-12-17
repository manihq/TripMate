package com.manihq.tripmate.android.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.touchlab.kermit.Logger
import com.manihq.tripmate.domain.usecase.TripReminderSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Schedules trip reminders again when Android has dropped or invalidated the alarms while the app wasn't
 * running: after a reboot, after the app is updated, and after the time zone or clock changes (reminders
 * are stored as absolute instants, computed in the local zone).
 *
 * Receiving the broadcast starts the process, so TripMateApplication has already initialised Koin. The
 * work runs under goAsync() so the process is kept alive until the alarms are set.
 */
class RescheduleRemindersReceiver : BroadcastReceiver(), KoinComponent {

    private val sync: TripReminderSync by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                // A broadcast receiver has about 10 seconds; reading two small tables takes far less.
                withTimeoutOrNull(TIMEOUT_MS) { sync.syncNow() }
                    ?: Logger.withTag("Reminders").w { "Rescheduling after ${intent.action} timed out" }
            } catch (e: Exception) {
                Logger.withTag("Reminders").e(e) { "Rescheduling after ${intent.action} failed" }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TIMEOUT_MS = 8_000L

        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}
