package com.manihq.tripmate.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.manihq.tripmate.data.local.createDatabase
import com.manihq.tripmate.data.repository.ExpenseRepositoryImpl
import com.manihq.tripmate.data.repository.TripRepositoryImpl
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.testing.FakeTimeProvider
import com.manihq.tripmate.testing.SequentialIdGenerator
import com.manihq.tripmate.testing.TestDispatchers
import com.manihq.tripmate.testing.requireSuccess
import com.manihq.tripmate.testing.tripInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** File-backed database tests that only make sense on the JVM: app restarts and schema migrations. */
class PersistenceTest {

    private val dbFile: File = File.createTempFile("tripmate-test", ".db").also { it.delete() }

    @AfterTest
    fun cleanUp() {
        dbFile.delete()
    }

    private fun openDriver() =
        JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}", Properties().apply { put("foreign_keys", "true") })

    @Test
    fun dataIsRestoredAfterRestart() = runTest {
        val dispatchers = TestDispatchers(UnconfinedTestDispatcher(testScheduler))
        val time = FakeTimeProvider()

        // First "launch": create the schema and a trip, then close the connection like the OS killing the app.
        val firstDriver = openDriver()
        TripMateDatabase.Schema.create(firstDriver)
        val firstTrips = TripRepositoryImpl(createDatabase(firstDriver), time, dispatchers)
        val created = CreateTripUseCase(firstTrips, SequentialIdGenerator(), time)(tripInput(title = "Lisbon")).requireSuccess()
        firstDriver.close()

        // Second "launch": a brand-new driver on the same file sees the same data.
        val secondDriver = openDriver()
        val restored = TripRepositoryImpl(createDatabase(secondDriver), time, dispatchers).observeTrips().first()
        assertEquals(listOf(created), restored)
        secondDriver.close()
    }

    @Test
    fun migrationFromVersion1AddsSplitColumnAndKeepsExpenses() = runTest {
        val driver = openDriver()
        // Schema version 1, as shipped before expense splitting existed.
        listOf(
            """CREATE TABLE TripEntity (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '',
               destination TEXT NOT NULL, destination_id TEXT, start_date INTEGER NOT NULL, end_date INTEGER NOT NULL, cover_image TEXT,
               total_budget_minor INTEGER NOT NULL, currency TEXT NOT NULL, travelers TEXT NOT NULL DEFAULT '[]',
               created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)""",
            """CREATE TABLE ExpenseEntity (id TEXT NOT NULL PRIMARY KEY, trip_id TEXT NOT NULL REFERENCES TripEntity(id) ON DELETE CASCADE,
               title TEXT NOT NULL, amount_minor INTEGER NOT NULL, currency TEXT NOT NULL, category TEXT NOT NULL, paid_by TEXT NOT NULL,
               date INTEGER NOT NULL, notes TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL)""",
            "INSERT INTO TripEntity VALUES ('t1', 'Old trip', '', 'Rome', NULL, 20000, 20003, NULL, 100000, 'EUR', '[\"A\",\"B\"]', 1, 1)",
            "INSERT INTO ExpenseEntity VALUES ('e1', 't1', 'Pizza', 2400, 'EUR', 'FOOD', 'A', 20001, '', 2)",
        ).forEach { driver.execute(null, it, 0) }

        TripMateDatabase.Schema.migrate(driver, oldVersion = 1, newVersion = TripMateDatabase.Schema.version)

        val time = FakeTimeProvider()
        val expenses = ExpenseRepositoryImpl(createDatabase(driver), time, TestDispatchers(UnconfinedTestDispatcher(testScheduler)))
        val migrated = expenses.observeExpenses("t1").first().single()
        assertEquals("Pizza", migrated.title)
        assertEquals(emptyList(), migrated.splitBetween)
        assertEquals(2L, TripMateDatabase.Schema.version)
        driver.close()
    }
}
