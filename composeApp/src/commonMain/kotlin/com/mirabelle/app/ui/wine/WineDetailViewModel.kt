package com.mirabelle.app.ui.wine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.dto.toMutationDto
import com.mirabelle.shared.usecase.AddWineToShoppingUseCase
import com.mirabelle.shared.usecase.GetWineDetailUseCase
import com.mirabelle.shared.usecase.UpdateWineUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.wine_error_add_to_shopping
import mirabelle.composeapp.generated.resources.wine_error_load_one
import mirabelle.composeapp.generated.resources.wine_error_save

class WineDetailViewModel(
    private val wineId: String,
    private val getWineDetail: GetWineDetailUseCase,
    private val updateWine: UpdateWineUseCase,
    private val addWineToShopping: AddWineToShoppingUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(WineDetailUiState())
    val state: StateFlow<WineDetailUiState> = _state.asStateFlow()

    init {
        loadWine()
    }

    fun retry() {
        loadWine()
    }

    fun updateRating(rating: Int?) {
        val current = _state.value.wine ?: return
        saveWine(current.copy(rating = rating?.coerceIn(1, 5)))
    }

    fun addToShopping() {
        val current = _state.value.wine ?: return
        if (_state.value.isAddingToShopping) return
        viewModelScope.launch {
            try {
                _state.update { it.copy(isAddingToShopping = true, error = null) }
                addWineToShopping(current)
                _state.update { it.copy(isAddingToShopping = false, addedToShopping = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isAddingToShopping = false,
                        error = UiText(Res.string.wine_error_add_to_shopping, e.message),
                    )
                }
            }
        }
    }

    fun markAddedHandled() {
        _state.update { it.copy(addedToShopping = false) }
    }

    private fun saveWine(wine: WineDto) {
        viewModelScope.launch {
            try {
                val updated = updateWine(wine.id, wine.toMutationDto(), emptyList())
                _state.update { it.copy(wine = updated, error = null) }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiText(Res.string.wine_error_save, e.message)) }
            }
        }
    }

    private fun loadWine() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val wine = getWineDetail(wineId)
                _state.update { it.copy(wine = wine, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.wine_error_load_one, e.message),
                    )
                }
            }
        }
    }
}
