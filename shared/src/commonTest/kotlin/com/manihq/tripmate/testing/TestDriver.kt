package com.manihq.tripmate.testing

import app.cash.sqldelight.db.SqlDriver

/** A fresh, empty, in-memory database with the current schema and foreign keys enabled. */
expect fun createTestDriver(): SqlDriver
