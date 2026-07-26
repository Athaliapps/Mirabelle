package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.repository.ShoppingRepository

class GetShoppingStateUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(): ShoppingStateDto {
        return repository.getState()
    }
}
