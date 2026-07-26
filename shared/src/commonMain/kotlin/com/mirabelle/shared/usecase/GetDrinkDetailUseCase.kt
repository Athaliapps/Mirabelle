package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.DrinkRepository

class GetDrinkDetailUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(id: String) = repository.getDrink(id)
}
