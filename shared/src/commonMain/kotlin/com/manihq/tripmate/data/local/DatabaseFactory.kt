package com.manihq.tripmate.data.local

import app.cash.sqldelight.db.SqlDriver
import com.manihq.tripmate.database.TripMateDatabase

/**
 * Creates the platform SQLite driver (Android: AndroidSqliteDriver, iOS: NativeSqliteDriver).
 * Implementations must enable foreign keys so ON DELETE CASCADE works.
 */
interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

object DatabaseConstants {
    const val FILE_NAME = "tripmate.db"
}

fun createDatabase(driver: SqlDriver): TripMateDatabase = TripMateDatabase(driver)
