package com.manihq.tripmate.android

import android.app.Application
import com.manihq.tripmate.android.di.appModule
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.di.initKoin
import com.manihq.tripmate.domain.usecase.TripReminderSync
import kotlinx.coroutines.MainScope
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

class TripMateApplication : Application() {

    /** Lives as long as the process; used for app-wide work such as keeping reminders in sync. */
    private val applicationScope = MainScope()

    override fun onCreate() {
        super.onCreate()
        val koin = initKoin(
            // Values come from local.properties / environment via BuildConfig; blank means offline mode.
            config = ApiConfig(baseUrl = BuildConfig.API_BASE_URL, apiKey = BuildConfig.API_KEY, enableLogging = BuildConfig.DEBUG),
        ) {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@TripMateApplication)
            modules(appModule)
        }.koin
        koin.get<TripReminderSync>().start(applicationScope)
    }
}
