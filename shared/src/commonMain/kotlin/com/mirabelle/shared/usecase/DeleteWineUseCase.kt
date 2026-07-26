package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.WineRepository

class DeleteWineUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(id: String) = repository.deleteWine(id)
}
