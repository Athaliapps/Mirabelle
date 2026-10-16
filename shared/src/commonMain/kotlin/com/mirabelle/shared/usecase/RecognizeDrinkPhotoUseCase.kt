package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.repository.DrinkRepository

class RecognizeDrinkPhotoUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(image: ImageUploadDto, language: String) =
        repository.recognizeDrinkPhoto(image, language)
}
