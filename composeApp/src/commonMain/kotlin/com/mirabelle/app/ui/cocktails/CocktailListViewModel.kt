package com.mirabelle.app.ui.cocktails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.DeleteCocktailUseCase
import com.mirabelle.shared.usecase.GetCocktailsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.cocktail_error_delete
import mirabelle.composeapp.generated.resources.cocktail_error_load

class CocktailListViewModel(
    private val getCocktails: GetCocktailsUseCase,
    private val deleteCocktail: DeleteCocktailUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(CocktailListUiState())
    val state: StateFlow<CocktailListUiState> = _state.asStateFlow()

    init {
        loadCocktails()
    }

    fun retry() = loadCocktails()

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        loadCocktails()
    }

    fun onSortChanged(sort: String) {
        _state.update { it.copy(activeSort = sort) }
        loadCocktails()
    }

    fun deleteCocktail(id: String) {
        viewModelScope.launch {
            try {
                deleteCocktail.invoke(id)
                loadCocktails()
            } catch (e: Exception) {
                _state.update {
                    it.copy(error = UiText(Res.string.cocktail_error_delete, e.message))
                }
            }
        }
    }

    private fun loadCocktails() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val cocktails =
                    getCocktails(
                        query = _state.value.searchQuery.takeIf { it.isNotBlank() },
                        sort = _state.value.activeSort,
                    )
                _state.update { it.copy(cocktails = cocktails, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.cocktail_error_load, e.message),
                    )
                }
            }
        }
    }
}
