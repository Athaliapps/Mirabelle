package com.mirabelle.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.IngredientDto
import com.mirabelle.shared.usecase.GetIngredientsUseCase
import com.mirabelle.shared.usecase.MergeIngredientsUseCase
import com.mirabelle.shared.usecase.UpdateIngredientNameUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.settings_ingredients_error_load
import mirabelle.composeapp.generated.resources.settings_ingredients_error_merge
import mirabelle.composeapp.generated.resources.settings_ingredients_error_update
import mirabelle.composeapp.generated.resources.settings_ingredients_merge_validation
import mirabelle.composeapp.generated.resources.settings_ingredients_merged
import mirabelle.composeapp.generated.resources.settings_ingredients_name_updated
import mirabelle.composeapp.generated.resources.settings_ingredients_name_validation

data class IngredientManagementUiState(
    val ingredients: List<IngredientDto> = emptyList(),
    val sourceIngredientId: String? = null,
    val targetIngredientId: String? = null,
    val displayNameIngredientId: String? = null,
    val displayNameDraft: String = "",
    val isLoadingIngredients: Boolean = false,
    val isMergingIngredients: Boolean = false,
    val isUpdatingIngredientName: Boolean = false,
    val ingredientError: UiText? = null,
    val ingredientMessage: UiText? = null,
)

class IngredientManagementViewModel(
    private val getIngredients: GetIngredientsUseCase,
    private val mergeIngredients: MergeIngredientsUseCase,
    private val updateIngredientName: UpdateIngredientNameUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(IngredientManagementUiState())
    val state: StateFlow<IngredientManagementUiState> = _state.asStateFlow()

    init {
        loadIngredients()
    }

    fun loadIngredients() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingIngredients = true, ingredientError = null) }
            try {
                val ingredients = getIngredients()
                _state.update {
                    it.copy(
                        ingredients = ingredients,
                        sourceIngredientId =
                            it.sourceIngredientId?.takeIf { id ->
                                ingredients.any { ingredient -> ingredient.id == id }
                            },
                        targetIngredientId =
                            it.targetIngredientId?.takeIf { id ->
                                ingredients.any { ingredient -> ingredient.id == id }
                            },
                        displayNameIngredientId =
                            it.displayNameIngredientId?.takeIf { id ->
                                ingredients.any { ingredient -> ingredient.id == id }
                            },
                        isLoadingIngredients = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingIngredients = false,
                        ingredientError =
                            UiText(Res.string.settings_ingredients_error_load, e.message),
                    )
                }
            }
        }
    }

    fun selectSourceIngredient(id: String) =
        _state.update { it.copy(sourceIngredientId = id, ingredientMessage = null) }

    fun selectTargetIngredient(id: String) =
        _state.update { it.copy(targetIngredientId = id, ingredientMessage = null) }

    fun selectDisplayNameIngredient(id: String) =
        _state.update { state ->
            val ingredient = state.ingredients.firstOrNull { it.id == id }
            state.copy(
                displayNameIngredientId = id,
                displayNameDraft = ingredient?.name.orEmpty(),
                ingredientError = null,
                ingredientMessage = null,
            )
        }

    fun updateDisplayNameDraft(name: String) =
        _state.update { it.copy(displayNameDraft = name, ingredientMessage = null) }

    fun saveDisplayName() {
        val current = _state.value
        val ingredientId = current.displayNameIngredientId
        val name = current.displayNameDraft.trim()
        if (ingredientId == null || name.isBlank()) {
            _state.update {
                it.copy(
                    ingredientError = UiText(Res.string.settings_ingredients_name_validation),
                    ingredientMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isUpdatingIngredientName = true,
                    ingredientError = null,
                    ingredientMessage = null,
                )
            }
            try {
                val updated = updateIngredientName(id = ingredientId, name = name)
                val ingredients = getIngredients()
                _state.update {
                    it.copy(
                        ingredients = ingredients,
                        displayNameIngredientId = updated.id,
                        displayNameDraft = updated.name,
                        isUpdatingIngredientName = false,
                        ingredientMessage =
                            UiText(Res.string.settings_ingredients_name_updated, updated.name),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isUpdatingIngredientName = false,
                        ingredientError =
                            UiText(Res.string.settings_ingredients_error_update, e.message),
                    )
                }
            }
        }
    }

    fun mergeSelectedIngredients() {
        val current = _state.value
        val sourceId = current.sourceIngredientId
        val targetId = current.targetIngredientId
        if (sourceId == null || targetId == null || sourceId == targetId) {
            _state.update {
                it.copy(
                    ingredientError = UiText(Res.string.settings_ingredients_merge_validation),
                    ingredientMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    isMergingIngredients = true,
                    ingredientError = null,
                    ingredientMessage = null,
                )
            }
            try {
                val target = mergeIngredients(sourceId = sourceId, targetId = targetId)
                val ingredients = getIngredients()
                _state.update {
                    it.copy(
                        ingredients = ingredients,
                        sourceIngredientId = null,
                        targetIngredientId = target.id,
                        displayNameIngredientId =
                            it.displayNameIngredientId?.takeIf { id ->
                                ingredients.any { ingredient -> ingredient.id == id }
                            },
                        isMergingIngredients = false,
                        ingredientMessage =
                            UiText(Res.string.settings_ingredients_merged, target.name),
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isMergingIngredients = false,
                        ingredientError =
                            UiText(Res.string.settings_ingredients_error_merge, e.message),
                    )
                }
            }
        }
    }
}
