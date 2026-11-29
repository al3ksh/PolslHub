package pl.polslhub.db

import app.cash.sqldelight.db.SqlDriver

/**
 * Platform-specific factory creating a SQLDelight [SqlDriver] for [PolslHubDatabase].
 */
interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

/**
 * Instantiates [PolslHubDatabase] from a [DatabaseDriverFactory].
 */
fun createPolslHubDatabase(driverFactory: DatabaseDriverFactory): PolslHubDatabase =
    PolslHubDatabase(driverFactory.createDriver())
