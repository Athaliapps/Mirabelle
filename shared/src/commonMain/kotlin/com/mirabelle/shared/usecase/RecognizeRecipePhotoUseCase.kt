package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.repository.RecipeRepository

class RecognizeRecipePhotoUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(images: List<ImageUploadDto>, language: String) =
        repository.recognizeRecipePhoto(images, language)

    suspend operator fun invoke(image: ImageUploadDto, language: String) =
        repository.recognizeRecipePhoto(image, language)
}
