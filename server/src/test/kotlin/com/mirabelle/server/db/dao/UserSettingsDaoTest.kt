package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.UserSettingsTable
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class UserSettingsDaoTest {
    @Test
    fun storesLanguagePerUserSubject() {
        withUserSettingsTable {
            val dao = UserSettingsDao()

            dao.save(subject = "alice", language = "fr")
            dao.save(subject = "bob", language = "es")

            assertEquals("fr", dao.get("alice").language)
            assertEquals("es", dao.get("bob").language)
            assertEquals("en", dao.get("unknown").language)
        }
    }

    @Test
    fun normalizesRegionLanguageTags() {
        withUserSettingsTable {
            val dao = UserSettingsDao()

            dao.save(subject = "alice", language = "FR-fr")

            assertEquals("fr", dao.get("alice").language)
        }
    }

    @Test
    fun rejectsUnsupportedLanguages() {
        withUserSettingsTable {
            val dao = UserSettingsDao()

            assertFailsWith<IllegalArgumentException> {
                dao.save(subject = "alice", language = "de")
            }
        }
    }

    private fun withUserSettingsTable(block: () -> Unit) {
        val dbFile =
            createTempDirectory(prefix = "mirabelle-user-settings-test-db-").resolve("test.db")
        Database.connect(
            url = "jdbc:sqlite:${dbFile.toFile().absolutePath}",
            driver = "org.sqlite.JDBC",
        )
        transaction {
            SchemaUtils.create(UserSettingsTable)
            UserSettingsTable.deleteAll()
        }
        block()
    }
}
