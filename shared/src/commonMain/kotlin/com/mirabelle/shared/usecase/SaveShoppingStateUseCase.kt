package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.repository.ShoppingRepository

class SaveShoppingStateUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(state: ShoppingStateDto): ShoppingStateDto {
        return repository.saveState(state)
    }
}
