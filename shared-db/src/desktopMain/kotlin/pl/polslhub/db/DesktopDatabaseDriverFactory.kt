package pl.polslhub.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Desktop JVM [DatabaseDriverFactory] storing the SQLite database under the user's AppData directory.
 */
class DesktopDatabaseDriverFactory(
    private val dbPath: Path = defaultDbPath(),
) : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        dbPath.parent?.let { Files.createDirectories(it) }
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbPath.toAbsolutePath()}")
        initializeOrMigrate(driver)
        return driver
    }

    companion object {
        fun defaultDbPath(): Path {
            val appData = System.getenv("LOCALAPPDATA")
                ?: System.getenv("APPDATA")
                ?: Paths.get(System.getProperty("user.home"), "AppData", "Local").toString()
            return Paths.get(appData, "PolslHub", "polslhub.db")
        }
    }
}

/**
 * In-memory SQLite [DatabaseDriverFactory] for unit tests.
 */
class InMemoryDatabaseDriverFactory : DatabaseDriverFactory {
    override fun createDriver(): SqlDriver {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        PolslHubDatabase.Schema.create(driver)
        return driver
    }
}

private fun initializeOrMigrate(driver: SqlDriver) {
    val currentVersion = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA user_version",
        mapper = { cursor ->
            val version = if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L
            QueryResult.Value(version)
        },
        parameters = 0,
    ).value

    val targetVersion = PolslHubDatabase.Schema.version
    when {
        currentVersion == 0L -> {
            PolslHubDatabase.Schema.create(driver)
            driver.execute(null, "PRAGMA user_version = $targetVersion", 0)
        }
        currentVersion < targetVersion -> {
            PolslHubDatabase.Schema.migrate(driver, currentVersion, targetVersion)
            driver.execute(null, "PRAGMA user_version = $targetVersion", 0)
        }
    }
}
