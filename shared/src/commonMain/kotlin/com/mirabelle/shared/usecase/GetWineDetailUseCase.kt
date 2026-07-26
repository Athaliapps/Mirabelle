package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.repository.WineRepository

class GetWineDetailUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(id: String): WineDto = repository.getWine(id)
}
