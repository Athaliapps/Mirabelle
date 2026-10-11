package com.mirabelle.app.ui.recipes

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.RecipeDto

data class RecipeListUiState(
    val recipes: List<RecipeDto> = emptyList(),
    val missingImageCount: Int = 0,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val error: UiText? = null,
)
