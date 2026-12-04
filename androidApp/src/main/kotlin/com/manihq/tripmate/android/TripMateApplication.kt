package com.manihq.tripmate.android

import android.app.Application
import com.manihq.tripmate.android.di.appModule
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.di.initKoin
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

class TripMateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin(
            // Values come from local.properties / environment via BuildConfig; blank means offline mode.
            config = ApiConfig(baseUrl = BuildConfig.API_BASE_URL, apiKey = BuildConfig.API_KEY, enableLogging = BuildConfig.DEBUG),
        ) {
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.ERROR)
            androidContext(this@TripMateApplication)
            modules(appModule)
        }
    }
}
