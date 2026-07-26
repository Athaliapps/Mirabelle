package com.mirabelle.app.ui.drinks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.GetDrinkDetailUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.drink_error_load_one

class DrinkDetailViewModel(
    private val drinkId: String,
    private val getDrinkDetail: GetDrinkDetailUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DrinkDetailUiState())
    val state: StateFlow<DrinkDetailUiState> = _state.asStateFlow()

    init {
        loadDrink()
    }

    fun retry() = loadDrink()

    fun refresh() = loadDrink()

    private fun loadDrink() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                _state.update { it.copy(drink = getDrinkDetail(drinkId), isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.drink_error_load_one, e.message),
                    )
                }
            }
        }
    }
}
