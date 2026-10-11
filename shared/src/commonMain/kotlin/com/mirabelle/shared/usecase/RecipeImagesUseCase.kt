package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageRepository

class RecipeImagesUseCase(private val repository: RecipeImageRepository) {
    suspend fun status() = repository.status()

    suspend fun search(id: String, request: ImageSearchRequestDto) =
        repository.search(id, request.copy(language = if (request.language == "fr") "fr" else "en"))

    suspend fun apply(id: String, candidate: String) = repository.apply(id, candidate)
}

fun recipeImageQuery(recipe: RecipeDto, language: String): String {
    val common = setOf("salt", "pepper", "water", "oil", "sel", "poivre", "eau", "huile")
    val ingredients =
        recipe.ingredients
            .map { it.name.trim() }
            .filter {
                it.isNotBlank() &&
                    it.lowercase() !in common &&
                    !recipe.name.contains(it, ignoreCase = true)
            }
            .distinct()
            .take(3)
    return (listOf(recipe.name) + ingredients + if (language == "fr") "recette" else "recipe")
        .joinToString(" ")
        .split(Regex("\\s+"))
        .take(50)
        .joinToString(" ")
        .take(400)
}
