package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.repository.DrinkRepository

class GetDrinksUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(sort: String? = null): List<DrinkDto> =
        repository.getDrinks(sort = sort)
}
