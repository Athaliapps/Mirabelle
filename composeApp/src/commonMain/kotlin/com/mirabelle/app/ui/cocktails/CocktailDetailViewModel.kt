package com.mirabelle.app.ui.cocktails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.AddCocktailToShoppingUseCase
import com.mirabelle.shared.usecase.GetCocktailDetailUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.cocktail_error_add_to_shopping
import mirabelle.composeapp.generated.resources.cocktail_error_load_one

class CocktailDetailViewModel(
    private val cocktailId: String,
    private val getCocktailDetail: GetCocktailDetailUseCase,
    private val addCocktailToShopping: AddCocktailToShoppingUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(CocktailDetailUiState(isLoading = true))
    val state: StateFlow<CocktailDetailUiState> = _state.asStateFlow()

    init {
        loadCocktail()
    }

    fun retry() = loadCocktail()

    fun addToShopping() {
        val cocktail = _state.value.cocktail ?: return
        if (_state.value.isAddingToShopping) return
        viewModelScope.launch {
            try {
                _state.update { it.copy(isAddingToShopping = true, error = null) }
                addCocktailToShopping(cocktail)
                _state.update { it.copy(isAddingToShopping = false, addedToShopping = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAddingToShopping = false,
                        error = UiText(Res.string.cocktail_error_add_to_shopping, e.message),
                    )
                }
            }
        }
    }

    fun markAddedToShoppingHandled() {
        _state.update { it.copy(addedToShopping = false) }
    }

    private fun loadCocktail() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val cocktail = getCocktailDetail(cocktailId)
                _state.update { it.copy(cocktail = cocktail, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.cocktail_error_load_one, e.message),
                    )
                }
            }
        }
    }
}
