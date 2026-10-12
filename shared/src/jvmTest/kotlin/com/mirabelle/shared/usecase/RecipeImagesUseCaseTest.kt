package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageRepository
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class RecipeImagesUseCaseTest {
    @Test
    fun `other app languages use supported English search fallback`() = runBlocking {
        val languages = mutableListOf<String>()
        val queries = mutableListOf<String>()
        val repository =
            object : RecipeImageRepository {
                override suspend fun status() = ImageSearchStatusDto()

                override suspend fun search(
                    recipeId: String,
                    input: ImageSearchRequestDto,
                ): RecipeImageSuggestionsDto {
                    languages += input.language
                    queries += input.query
                    return RecipeImageSuggestionsDto(emptyList())
                }

                override suspend fun apply(
                    recipeId: String,
                    candidateId: String,
                    expectedImageId: String?,
                ): RecipeDto = error("not used")
            }
        val useCase = RecipeImagesUseCase(repository)
        for (language in listOf("fr", "en", "es")) useCase.search(
            "recipe",
            ImageSearchRequestDto("request-1", "pasta", language),
        )
        assertEquals(listOf("fr", "en", "en"), languages)
        assertEquals(listOf("pasta", "pasta", "pasta"), queries)
    }

    @Test
    fun `cover request keeps old clients compatible and transmits replacement precondition`() {
        val json = kotlinx.serialization.json.Json
        val old = json.decodeFromString<ApplyRecipeImageDto>("""{"candidateId":"photo"}""")
        assertNull(old.expectedImageId)
        val replacement = ApplyRecipeImageDto("photo", "previous-cover")
        assertEquals(
            replacement,
            json.decodeFromString<ApplyRecipeImageDto>(
                json.encodeToString(ApplyRecipeImageDto.serializer(), replacement)
            ),
        )
    }

    @Test
    fun `default query uses only the recipe title`() {
        val recipe =
            RecipeDto(
                "recipe",
                "Cheese Naan maison",
                30,
                4,
                ingredients =
                    listOf("levure sèche", "sucre en poudre", "lait").map {
                        RecipeIngredientDto(name = it, qty = 1.0, unit = "")
                    },
                steps =
                    listOf(RecipeStepDto("Mélanger la levure et le lait puis cuire à la poêle.")),
            )
        assertEquals("Cheese Naan maison", recipeImageQuery(recipe))
        assertEquals("Lemon tart", recipeImageQuery(recipe.copy(name = "Lemon tart")))
        assertEquals(
            "Cheese Naan maison",
            recipeImageQuery(recipe.copy(name = "  Cheese\nNaan\tmaison  ")),
        )
        assertEquals("", recipeImageQuery(recipe.copy(name = "  ")))
        assertEquals(
            "dish ".repeat(49) + "dish",
            recipeImageQuery(recipe.copy(name = "dish ".repeat(100))),
        )
        assertEquals("x".repeat(400), recipeImageQuery(recipe.copy(name = "x".repeat(500))))
    }
}
