package com.mirabelle.server.db

import com.mirabelle.server.config.ServerConfig
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.db.tables.*
import java.io.File
import java.sql.Connection
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.sqlite.SQLiteConfig

object DatabaseFactory {
    private var runtimeConfig: DatabaseRuntimeConfig? = null

    fun init(dbPath: String = ServerConfig.value("MIRABELLE_DB_PATH", "./mirabelle.db")) {
        val config = DatabaseRuntimeConfig.load(dbPath)
        ensureDatabasePathWritable(config)
        Database.connect(
            url = config.jdbcUrl,
            driver = "org.sqlite.JDBC",
            setupConnection = { connection -> applySqliteSettings(connection, config) },
        )
        transaction {
            SchemaUtils.createMissingTablesAndColumns(
                com.mirabelle.server.images.ImageSearchMonths,
                com.mirabelle.server.images.ImageSearchRequests,
                com.mirabelle.server.video.VideoImportJobs,
                ImagesTable,
                AuthSessionsTable,
                AuthLoginStatesTable,
                UserSettingsTable,
                RecipesTable,
                IngredientsTable,
                IngredientAliasesTable,
                RecipeIngredientsTable,
                StepsTable,
                StepImagesTable,
                WinesTable,
                DrinksTable,
                CocktailsTable,
                CocktailIngredientsTable,
                CocktailStepsTable,
                ShoppingStateTable,
                CookingSessionsTable,
                DinnersTable,
                DinnerCoursesTable,
                DinnerCourseWinesTable,
                DinnerCourseDrinksTable,
                DinnerFreeItemsTable,
                RecipeMeasurementTokensTable,
            )
        }
        RecipeImportSettingsDao().ensureDefaultMeasurementTokens()
        runtimeConfig = config
    }

    fun readinessCheck(): DatabaseReadinessCheck {
        val config =
            runtimeConfig
                ?: return DatabaseReadinessCheck(
                    ok = false,
                    detail = "Database has not been initialized",
                )
        return runCatching {
                ensureDatabasePathWritable(config)
                transaction { ImagesTable.selectAll().limit(1).toList() }
                DatabaseReadinessCheck(
                    ok = true,
                    detail =
                        "SQLite ready at ${config.displayPath}; wal=${config.walEnabled}; busyTimeoutMs=${config.busyTimeoutMs}",
                )
            }
            .getOrElse { error ->
                DatabaseReadinessCheck(
                    ok = false,
                    detail = error.message ?: "Database readiness check failed",
                )
            }
    }

    private fun applySqliteSettings(connection: Connection, config: DatabaseRuntimeConfig) {
        val sqliteConfig =
            SQLiteConfig().apply {
                enforceForeignKeys(true)
                setBusyTimeout(config.busyTimeoutMs)
                if (config.walEnabled) {
                    setJournalMode(SQLiteConfig.JournalMode.WAL)
                    setSynchronous(SQLiteConfig.SynchronousMode.NORMAL)
                }
            }
        sqliteConfig.apply(connection)
    }

    private fun ensureDatabasePathWritable(config: DatabaseRuntimeConfig) {
        val dbFile = config.dbFile ?: return
        val parent = dbFile.parentFile ?: File(".").absoluteFile
        require(parent.exists() || parent.mkdirs()) {
            "Could not create database directory: ${parent.path}"
        }
        require(parent.isDirectory) { "Database parent is not a directory: ${parent.path}" }
        val probe = File.createTempFile(".mirabelle-db-write-", ".tmp", parent)
        require(probe.delete()) { "Could not delete database write probe: ${probe.path}" }
        require(!dbFile.exists() || dbFile.canWrite()) {
            "Database file is not writable: ${dbFile.path}"
        }
    }
}

data class DatabaseReadinessCheck(val ok: Boolean, val detail: String)

private data class DatabaseRuntimeConfig(
    val dbPath: String,
    val dbFile: File?,
    val walEnabled: Boolean,
    val busyTimeoutMs: Int,
) {
    val jdbcUrl: String = "jdbc:sqlite:$dbPath"
    val displayPath: String = dbFile?.path ?: dbPath

    companion object {
        fun load(dbPath: String): DatabaseRuntimeConfig {
            val busyTimeoutMs =
                ServerConfig.value("MIRABELLE_SQLITE_BUSY_TIMEOUT_MS", "5000")
                    .toIntOrNull()
                    ?.coerceAtLeast(0) ?: 5_000
            val walEnabled =
                ServerConfig.value("MIRABELLE_SQLITE_WAL", "true").toBooleanStrictOrNull() ?: true
            return DatabaseRuntimeConfig(
                dbPath = dbPath,
                dbFile = dbPath.toDatabaseFile(),
                walEnabled = walEnabled,
                busyTimeoutMs = busyTimeoutMs,
            )
        }

        private fun String.toDatabaseFile(): File? =
            takeUnless { it == ":memory:" || it.startsWith("file:") }?.let { File(it).absoluteFile }
    }
}
