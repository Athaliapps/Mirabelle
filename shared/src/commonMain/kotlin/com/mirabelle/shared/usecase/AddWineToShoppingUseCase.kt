package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.repository.ShoppingRepository

class AddWineToShoppingUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(wine: WineDto) {
        val current = repository.getState()
        val selectedWines =
            if (current.selectedWines.any { it.wineId == wine.id }) {
                current.selectedWines
            } else {
                current.selectedWines + SelectedWineDto(wineId = wine.id, bottles = 1)
            }

        repository.saveState(current.copy(selectedWines = selectedWines))
    }
}
