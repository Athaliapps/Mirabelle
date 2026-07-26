package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerMutationDto
import com.mirabelle.shared.repository.DinnerRepository

class CreateDinnerUseCase(private val repository: DinnerRepository) {
    suspend operator fun invoke(dinner: DinnerMutationDto): DinnerDto =
        repository.createDinner(dinner)
}
