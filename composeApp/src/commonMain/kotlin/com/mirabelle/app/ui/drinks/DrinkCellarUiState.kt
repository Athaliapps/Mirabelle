package com.mirabelle.app.ui.drinks

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.DrinkDto

data class DrinkCellarUiState(
    val drinks: List<DrinkDto> = emptyList(),
    val activeSort: String = "category",
    val isLoading: Boolean = false,
    val error: UiText? = null,
)

data class DrinkDetailUiState(
    val drink: DrinkDto? = null,
    val isLoading: Boolean = false,
    val error: UiText? = null,
)
