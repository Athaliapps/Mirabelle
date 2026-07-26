package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.repository.DinnerRepository

class GetDinnersUseCase(private val repository: DinnerRepository) {
    suspend operator fun invoke(query: String? = null): List<DinnerDto> =
        repository.getDinners(query)
}
