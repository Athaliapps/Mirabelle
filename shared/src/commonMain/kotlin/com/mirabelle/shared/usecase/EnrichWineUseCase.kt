package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.repository.WineRepository

class EnrichWineUseCase(private val repository: WineRepository) {
    suspend operator fun invoke(request: WineEnrichmentRequestDto) = repository.enrichWine(request)
}
