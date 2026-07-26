package com.mirabelle.app.ui.drinks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.usecase.CreateDrinkUseCase
import com.mirabelle.shared.usecase.DeleteDrinkUseCase
import com.mirabelle.shared.usecase.GetDrinkDetailUseCase
import com.mirabelle.shared.usecase.UpdateDrinkUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.drink_error_delete
import mirabelle.composeapp.generated.resources.drink_error_load_one
import mirabelle.composeapp.generated.resources.drink_error_save
import mirabelle.composeapp.generated.resources.validation_name_required_short

data class DrinkFormState(
    val name: String = "",
    val producer: String = "",
    val category: String = "whiskey",
    val origin: String = "",
    val abv: String = "",
    val rating: Int? = null,
    val pairings: String = "",
    val notes: String = "",
    val image: EditableImage? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val errors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

class DrinkFormViewModel(
    private val drinkId: String?,
    private val getDrinkDetail: GetDrinkDetailUseCase,
    private val createDrink: CreateDrinkUseCase,
    private val updateDrink: UpdateDrinkUseCase,
    private val deleteDrink: DeleteDrinkUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DrinkFormState(isLoading = drinkId != null))
    val state: StateFlow<DrinkFormState> = _state.asStateFlow()

    init {
        load()
    }

    fun reload() = load()

    fun markSavedHandled() {
        _state.update { it.copy(saved = false) }
    }

    fun markDeletedHandled() {
        _state.update { it.copy(deleted = false) }
    }

    fun update(transform: DrinkFormState.() -> DrinkFormState) =
        _state.update { it.transform().copy(errors = it.errors - "form") }

    fun updateImage(image: PickedImage) =
        _state.update { it.copy(image = EditableImage(picked = image)) }

    fun removeImage() = _state.update { it.copy(image = null) }

    fun save() {
        val current = _state.value
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        val abv = current.abv.trim().toDoubleOrNull() ?: 0.0
        val dto =
            DrinkMutationDto(
                id = drinkId.orEmpty(),
                name = current.name.trim(),
                producer = current.producer.trim(),
                category = current.category,
                origin = current.origin.trim(),
                abv = abv,
                rating = current.rating,
                pairings = current.pairings.trim(),
                notes = current.notes.trim(),
                image = current.image?.ref(),
            )
        val uploads = listOfNotNull(current.image?.upload())

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, errors = emptyMap(), error = null) }
            try {
                if (drinkId == null) createDrink(dto, uploads)
                else updateDrink(drinkId, dto, uploads)
                _state.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.drink_error_save, e.message),
                    )
                }
            }
        }
    }

    fun delete() {
        val id = drinkId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteDrink(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.drink_error_delete, e.message),
                    )
                }
            }
        }
    }

    private fun load() {
        if (drinkId == null) {
            _state.value = DrinkFormState()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val drink = getDrinkDetail(drinkId)
                _state.update {
                    it.copy(
                        name = drink.name,
                        producer = drink.producer,
                        category = drink.category,
                        origin = drink.origin,
                        abv = drink.abv.takeIf { value -> value > 0.0 }?.formatAbv().orEmpty(),
                        rating = drink.rating,
                        pairings = drink.pairings,
                        notes = drink.notes,
                        image = drink.image?.let { image -> EditableImage(existing = image) },
                        isLoading = false,
                    )
                }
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

    private fun validate(state: DrinkFormState): Map<String, UiText> = buildMap {
        if (state.name.isBlank()) put("name", UiText(Res.string.validation_name_required_short))
    }
}

private fun Double.formatAbv(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString().trimEnd('0').trimEnd('.')
