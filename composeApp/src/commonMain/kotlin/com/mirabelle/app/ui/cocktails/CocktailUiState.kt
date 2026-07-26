package com.mirabelle.app.ui.cocktails

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.CocktailDto

data class CocktailListUiState(
    val cocktails: List<CocktailDto> = emptyList(),
    val searchQuery: String = "",
    val activeSort: String = "name",
    val isLoading: Boolean = false,
    val error: UiText? = null,
)

data class CocktailDetailUiState(
    val cocktail: CocktailDto? = null,
    val isLoading: Boolean = false,
    val isAddingToShopping: Boolean = false,
    val addedToShopping: Boolean = false,
    val error: UiText? = null,
)
