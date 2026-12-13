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
                WinesTable,
                DrinksTable,
                CocktailsTable,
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
            recipes.replaceCover(
                recipe.id,
                other,
                "https://example.org/other",
                "https://example.org/other.png",
                expectedImageId = null,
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
    fun `replacement is conditional preserves recipe edits and is retry safe`() = runBlocking {
        val recipe = recipes.insert(input)
        val service = service()
        val first = service.register(recipe.id, hit)
        val initial = service.apply(recipe.id, first.id)
        val oldId = requireNotNull(initial.image).id
        recipes.update(
            recipe.id,
            input.copy(
                name = "Updated title",
                image = ImageRefDto(imageId = oldId),
                imageOriginalUrl = hit.imageUrl,
                imageSourceUrl = hit.pageUrl,
            ),
        )
        val secondHit =
            hit.copy(
                imageUrl = "https://example.org/second.png",
                pageUrl = "https://example.org/second",
            )
        val second = service.register(recipe.id, secondHit)
        assertEquals(
            "image_already_present",
            assertFailsWith<ImageSearchFailure> { service.apply(recipe.id, second.id) }.code,
        )
        assertEquals(
            "cover_changed",
            assertFailsWith<ImageSearchFailure> { service.apply(recipe.id, second.id, "stale") }
                .code,
        )
        val replaced = service.apply(recipe.id, second.id, oldId)
        assertEquals("Updated title", replaced.name)
        assertEquals(initial.ingredients, replaced.ingredients)
        assertEquals(initial.steps, replaced.steps)
        assertNotEquals(oldId, replaced.image?.id)
        assertEquals(secondHit.pageUrl, replaced.imageSourceUrl)
        assertEquals(secondHit.imageUrl, replaced.imageOriginalUrl)
        assertEquals(replaced.image, service.apply(recipe.id, second.id, oldId).image)
        assertEquals(1L, transaction { ImagesTable.selectAll().count() })
        assertEquals(1, storage.rootDirectory.listFiles()!!.size)
        // Previously chosen candidates can be selected again while their handles remain valid.
        val restored = service.apply(recipe.id, first.id, replaced.image!!.id)
        assertEquals(hit.imageUrl, restored.imageOriginalUrl)
        assertEquals(1, storage.rootDirectory.listFiles()!!.size)
    }

    @Test
    fun `new suggestions are allowed for a covered recipe without changing its image`() =
        runBlocking {
            transaction { SchemaUtils.create(ImageSearchMonths, ImageSearchRequests) }
            val recipe = recipes.insert(input)
            val initialService = service()
            val initial =
                initialService.apply(recipe.id, initialService.register(recipe.id, hit).id)
            var providerCalls = 0
            val search =
                RecipeImageSearchService(
                    recipes,
                    images,
                    storage,
                    local =
                        BraveImageSearch(
                            apiKey = "test-key",
                            storageAllowed = true,
                            rowLocks = false,
                            fetch = { _, _ ->
                                providerCalls++
                                """{"results":[]}"""
                            },
                        ),
                )
            assertTrue(
                search
                    .search(recipe.id, ImageSearchRequestDto("new-search-123", "tart", "en"))
                    .candidates
                    .isEmpty()
            )
            assertEquals(1, providerCalls)
            assertEquals(initial.image, recipes.getById(recipe.id)!!.image)
        }

    @Test
    fun `failed replacement retains old cover and media`() = runBlocking {
        val recipe = recipes.insert(input)
        val initialService = service()
        val initial = initialService.apply(recipe.id, initialService.register(recipe.id, hit).id)
        val failing = service { error("download failed") }
        val next = failing.register(recipe.id, hit.copy(imageUrl = "https://example.org/next.png"))
        assertFailsWith<IllegalStateException> {
            failing.apply(recipe.id, next.id, initial.image!!.id)
        }
        assertEquals(initial.image, recipes.getById(recipe.id)!!.image)
        assertEquals(1, storage.rootDirectory.listFiles()!!.size)
    }

    @Test
    fun `concurrent replacement wins without leaking the losing download`() = runBlocking {
        val recipe = recipes.insert(input)
        val initialService = service()
        val initial = initialService.apply(recipe.id, initialService.register(recipe.id, hit).id)
        val oldId = initial.image!!.id
        val other = images.insert(upload())
        val competing = service {
            recipes.replaceCover(
                recipe.id,
                other,
                "https://example.org/winner",
                "https://example.org/winner.png",
                oldId,
            )
            upload()
        }
        val next =
            competing.register(recipe.id, hit.copy(imageUrl = "https://example.org/loser.png"))
        assertEquals(
            "cover_changed",
            assertFailsWith<ImageSearchFailure> { competing.apply(recipe.id, next.id, oldId) }.code,
        )
        assertEquals(other, recipes.getById(recipe.id)!!.image)
        assertEquals(2L, transaction { ImagesTable.selectAll().count() })
        assertEquals(2, storage.rootDirectory.listFiles()!!.size)
    }

    @Test
    fun `replacing a cover does not remove media referenced by another recipe or step`() =
        runBlocking {
            val recipe = recipes.insert(input)
            val service = service()
            val initial = service.apply(recipe.id, service.register(recipe.id, hit).id)
            val oldId = initial.image!!.id
            val other =
                recipes.insert(
                    input.copy(
                        image = ImageRefDto(imageId = oldId),
                        steps =
                            listOf(
                                RecipeStepMutationDto(
                                    "Keep this step photo",
                                    images = listOf(ImageRefDto(imageId = oldId)),
                                )
                            ),
                    )
                )
            val next =
                service.register(recipe.id, hit.copy(imageUrl = "https://example.org/next.png"))
            service.apply(recipe.id, next.id, oldId)
            assertEquals(oldId, recipes.getById(other.id)!!.image!!.id)
            assertEquals(oldId, recipes.getById(other.id)!!.steps.single().images.single().id)
            assertEquals(2, storage.rootDirectory.listFiles()!!.size)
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
