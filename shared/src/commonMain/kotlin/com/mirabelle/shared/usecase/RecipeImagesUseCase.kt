package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageRepository

class RecipeImagesUseCase(private val repository: RecipeImageRepository) {
    suspend fun status() = repository.status()

    suspend fun search(id: String, request: ImageSearchRequestDto) =
        repository.search(id, request.copy(language = if (request.language == "fr") "fr" else "en"))

    suspend fun apply(id: String, candidate: String, expectedImageId: String? = null) =
        repository.apply(id, candidate, expectedImageId)
}

fun recipeImageQuery(recipe: RecipeDto): String =
    recipe.name.trim().split(Regex("\\s+")).take(50).joinToString(" ").take(400)
