package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.repository.RecipeRepository

class CreateRecipeUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(recipe: RecipeMutationDto, images: List<ImageUploadDto>) =
        repository.createRecipe(recipe, images)
}
