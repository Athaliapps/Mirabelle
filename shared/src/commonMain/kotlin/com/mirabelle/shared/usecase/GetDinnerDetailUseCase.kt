package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.repository.DinnerRepository

class GetDinnerDetailUseCase(private val repository: DinnerRepository) {
    suspend operator fun invoke(id: String): DinnerDto = repository.getDinner(id)
}
