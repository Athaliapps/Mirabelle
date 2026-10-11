package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageRepository
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class RecipeImagesUseCaseTest {
    @Test
    fun `other app languages use supported English search fallback`() = runBlocking {
        val languages = mutableListOf<String>()
        val repository =
            object : RecipeImageRepository {
                override suspend fun status() = ImageSearchStatusDto()

                override suspend fun search(
                    recipeId: String,
                    input: ImageSearchRequestDto,
                ): RecipeImageSuggestionsDto {
                    languages += input.language
                    return RecipeImageSuggestionsDto(emptyList())
                }

                override suspend fun apply(recipeId: String, candidateId: String): RecipeDto =
                    error("not used")
            }
        val useCase = RecipeImagesUseCase(repository)
        for (language in listOf("fr", "en", "es")) useCase.search(
            "recipe",
            ImageSearchRequestDto("request-1", "pasta", language),
        )
        assertEquals(listOf("fr", "en", "en"), languages)
    }

    @Test
    fun `query keeps dish identity and distinctive ingredients within provider bounds`() {
        val recipe =
            RecipeDto(
                "recipe",
                "Tarte citron",
                30,
                4,
                ingredients =
                    listOf("sel", "citron", "oeufs", "beurre", "farine", "sucre").map {
                        RecipeIngredientDto(name = it, qty = 1.0, unit = "")
                    },
                steps = emptyList(),
            )
        assertEquals("Tarte citron oeufs beurre farine recette", recipeImageQuery(recipe, "fr"))
        assertTrue(
            recipeImageQuery(recipe.copy(name = "Very long dish ".repeat(100)), "en").length <= 400
        )
    }
}
