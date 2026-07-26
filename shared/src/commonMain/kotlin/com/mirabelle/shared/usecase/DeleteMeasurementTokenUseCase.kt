package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class DeleteMeasurementTokenUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(token: String) = repository.deleteMeasurementToken(token)
}
