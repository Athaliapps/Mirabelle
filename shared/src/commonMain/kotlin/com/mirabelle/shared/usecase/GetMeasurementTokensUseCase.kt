package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class GetMeasurementTokensUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke() = repository.getMeasurementTokens()
}
