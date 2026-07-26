package com.mirabelle.app.ui.dinners

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.AddDinnerToShoppingUseCase
import com.mirabelle.shared.usecase.GetDinnerDetailUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.dinner_error_add_to_shopping
import mirabelle.composeapp.generated.resources.dinner_error_load_one

class DinnerDetailViewModel(
    private val dinnerId: String,
    private val getDinnerDetail: GetDinnerDetailUseCase,
    private val addDinnerToShopping: AddDinnerToShoppingUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DinnerDetailUiState())
    val state: StateFlow<DinnerDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun retry() {
        load()
    }

    fun refresh() {
        load()
    }

    fun addToShopping() {
        val dinner = _state.value.dinner ?: return
        viewModelScope.launch {
            _state.update { it.copy(isAddingToShopping = true, error = null) }
            try {
                addDinnerToShopping(dinner)
                _state.update { it.copy(isAddingToShopping = false, addedToShopping = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAddingToShopping = false,
                        error = UiText(Res.string.dinner_error_add_to_shopping, e.message),
                    )
                }
            }
        }
    }

    fun markAddedHandled() {
        _state.update { it.copy(addedToShopping = false) }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val dinner = getDinnerDetail(dinnerId)
                _state.update { it.copy(dinner = dinner, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.dinner_error_load_one, e.message),
                    )
                }
            }
        }
    }
}
