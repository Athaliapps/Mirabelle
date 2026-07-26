package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.WineMutationDto
import com.mirabelle.shared.repository.WineRepository

class CreateWineUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(wine: WineMutationDto, images: List<ImageUploadDto>) =
        repository.createWine(wine, images)
}
