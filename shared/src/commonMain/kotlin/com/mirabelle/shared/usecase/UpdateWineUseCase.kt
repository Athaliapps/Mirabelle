package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.WineMutationDto
import com.mirabelle.shared.repository.WineRepository

class UpdateWineUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(id: String, wine: WineMutationDto, images: List<ImageUploadDto>) =
        repository.updateWine(id, wine, images)
}
