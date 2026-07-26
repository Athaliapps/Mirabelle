package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.repository.DrinkRepository

class CreateDrinkUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(drink: DrinkMutationDto, images: List<ImageUploadDto>) =
        repository.createDrink(drink, images)
}
