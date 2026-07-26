package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.repository.WineRepository

class RecognizeWinePhotoUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(image: ImageUploadDto, language: String) =
        repository.recognizeWinePhoto(image, language)
}
