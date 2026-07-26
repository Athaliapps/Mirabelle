package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.DinnerRepository

class DeleteDinnerUseCase(private val repository: DinnerRepository) {
    suspend operator fun invoke(id: String) = repository.deleteDinner(id)
}
