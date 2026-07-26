package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.repository.RecipeRepository

class UpdateRecipeUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(
        id: String,
        recipe: RecipeMutationDto,
        images: List<ImageUploadDto>,
    ) = repository.updateRecipe(id, recipe, images)
}
