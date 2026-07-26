package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.repository.DrinkRepository

class UpdateDrinkUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(id: String, drink: DrinkMutationDto, images: List<ImageUploadDto>) =
        repository.updateDrink(id, drink, images)
}
