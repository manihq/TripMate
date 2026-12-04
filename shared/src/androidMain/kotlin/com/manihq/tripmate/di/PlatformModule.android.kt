package com.manihq.tripmate.di

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.manihq.tripmate.data.local.DatabaseConstants
import com.manihq.tripmate.data.local.DatabaseDriverFactory
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import com.manihq.tripmate.platform.AndroidTripReminderScheduler
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

class AndroidDatabaseDriverFactory(private val context: Context) : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver = AndroidSqliteDriver(
        schema = TripMateDatabase.Schema,
        context = context,
        name = DatabaseConstants.FILE_NAME,
        callback = object : AndroidSqliteDriver.Callback(TripMateDatabase.Schema) {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.setForeignKeyConstraintsEnabled(true)
            }
        },
    )
}

actual val platformModule: Module = module {
    single<DatabaseDriverFactory> { AndroidDatabaseDriverFactory(androidContext()) }
    single<HttpClientEngine> { OkHttp.create() }
    single<TripReminderScheduler> { AndroidTripReminderScheduler(androidContext()) }
}
