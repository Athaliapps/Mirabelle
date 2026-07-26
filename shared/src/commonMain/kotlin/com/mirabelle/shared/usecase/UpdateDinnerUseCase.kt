package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerMutationDto
import com.mirabelle.shared.repository.DinnerRepository

class UpdateDinnerUseCase(private val repository: DinnerRepository) {
    suspend operator fun invoke(id: String, dinner: DinnerMutationDto): DinnerDto =
        repository.updateDinner(id, dinner)
}
