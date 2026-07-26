package com.mirabelle.app.ui.dinners

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.usecase.DeleteDinnerUseCase
import com.mirabelle.shared.usecase.GetDinnersUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.dinner_error_delete
import mirabelle.composeapp.generated.resources.dinner_error_load

class DinnerListViewModel(
    private val getDinners: GetDinnersUseCase,
    private val deleteDinner: DeleteDinnerUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DinnerListUiState())
    val state: StateFlow<DinnerListUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
        load()
    }

    fun retry() {
        load()
    }

    fun deleteDinner(id: String) {
        viewModelScope.launch {
            try {
                deleteDinner.invoke(id)
                load()
            } catch (e: Exception) {
                _state.update { it.copy(error = UiText(Res.string.dinner_error_delete, e.message)) }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val query = _state.value.searchQuery.ifBlank { null }
                val dinners = getDinners(query)
                _state.update { it.copy(dinners = dinners, isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.dinner_error_load, e.message),
                    )
                }
            }
        }
    }
}
