package com.manihq.tripmate.testing

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.cash.sqldelight.driver.native.wrapConnection
import co.touchlab.sqliter.DatabaseConfiguration
import com.manihq.tripmate.database.TripMateDatabase

// Tests run sequentially on one thread, so a plain counter is enough.
private var databaseCounter = 0

actual fun createTestDriver(): SqlDriver {
    val schema = TripMateDatabase.Schema
    return NativeSqliteDriver(
        DatabaseConfiguration(
            // Each test gets its own named in-memory database so tests never share state.
            name = "tripmate-test-${++databaseCounter}.db",
            inMemory = true,
            version = schema.version.toInt(),
            create = { connection -> wrapConnection(connection) { schema.create(it) } },
            upgrade = { connection, old, new -> wrapConnection(connection) { schema.migrate(it, old.toLong(), new.toLong()) } },
            extendedConfig = DatabaseConfiguration.Extended(foreignKeyConstraints = true),
        ),
    )
}
