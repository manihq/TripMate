package com.manihq.tripmate.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.manihq.tripmate.data.local.DatabaseConstants
import com.manihq.tripmate.data.local.DatabaseDriverFactory
import com.manihq.tripmate.database.TripMateDatabase
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.core.module.Module
import org.koin.dsl.module

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver = NativeSqliteDriver(
        schema = TripMateDatabase.Schema,
        name = DatabaseConstants.FILE_NAME,
        onConfiguration = { config ->
            config.copy(extendedConfig = config.extendedConfig.copy(foreignKeyConstraints = true))
        },
    )
}

actual val platformModule: Module = module {
    single<DatabaseDriverFactory> { IosDatabaseDriverFactory() }
    single<HttpClientEngine> { Darwin.create() }
}
