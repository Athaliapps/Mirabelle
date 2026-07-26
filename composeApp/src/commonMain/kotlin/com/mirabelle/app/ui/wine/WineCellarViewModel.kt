package com.mirabelle.app.ui.wine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.repository.WineInUseException
import com.mirabelle.shared.usecase.DeleteWineUseCase
import com.mirabelle.shared.usecase.GetWinesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.wine_error_delete
import mirabelle.composeapp.generated.resources.wine_error_load
import mirabelle.composeapp.generated.resources.wine_in_use_body

class WineCellarViewModel(
    private val getWines: GetWinesUseCase,
    private val deleteWine: DeleteWineUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(WineCellarUiState())
    val state: StateFlow<WineCellarUiState> = _state.asStateFlow()

    init {
        loadWines()
    }

    /**
     * Called when the user taps a sort pill (Region, Type, Vintage, Rating). Updates the active
     * sort and re-fetches wines with the new sort.
     */
    fun onSortChanged(sort: String) {
        _state.update { it.copy(activeSort = sort) }
        loadWines()
    }

    fun retry() {
        loadWines()
    }

    fun deleteWine(id: String) {
        viewModelScope.launch {
            try {
                deleteWine.invoke(id)
                loadWines()
            } catch (e: WineInUseException) {
                _state.update {
                    it.copy(
                        error =
                            UiText(Res.string.wine_in_use_body, e.dinnerNames.joinToString(", "))
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiText(Res.string.wine_error_delete, e.message)) }
            }
        }
    }

    private fun loadWines() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val sort = _state.value.activeSort
                val wines = getWines(sort = sort)
                _state.update { it.copy(wines = wines, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.wine_error_load, e.message),
                    )
                }
            }
        }
    }
}
