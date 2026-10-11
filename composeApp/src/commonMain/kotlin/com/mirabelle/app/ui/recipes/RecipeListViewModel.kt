package com.mirabelle.app.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.repository.RecipeInUseException
import com.mirabelle.shared.usecase.DeleteRecipeUseCase
import com.mirabelle.shared.usecase.GetRecipesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.recipe_error_delete
import mirabelle.composeapp.generated.resources.recipe_error_load
import mirabelle.composeapp.generated.resources.recipe_in_use_body

class RecipeListViewModel(
    private val getRecipes: GetRecipesUseCase,
    private val deleteRecipe: DeleteRecipeUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(RecipeListUiState())
    val state: StateFlow<RecipeListUiState> = _state.asStateFlow()

    init {
        loadRecipes()
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        loadRecipes()
    }

    fun retry() {
        loadRecipes()
    }

    fun deleteRecipe(id: String) {
        viewModelScope.launch {
            try {
                deleteRecipe.invoke(id)
                loadRecipes()
            } catch (e: RecipeInUseException) {
                _state.update {
                    it.copy(
                        error =
                            UiText(Res.string.recipe_in_use_body, e.dinnerNames.joinToString(", "))
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiText(Res.string.recipe_error_delete, e.message)) }
            }
        }
    }

    private fun loadRecipes() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val query = _state.value.searchQuery.ifBlank { null }
                val recipes = getRecipes(query = query)
                val missingCount =
                    (if (query == null) recipes else getRecipes()).count { it.image == null }
                _state.update {
                    it.copy(recipes = recipes, isLoading = false, missingImageCount = missingCount)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.recipe_error_load, e.message),
                    )
                }
            }
        }
    }
}
