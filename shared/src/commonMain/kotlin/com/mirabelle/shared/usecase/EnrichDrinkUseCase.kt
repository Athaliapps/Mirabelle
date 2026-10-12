package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DrinkEnrichmentRequestDto
import com.mirabelle.shared.repository.DrinkRepository

class EnrichDrinkUseCase(private val repository: DrinkRepository) {
    suspend operator fun invoke(request: DrinkEnrichmentRequestDto) =
        repository.enrichDrink(request).sanitized()
}
