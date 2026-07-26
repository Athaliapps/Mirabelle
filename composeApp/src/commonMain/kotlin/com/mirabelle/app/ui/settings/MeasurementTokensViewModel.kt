package com.mirabelle.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.MeasurementTokenDto
import com.mirabelle.shared.usecase.AddMeasurementTokenUseCase
import com.mirabelle.shared.usecase.DeleteMeasurementTokenUseCase
import com.mirabelle.shared.usecase.GetMeasurementTokensUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_added
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_deleted
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_error_add
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_error_delete
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_error_load
import mirabelle.composeapp.generated.resources.settings_measurement_tokens_validation

data class MeasurementTokensUiState(
    val tokens: List<MeasurementTokenDto> = emptyList(),
    val draft: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiText? = null,
    val message: UiText? = null,
)

class MeasurementTokensViewModel(
    private val getMeasurementTokens: GetMeasurementTokensUseCase,
    private val addMeasurementToken: AddMeasurementTokenUseCase,
    private val deleteMeasurementToken: DeleteMeasurementTokenUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(MeasurementTokensUiState())
    val state: StateFlow<MeasurementTokensUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                _state.update { it.copy(tokens = getMeasurementTokens(), isLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.settings_measurement_tokens_error_load, e.message),
                    )
                }
            }
        }
    }

    fun updateDraft(value: String) =
        _state.update { it.copy(draft = value, error = null, message = null) }

    fun addToken() {
        val token = _state.value.draft.trim()
        if (token.isBlank()) {
            _state.update {
                it.copy(
                    error = UiText(Res.string.settings_measurement_tokens_validation),
                    message = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                val added = addMeasurementToken(token)
                _state.update {
                    it.copy(
                        tokens = getMeasurementTokens(),
                        draft = "",
                        isSaving = false,
                        message = UiText(Res.string.settings_measurement_tokens_added, added.token),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.settings_measurement_tokens_error_add, e.message),
                    )
                }
            }
        }
    }

    fun deleteToken(token: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                deleteMeasurementToken(token)
                _state.update {
                    it.copy(
                        tokens = getMeasurementTokens(),
                        isSaving = false,
                        message = UiText(Res.string.settings_measurement_tokens_deleted, token),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error =
                            UiText(Res.string.settings_measurement_tokens_error_delete, e.message),
                    )
                }
            }
        }
    }
}
