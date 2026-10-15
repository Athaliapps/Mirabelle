package com.mirabelle.server.archive

import com.mirabelle.server.db.dao.CocktailDao
import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.db.dao.ShoppingDao
import com.mirabelle.server.db.dao.WineDao
import com.mirabelle.server.db.tables.AuthLoginStatesTable
import com.mirabelle.server.db.tables.AuthSessionsTable
import com.mirabelle.server.db.tables.CocktailIngredientsTable
import com.mirabelle.server.db.tables.CocktailStepsTable
import com.mirabelle.server.db.tables.CocktailsTable
import com.mirabelle.server.db.tables.CookingSessionsTable
import com.mirabelle.server.db.tables.DinnerCourseDrinksTable
import com.mirabelle.server.db.tables.DinnerCourseWinesTable
import com.mirabelle.server.db.tables.DinnerCoursesTable
import com.mirabelle.server.db.tables.DinnerFreeItemsTable
import com.mirabelle.server.db.tables.DinnersTable
import com.mirabelle.server.db.tables.DrinksTable
import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.db.tables.IngredientAliasesTable
import com.mirabelle.server.db.tables.IngredientsTable
import com.mirabelle.server.db.tables.RecipeIngredientsTable
import com.mirabelle.server.db.tables.RecipeMeasurementTokensTable
import com.mirabelle.server.db.tables.RecipesTable
import com.mirabelle.server.db.tables.ShoppingStateTable
import com.mirabelle.server.db.tables.StepImagesTable
import com.mirabelle.server.db.tables.StepsTable
import com.mirabelle.server.db.tables.WinesTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.ArchiveCountsDto
import com.mirabelle.shared.dto.ArchiveManifestDto
import com.mirabelle.shared.dto.CocktailIngredientDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.CocktailStepDto
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.DinnerCourseMutationDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.DinnerFreeItemMutationDto
import com.mirabelle.shared.dto.DinnerMutationDto
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.ExtraItemDto
import com.mirabelle.shared.dto.ImageRefDto
import com.mirabelle.shared.dto.ImportModeDto
import com.mirabelle.shared.dto.OrganolepticDto
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipeStepMutationDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.WineArchiveDto
import com.mirabelle.shared.dto.WineArchiveItemDto
import com.mirabelle.shared.dto.WineMutationDto
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ArchiveServiceTest {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Test
    fun replaceRejectsMalformedArchiveBeforeClearingExistingData() {
        val fixture = archiveFixture()
        fixture.recipeDao.upsert(
            existingRecipeId,
            RecipeMutationDto(
                name = "Existing recipe",
                time = 15,
                servings = 2,
                ingredients = listOf(RecipeIngredientDto(name = "flour", qty = 100.0, unit = "g")),
                steps = listOf(RecipeStepMutationDto(text = "Mix.")),
            ),
        )

        val malformedArchive =
            zipArchive(
                "manifest.json" to json.encodeToString(emptyManifest()),
                "recipes/broken.jsonld" to "{",
            )

        assertFailsWith<IllegalArgumentException> {
            fixture.archiveService.importArchive(malformedArchive, ImportModeDto.Replace)
        }

        assertNotNull(fixture.recipeDao.getById(existingRecipeId))
    }

    @Test
    fun importRemapsUnsafeArchiveMediaIds() {
        val fixture = archiveFixture()
        val wineId = UUID.randomUUID().toString()
        val archive =
            zipArchive(
                "manifest.json" to
                    json.encodeToString(emptyManifest().copy(counts = ArchiveCountsDto(0, 1, 0))),
                "wines.json" to
                    json.encodeToString(
                        WineArchiveDto(
                            items =
                                listOf(
                                    WineArchiveItemDto(
                                        id = wineId,
                                        name = "Archive wine",
                                        producer = "Producer",
                                        region = "",
                                        country = "France",
                                        type = "red",
                                        vintage = "",
                                        color = "#7A1818",
                                        rating = null,
                                        organo = OrganolepticDto(0, 0, 0, 0, 0),
                                        nose = "",
                                        palate = "",
                                        pairings = "",
                                        notes = "",
                                        image = "media/wines/wine.webp",
                                        imageId = "../evil",
                                    )
                                )
                        )
                    ),
                "media/wines/wine.webp" to tinyPngBytes,
            )

        fixture.archiveService.importArchive(archive, ImportModeDto.Replace)

        val imported = fixture.wineDao.getById(wineId)
        val image = assertNotNull(imported?.image)
        assertNotEquals("../evil", image.id)
        assertTrue(runCatching { UUID.fromString(image.id) }.isSuccess)
        assertTrue(fixture.imageStorage.fileFor("${image.id}.webp").isFile)
    }

    @Test
    fun replaceRejectsMissingMediaBeforeClearingExistingData() {
        val fixture = archiveFixture()
        fixture.recipeDao.upsert(
            existingRecipeId,
            RecipeMutationDto(
                name = "Existing recipe",
                time = 15,
                servings = 2,
                ingredients = listOf(RecipeIngredientDto(name = "flour", qty = 100.0, unit = "g")),
                steps = listOf(RecipeStepMutationDto(text = "Mix.")),
            ),
        )
        val wineId = UUID.randomUUID().toString()
        val archive =
            zipArchive(
                "manifest.json" to
                    json.encodeToString(emptyManifest().copy(counts = ArchiveCountsDto(0, 1, 0))),
                "wines.json" to
                    json.encodeToString(
                        WineArchiveDto(
                            items =
                                listOf(
                                    WineArchiveItemDto(
                                        id = wineId,
                                        name = "Archive wine",
                                        producer = "Producer",
                                        region = "",
                                        country = "France",
                                        type = "red",
                                        vintage = "",
                                        color = "#7A1818",
                                        rating = null,
                                        organo = OrganolepticDto(0, 0, 0, 0, 0),
                                        nose = "",
                                        palate = "",
                                        pairings = "",
                                        notes = "",
                                        image = "media/wines/missing.webp",
                                        imageId = UUID.randomUUID().toString(),
                                    )
                                )
                        )
                    ),
            )

        assertFailsWith<IllegalArgumentException> {
            fixture.archiveService.importArchive(archive, ImportModeDto.Replace)
        }

        assertNotNull(fixture.recipeDao.getById(existingRecipeId))
        assertNull(fixture.wineDao.getById(wineId))
    }

    @Test
    fun exportRestoreRoundTripPreservesDomainDataMediaAndExcludesAuth() {
        val source = archiveFixture()
        val ids = seedRepresentativeData(source)

        val archive = source.archiveService.exportArchive()
        val target = archiveFixture()

        val summary = target.archiveService.importArchive(archive, ImportModeDto.Replace)

        assertEquals(1, summary.createdRecipes)
        assertEquals(1, summary.createdWines)
        assertEquals(1, summary.createdDrinks)
        assertEquals(1, summary.createdCocktails)
        assertEquals(1, summary.createdDinners)
        assertTrue(summary.restoredShoppingState)
        assertEquals(1, summary.importedCookingSessions)
        assertEquals(emptyList(), summary.skippedItems)

        val recipe = assertNotNull(target.recipeDao.getById(ids.recipeId))
        assertEquals("Restore drill pasta", recipe.name)
        assertEquals("https://example.org/pasta", recipe.sourceUrl)
        assertEquals("https://example.org/photo-page", recipe.imageSourceUrl)
        assertEquals("https://example.org/pasta.jpg", recipe.imageOriginalUrl)
        assertNotNull(recipe.image).also { assertStored(target, it.url) }
        assertEquals(1, recipe.steps.single().images.size)
        assertStored(target, recipe.steps.single().images.single().url)

        val wine = assertNotNull(target.wineDao.getById(ids.wineId))
        assertEquals("Restore red", wine.name)
        assertNotNull(wine.image).also { assertStored(target, it.url) }

        val drink = assertNotNull(target.drinkDao.getById(ids.drinkId))
        assertEquals("Restore amaro", drink.name)
        assertNotNull(drink.image).also { assertStored(target, it.url) }

        val cocktail = assertNotNull(target.cocktailDao.getById(ids.cocktailId))
        assertEquals("Restore spritz", cocktail.name)
        assertEquals("bitter", cocktail.ingredients.single().name)
        assertNotNull(cocktail.image).also { assertStored(target, it.url) }

        val dinner = assertNotNull(target.dinnerDao.getById(ids.dinnerId))
        val course = dinner.courses.single()
        assertEquals(ids.recipeId, course.recipe.id)
        assertEquals(ids.wineId, course.wines.single().id)
        assertEquals(ids.drinkId, course.drinks.single().id)
        assertEquals("sparkling water", dinner.freeItems.single().name)

        val shopping = target.shoppingDao.getState()
        assertEquals(listOf(SelectedRecipeDto(ids.recipeId, 4)), shopping.selectedRecipes)
        assertEquals(listOf(SelectedCocktailDto(ids.cocktailId)), shopping.selectedCocktails)
        assertEquals(listOf(SelectedWineDto(ids.wineId, 2)), shopping.selectedWines)
        assertEquals(ShoppingListModeDto.PerRecipe, shopping.mode)
        assertEquals(listOf(ExtraItemDto("napkins", checked = true)), shopping.extraItems)

        assertTrue(
            target.recipeImportSettingsDao.measurementTokens().any {
                it.token == "pinch" && !it.isDefault
            }
        )
        assertTrue(target.cookingSessionDao.getActive("dinner", ids.dinnerId) != null)
        assertTrue(aliasExists("pomodoro", ids.ingredientId))
        assertEquals(0L, authSessionCount())
        assertEquals(0L, authLoginStateCount())
    }

    private fun archiveFixture(): ArchiveFixture {
        val dbFile =
            createTempDirectory(prefix = "mirabelle-archive-test-db-").resolve("mirabelle.db")
        val imageRoot = createTempDirectory(prefix = "mirabelle-archive-test-images-").toFile()
        Database.connect(
            url = "jdbc:sqlite:${dbFile.toFile().absolutePath}",
            driver = "org.sqlite.JDBC",
        )
        transaction {
            SchemaUtils.createMissingTablesAndColumns(
                ImagesTable,
                AuthSessionsTable,
                AuthLoginStatesTable,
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
        val imageStorage = ImageStorage(root = imageRoot)
        val recipeDao = RecipeDao(imageStorage)
        val wineDao = WineDao(imageStorage)
        val drinkDao = DrinkDao(imageStorage)
        val cocktailDao = CocktailDao(imageStorage)
        val dinnerDao = DinnerDao(recipeDao, wineDao, drinkDao)
        val shoppingDao = ShoppingDao(recipeDao, wineDao, cocktailDao)
        val cookingSessionDao = CookingSessionDao(recipeDao, dinnerDao)
        val recipeImportSettingsDao = RecipeImportSettingsDao()
        val imageDao = ImageDao(imageStorage)
        val archiveService =
            ArchiveService(
                recipeDao = recipeDao,
                wineDao = wineDao,
                drinkDao = drinkDao,
                cocktailDao = cocktailDao,
                dinnerDao = dinnerDao,
                shoppingDao = shoppingDao,
                recipeImportSettingsDao = recipeImportSettingsDao,
                mediaStore = ArchiveMediaStore(imageDao, imageStorage),
            )
        return ArchiveFixture(
            archiveService = archiveService,
            imageDao = imageDao,
            recipeDao = recipeDao,
            wineDao = wineDao,
            drinkDao = drinkDao,
            cocktailDao = cocktailDao,
            dinnerDao = dinnerDao,
            shoppingDao = shoppingDao,
            cookingSessionDao = cookingSessionDao,
            recipeImportSettingsDao = recipeImportSettingsDao,
            imageStorage = imageStorage,
        )
    }

    private fun seedRepresentativeData(fixture: ArchiveFixture): SeededIds {
        val recipeImage = fixture.imageDao.insert(imageUpload("recipe-cover.png"))
        val stepImage = fixture.imageDao.insert(imageUpload("recipe-step.png"))
        val recipe =
            fixture.recipeDao.upsert(
                recipeId,
                RecipeMutationDto(
                    name = "Restore drill pasta",
                    sourceUrl = "https://example.org/pasta",
                    imageSourceUrl = "https://example.org/photo-page",
                    imageOriginalUrl = "https://example.org/pasta.jpg",
                    time = 30,
                    servings = 2,
                    rating = 5,
                    image = ImageRefDto(recipeImage.id),
                    winePairingNotes = "Bright red works.",
                    ingredients =
                        listOf(RecipeIngredientDto(name = "tomato", qty = 2.0, unit = "")),
                    steps =
                        listOf(
                            RecipeStepMutationDto(
                                text = "Simmer for 10 minutes.",
                                images = listOf(ImageRefDto(stepImage.id)),
                            )
                        ),
                ),
            )
        val ingredientId = assertNotNull(recipe.ingredients.single().ingredientId)
        insertIngredientAlias("pomodoro", ingredientId)

        val wineImage = fixture.imageDao.insert(imageUpload("wine.png"))
        fixture.wineDao.upsert(
            wineId,
            WineMutationDto(
                name = "Restore red",
                producer = "Cellar",
                region = "Loire",
                country = "France",
                type = "red",
                vintage = "2022",
                rating = 4,
                color = "#7A1818",
                organo = OrganolepticDto(3, 2, 3, 4, 3),
                nose = "Cherry",
                palate = "Fresh",
                pairings = "Pasta",
                notes = "Round-trip wine",
                image = ImageRefDto(wineImage.id),
            ),
        )

        val drinkImage = fixture.imageDao.insert(imageUpload("drink.png"))
        fixture.drinkDao.upsert(
            drinkId,
            DrinkMutationDto(
                name = "Restore amaro",
                producer = "Bitter House",
                category = "Amaro",
                origin = "Italy",
                abv = 28.0,
                rating = 4,
                pairings = "Dessert",
                notes = "Round-trip drink",
                image = ImageRefDto(drinkImage.id),
            ),
        )

        val cocktailImage = fixture.imageDao.insert(imageUpload("cocktail.png"))
        fixture.cocktailDao.upsert(
            cocktailId,
            CocktailMutationDto(
                name = "Restore spritz",
                description = "Bitter and bright",
                rating = 5,
                notes = "Round-trip cocktail",
                image = ImageRefDto(cocktailImage.id),
                ingredients = listOf(CocktailIngredientDto("bitter", 45.0, "ml")),
                steps = listOf(CocktailStepDto("Build over ice.")),
            ),
        )

        fixture.dinnerDao.upsert(
            dinnerId,
            DinnerMutationDto(
                name = "Restore dinner",
                servings = 4,
                notes = "Round-trip dinner",
                courses =
                    listOf(
                        DinnerCourseMutationDto(
                            recipeId = recipeId,
                            wineIds = listOf(wineId),
                            drinkIds = listOf(drinkId),
                        )
                    ),
                freeItems =
                    listOf(
                        DinnerFreeItemMutationDto("sparkling water", DinnerFreeItemKindDto.Drink)
                    ),
            ),
        )

        fixture.shoppingDao.saveState(
            ShoppingStateDto(
                selectedRecipes = listOf(SelectedRecipeDto(recipeId, 4)),
                selectedCocktails = listOf(SelectedCocktailDto(cocktailId)),
                selectedWines = listOf(SelectedWineDto(wineId, 2)),
                mode = ShoppingListModeDto.PerRecipe,
                checkedItems = setOf("wine|$wineId"),
                extraItems = listOf(ExtraItemDto("napkins", checked = true)),
            )
        )
        fixture.recipeImportSettingsDao.addMeasurementToken("pinch")
        fixture.cookingSessionDao.startOrResume(
            StartCookingSessionRequestDto(CookingSessionSourceDto.Dinner(dinnerId), servings = 4)
        )
        insertAuthRows()

        return SeededIds(
            recipeId = recipeId,
            wineId = wineId,
            drinkId = drinkId,
            cocktailId = cocktailId,
            dinnerId = dinnerId,
            ingredientId = ingredientId,
        )
    }

    private fun emptyManifest(): ArchiveManifestDto =
        ArchiveManifestDto(exportedAt = "2026-06-04T00:00:00Z", counts = ArchiveCountsDto(0, 0, 0))

    private fun zipArchive(vararg entries: Pair<String, Any>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                val bytes =
                    when (content) {
                        is ByteArray -> content
                        is String -> content.encodeToByteArray()
                        else -> error("Unsupported zip content: ${content::class.simpleName}")
                    }
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun imageUpload(fileName: String): UploadedImagePart =
        UploadedImagePart(
            uploadKey = fileName,
            fileName = fileName,
            contentType = "image/png",
            bytes = tinyPngBytes,
        )

    private fun assertStored(fixture: ArchiveFixture, url: String) {
        assertTrue(fixture.imageStorage.fileFor(url.substringAfterLast('/')).isFile)
    }

    private fun insertIngredientAlias(alias: String, ingredientId: String) {
        transaction {
            IngredientAliasesTable.insert {
                it[normalizedName] = alias
                it[IngredientAliasesTable.ingredientId] = ingredientId
            }
        }
    }

    private fun aliasExists(alias: String, ingredientId: String): Boolean = transaction {
        IngredientAliasesTable.selectAll()
            .where { IngredientAliasesTable.normalizedName eq alias }
            .any { it[IngredientAliasesTable.ingredientId] == ingredientId }
    }

    private fun insertAuthRows() {
        transaction {
            AuthSessionsTable.insert {
                it[id] = authSessionId
                it[tokenHash] = "a".repeat(64)
                it[kind] = "web"
                it[subject] = "user"
                it[email] = "user@example.com"
                it[issuedAt] = 1L
                it[expiresAt] = 2L
                it[revokedAt] = null
            }
            AuthLoginStatesTable.insert {
                it[state] = "restore-drill-state"
                it[kind] = "web"
                it[redirectUri] = "https://example.com/callback"
                it[returnTo] = "/"
                it[exchangeToken] = "exchange-token"
                it[createdAt] = 1L
                it[expiresAt] = 2L
                it[consumedAt] = null
            }
        }
    }

    private fun authSessionCount(): Long = transaction { AuthSessionsTable.selectAll().count() }

    private fun authLoginStateCount(): Long = transaction {
        AuthLoginStatesTable.selectAll().count()
    }

    private data class ArchiveFixture(
        val archiveService: ArchiveService,
        val imageDao: ImageDao,
        val recipeDao: RecipeDao,
        val wineDao: WineDao,
        val drinkDao: DrinkDao,
        val cocktailDao: CocktailDao,
        val dinnerDao: DinnerDao,
        val shoppingDao: ShoppingDao,
        val cookingSessionDao: CookingSessionDao,
        val recipeImportSettingsDao: RecipeImportSettingsDao,
        val imageStorage: ImageStorage,
    )

    private data class SeededIds(
        val recipeId: String,
        val wineId: String,
        val drinkId: String,
        val cocktailId: String,
        val dinnerId: String,
        val ingredientId: String,
    )

    private companion object {
        const val existingRecipeId = "11111111-1111-1111-1111-111111111111"
        const val recipeId = "22222222-2222-2222-2222-222222222222"
        const val wineId = "33333333-3333-3333-3333-333333333333"
        const val drinkId = "44444444-4444-4444-4444-444444444444"
        const val cocktailId = "55555555-5555-5555-5555-555555555555"
        const val dinnerId = "66666666-6666-6666-6666-666666666666"
        const val authSessionId = "77777777-7777-7777-7777-777777777777"
        val tinyPngBytes: ByteArray =
            Base64.getDecoder()
                .decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p9sAAAAASUVORK5CYII="
                )
    }
}
