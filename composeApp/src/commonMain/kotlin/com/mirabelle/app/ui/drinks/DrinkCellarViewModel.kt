package com.mirabelle.app.ui.drinks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.DeleteDrinkUseCase
import com.mirabelle.shared.usecase.GetDrinksUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.drink_error_delete
import mirabelle.composeapp.generated.resources.drink_error_load

class DrinkCellarViewModel(
    private val getDrinks: GetDrinksUseCase,
    private val deleteDrink: DeleteDrinkUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DrinkCellarUiState())
    val state: StateFlow<DrinkCellarUiState> = _state.asStateFlow()

    init {
        loadDrinks()
    }

    fun retry() = loadDrinks()

    fun onSortChanged(sort: String) {
        _state.update { it.copy(activeSort = sort) }
        loadDrinks()
    }

    fun deleteDrink(id: String) {
        viewModelScope.launch {
            try {
                deleteDrink.invoke(id)
                loadDrinks()
            } catch (e: Exception) {
                _state.update { it.copy(error = UiText(Res.string.drink_error_delete, e.message)) }
            }
        }
    }

    private fun loadDrinks() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val drinks = getDrinks(sort = _state.value.activeSort)
                _state.update { it.copy(drinks = drinks, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.drink_error_load, e.message),
                    )
                }
            }
        }
    }
}
