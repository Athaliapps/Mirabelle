package com.mirabelle.app.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.AddRecipeToShoppingUseCase
import com.mirabelle.shared.usecase.GetRecipeDetailUseCase
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.recipe_error_add_to_shopping
import mirabelle.composeapp.generated.resources.recipe_error_load_one

class RecipeDetailViewModel(
    private val recipeId: String,
    private val initialServings: Int?,
    private val getRecipeDetail: GetRecipeDetailUseCase,
    private val scaleIngredients: ScaleIngredientsUseCase,
    private val addRecipeToShopping: AddRecipeToShoppingUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(RecipeDetailUiState())
    val state: StateFlow<RecipeDetailUiState> = _state.asStateFlow()

    init {
        loadRecipe()
    }

    fun retry() {
        loadRecipe()
    }

    fun refresh() {
        loadRecipe()
    }

    fun incrementServings() {
        val current = _state.value.currentServings
        if (current < 20) {
            _state.update { it.copy(currentServings = current + 1) }
            recalculateIngredients()
        }
    }

    fun decrementServings() {
        val current = _state.value.currentServings
        if (current > 1) {
            _state.update { it.copy(currentServings = current - 1) }
            recalculateIngredients()
        }
    }

    fun addToShopping() {
        val recipe = _state.value.recipe ?: return
        val servings = _state.value.currentServings
        viewModelScope.launch {
            _state.update { it.copy(isAddingToShopping = true, error = null) }
            try {
                addRecipeToShopping(recipe, servings)
                _state.update { it.copy(isAddingToShopping = false, addedToShopping = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAddingToShopping = false,
                        error = UiText(Res.string.recipe_error_add_to_shopping, e.message),
                    )
                }
            }
        }
    }

    fun markAddedHandled() {
        _state.update { it.copy(addedToShopping = false) }
    }

    private fun loadRecipe() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val recipe = getRecipeDetail(recipeId)
                val servings = initialServings?.coerceAtLeast(1) ?: recipe.servings
                _state.update {
                    it.copy(recipe = recipe, currentServings = servings, isLoading = false)
                }
                recalculateIngredients()
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.recipe_error_load_one, e.message),
                    )
                }
            }
        }
    }

    private fun recalculateIngredients() {
        val recipe = _state.value.recipe ?: return
        val scaled =
            scaleIngredients(recipe.ingredients, recipe.servings, _state.value.currentServings)
        _state.update { it.copy(scaledIngredients = scaled) }
    }
}
