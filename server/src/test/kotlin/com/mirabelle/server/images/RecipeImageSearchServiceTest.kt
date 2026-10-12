package com.mirabelle.server.images

import com.mirabelle.server.db.dao.*
import com.mirabelle.server.db.tables.*
import com.mirabelle.server.importer.RecipeImporter
import com.mirabelle.shared.dto.*
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.time.*
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jsoup.Jsoup
import org.junit.Before

class RecipeImageSearchServiceTest {
    private lateinit var storage: ImageStorage
    private lateinit var recipes: RecipeDao
    private lateinit var images: ImageDao
    private val hit =
        ImageSearchHitDto(
            "Tart",
            "https://example.org/tart",
            "https://example.org/tart.png",
            "https://example.org/thumb.png",
        )
    private val input =
        RecipeMutationDto(
            name = "Tart",
            time = 25,
            servings = 4,
            ingredients = listOf(RecipeIngredientDto(name = "Lemon", qty = 2.0, unit = "")),
            steps = listOf(RecipeStepMutationDto("Bake")),
        )

    @Before
    fun setup() {
        Database.connect(
            "jdbc:sqlite:${createTempDirectory().resolve("test.db")}",
            "org.sqlite.JDBC",
        )
        transaction {
            SchemaUtils.create(
                ImagesTable,
                RecipesTable,
                IngredientsTable,
                IngredientAliasesTable,
                RecipeIngredientsTable,
                StepsTable,
                StepImagesTable,
                RecipeMeasurementTokensTable,
            )
        }
        storage = ImageStorage(root = createTempDirectory().toFile())
        recipes = RecipeDao(storage)
        images = ImageDao(storage)
    }

    private fun upload(): UploadedImagePart {
        val bytes =
            ByteArrayOutputStream()
                .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", it) }
                .toByteArray()
        return UploadedImagePart("fixture", "fixture.png", "image/png", bytes)
    }

    private fun service(download: suspend (String) -> UploadedImagePart = { upload() }) =
        RecipeImageSearchService(recipes, images, storage, download = download)

    @Test
    fun `applying only changes image and preserves current recipe edits`() = runBlocking {
        val recipe = recipes.insert(input)
        val service = service()
        val candidate = service.register(recipe.id, hit)
        recipes.update(recipe.id, input.copy(name = "Edited tart", time = 45))
        val result = service.apply(recipe.id, candidate.id)
        assertEquals("Edited tart", result.name)
        assertEquals(45, result.time)
        assertEquals(recipe.ingredients, result.ingredients)
        assertEquals(recipe.steps, result.steps)
        assertNotNull(result.image)
        assertEquals(hit.pageUrl, result.imageSourceUrl)
        assertEquals(result.image, service.apply(recipe.id, candidate.id).image)
        assertEquals(1, storage.rootDirectory.listFiles()!!.size)
    }

    @Test
    fun `competing cover is preserved and unused download is removed`() = runBlocking {
        val recipe = recipes.insert(input)
        val other = images.insert(upload())
        val service = service {
            recipes.attachMissingCover(
                recipe.id,
                other,
                "https://example.org/other",
                "https://example.org/other.png",
            )
            upload()
        }
        val candidate = service.register(recipe.id, hit)
        assertEquals(
            "image_already_present",
            assertFailsWith<ImageSearchFailure> { service.apply(recipe.id, candidate.id) }.code,
        )
        assertEquals(other, recipes.getById(recipe.id)!!.image)
        assertEquals(1, storage.rootDirectory.listFiles()!!.size)
        assertEquals(1L, transaction { ImagesTable.selectAll().count() })
    }

    @Test
    fun `invalid candidate owners deleted recipes and failed downloads leave no cover`() =
        runBlocking {
            val recipe = recipes.insert(input)
            val other = recipes.insert(input)
            val service = service { error("download failed") }
            val candidate = service.register(recipe.id, hit)
            assertEquals(
                "invalid_candidate",
                assertFailsWith<ImageSearchFailure> { service.apply(other.id, candidate.id) }.code,
            )
            assertFailsWith<IllegalStateException> { service.apply(recipe.id, candidate.id) }
            assertNull(recipes.getById(recipe.id)!!.image)
            recipes.delete(recipe.id)
            assertEquals(
                "recipe_deleted",
                assertFailsWith<ImageSearchFailure> { service.apply(recipe.id, candidate.id) }.code,
            )
            assertEquals(0, storage.rootDirectory.listFiles()!!.size)
        }

    @Test
    fun `suggestions expire without storing image bytes`() = runBlocking {
        var now = Instant.parse("2026-10-11T00:00:00Z")
        val clock =
            object : Clock() {
                override fun getZone() = ZoneOffset.UTC

                override fun withZone(zone: ZoneId) = this

                override fun instant() = now
            }
        val service =
            RecipeImageSearchService(
                recipes,
                images,
                storage,
                clock = clock,
                download = { upload() },
            )
        val candidate = service.register("import", hit)
        now = now.plusSeconds(1801)
        assertEquals(
            "candidate_expired",
            assertFailsWith<ImageSearchFailure> { service.preview(candidate.id) }.code,
        )
        assertEquals(0, storage.rootDirectory.listFiles()!!.size)
    }

    @Test
    fun `import returns source and removable preview without saving media`() {
        val service = service()
        val importer = RecipeImporter(RecipeImportSettingsDao(), service)
        val document =
            Jsoup.parse(
                """<script type="application/ld+json">{"@type":"Recipe","name":"Tart","recipeIngredient":["2 lemons"],"recipeInstructions":["Bake"],"image":{"url":"/tart.png"}}</script>""",
                "https://example.org/tart",
            )
        val recipe = importer.fromDocument(document)
        assertEquals("https://example.org/tart", recipe.sourceUrl)
        assertEquals("https://example.org/tart.png", recipe.imageOriginalUrl)
        assertNotNull(recipe.importedCover)
        assertNull(recipe.image)
        assertEquals(0, storage.rootDirectory.listFiles()!!.size)
        document
            .select("script")
            .first()!!
            .html(
                """{"@type":"Recipe","name":"Tart","recipeIngredient":["2 lemons"],"recipeInstructions":["Bake"]}"""
            )
        assertNull(importer.fromDocument(document).importedCover)
    }
}
