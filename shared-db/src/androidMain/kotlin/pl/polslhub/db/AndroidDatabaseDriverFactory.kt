package pl.polslhub.db

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

/**
 * Android [DatabaseDriverFactory] backed by [AndroidSqliteDriver].
 */
class AndroidDatabaseDriverFactory(
    private val context: Context,
    private val dbName: String = "polslhub.db",
) : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver =
        AndroidSqliteDriver(PolslHubDatabase.Schema, context, dbName)
}
