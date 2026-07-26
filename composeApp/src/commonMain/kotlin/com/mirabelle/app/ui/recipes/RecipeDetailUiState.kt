package com.mirabelle.app.ui.recipes

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase

data class RecipeDetailUiState(
    val recipe: RecipeDto? = null,
    val currentServings: Int = 4,
    val scaledIngredients: List<ScaleIngredientsUseCase.ScaledIngredient> = emptyList(),
    val isLoading: Boolean = true,
    val isAddingToShopping: Boolean = false,
    val addedToShopping: Boolean = false,
    val error: UiText? = null,
)
