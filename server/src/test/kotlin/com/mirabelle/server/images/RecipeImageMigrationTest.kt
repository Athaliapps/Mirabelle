package com.mirabelle.server.images

import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.db.tables.RecipesTable
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class RecipeImageMigrationTest {
    private object OldRecipes : Table("recipes") {
        val id = varchar("id", 36)
        val name = varchar("name", 255)
        val time = integer("time")
        val servings = integer("servings")
        val rating = integer("rating").nullable()
        val imageId = varchar("image_id", 36).references(ImagesTable.id).nullable()
        val winePairingNotes = text("wine_pairing_notes").default("")
        override val primaryKey = PrimaryKey(id)
    }

    @Test
    fun `existing recipes survive additive image metadata upgrade`() {
        val database =
            Database.connect(
                "jdbc:sqlite:${createTempDirectory().resolve("test.db")}",
                "org.sqlite.JDBC",
            )
        transaction(database) {
            SchemaUtils.create(ImagesTable, OldRecipes)
            OldRecipes.insert {
                it[id] = "recipe-1"
                it[name] = "Existing tart"
                it[time] = 30
                it[servings] = 4
            }
            SchemaUtils.createMissingTablesAndColumns(RecipesTable)
            val row = RecipesTable.selectAll().single()
            assertEquals("Existing tart", row[RecipesTable.name])
            assertEquals(30, row[RecipesTable.time])
            assertNull(row[RecipesTable.sourceUrl])
            assertNull(row[RecipesTable.imageSourceUrl])
            assertNull(row[RecipesTable.imageOriginalUrl])
        }
    }
}
