package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.DrinkRepository

class DeleteDrinkUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(id: String) = repository.deleteDrink(id)
}
