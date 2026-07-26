package com.mirabelle.app.ui.cocktails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.app.images.EditableImage
import com.mirabelle.app.images.PickedImage
import com.mirabelle.shared.dto.CocktailIngredientDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.CocktailStepDto
import com.mirabelle.shared.usecase.CreateCocktailUseCase
import com.mirabelle.shared.usecase.DeleteCocktailUseCase
import com.mirabelle.shared.usecase.GetCocktailDetailUseCase
import com.mirabelle.shared.usecase.ImportCocktailUseCase
import com.mirabelle.shared.usecase.UpdateCocktailUseCase
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.cocktail_error_delete
import mirabelle.composeapp.generated.resources.cocktail_error_import
import mirabelle.composeapp.generated.resources.cocktail_error_load_one
import mirabelle.composeapp.generated.resources.cocktail_error_save
import mirabelle.composeapp.generated.resources.validation_add_ingredient
import mirabelle.composeapp.generated.resources.validation_add_step
import mirabelle.composeapp.generated.resources.validation_name_required

data class CocktailFormState(
    val name: String = "",
    val description: String = "",
    val rating: Int? = null,
    val notes: String = "",
    val image: EditableImage? = null,
    val importUrl: String = "",
    val isImporting: Boolean = false,
    val ingredients: List<EditableCocktailIngredient> = listOf(EditableCocktailIngredient()),
    val steps: List<EditableCocktailStep> = listOf(EditableCocktailStep()),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val errors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

data class EditableCocktailIngredient(
    val qty: String = "",
    val unit: String = "",
    val name: String = "",
)

data class EditableCocktailStep(val text: String = "")

class CocktailFormViewModel(
    private val cocktailId: String?,
    private val getCocktailDetail: GetCocktailDetailUseCase,
    private val importCocktail: ImportCocktailUseCase,
    private val createCocktail: CreateCocktailUseCase,
    private val updateCocktail: UpdateCocktailUseCase,
    private val deleteCocktail: DeleteCocktailUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(CocktailFormState(isLoading = cocktailId != null))
    val state: StateFlow<CocktailFormState> = _state.asStateFlow()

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

    fun update(transform: CocktailFormState.() -> CocktailFormState) =
        _state.update { it.transform().copy(errors = emptyMap()) }

    fun updateImportUrl(value: String) = _state.update { it.copy(importUrl = value) }

    fun updateImage(image: PickedImage) =
        _state.update { it.copy(image = EditableImage(picked = image)) }

    fun removeImage() = _state.update { it.copy(image = null) }

    fun updateIngredient(index: Int, ingredient: EditableCocktailIngredient) {
        _state.update {
            it.copy(
                ingredients =
                    it.ingredients.mapIndexed { i, current ->
                        if (i == index) ingredient else current
                    }
            )
        }
    }

    fun addIngredient() =
        _state.update { it.copy(ingredients = it.ingredients + EditableCocktailIngredient()) }

    fun removeIngredient(index: Int) {
        _state.update {
            val updated = it.ingredients.filterIndexed { i, _ -> i != index }
            it.copy(ingredients = updated.ifEmpty { listOf(EditableCocktailIngredient()) })
        }
    }

    fun updateStep(index: Int, step: EditableCocktailStep) {
        _state.update {
            it.copy(steps = it.steps.mapIndexed { i, current -> if (i == index) step else current })
        }
    }

    fun addStep() = _state.update { it.copy(steps = it.steps + EditableCocktailStep()) }

    fun removeStep(index: Int) {
        _state.update {
            val updated = it.steps.filterIndexed { i, _ -> i != index }
            it.copy(steps = updated.ifEmpty { listOf(EditableCocktailStep()) })
        }
    }

    fun importFromUrl() {
        val url = _state.value.importUrl.trim()
        if (url.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isImporting = true, error = null, errors = emptyMap()) }
            try {
                val imported = importCocktail(url)
                val cocktail = imported.cocktail
                _state.update {
                    it.copy(
                        name = cocktail.name,
                        description = cocktail.description,
                        rating = cocktail.rating,
                        notes = cocktail.notes,
                        image =
                            imported.imageUrl?.let { imageUrl ->
                                EditableImage(picked = imageUrl.toPickedImage())
                            },
                        ingredients =
                            cocktail.ingredients
                                .map { ingredient ->
                                    EditableCocktailIngredient(
                                        qty = ingredient.qty.formatInputQuantity(),
                                        unit = ingredient.unit,
                                        name = ingredient.name,
                                    )
                                }
                                .ifEmpty { listOf(EditableCocktailIngredient()) },
                        steps =
                            cocktail.steps
                                .map { step -> EditableCocktailStep(step.text) }
                                .ifEmpty { listOf(EditableCocktailStep()) },
                        isImporting = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isImporting = false,
                        error = UiText(Res.string.cocktail_error_import, e.message),
                    )
                }
            }
        }
    }

    fun save() {
        val current = _state.value
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        val dto =
            CocktailMutationDto(
                id = cocktailId.orEmpty(),
                name = current.name.trim(),
                description = current.description.trim(),
                rating = current.rating,
                notes = current.notes.trim(),
                image = current.image?.ref(),
                ingredients =
                    current.ingredients
                        .filter { it.name.isNotBlank() }
                        .map {
                            CocktailIngredientDto(
                                qty = it.qty.toDoubleOrNull() ?: 0.0,
                                unit = it.unit.trim(),
                                name = it.name.trim(),
                            )
                        },
                steps =
                    current.steps
                        .filter { it.text.isNotBlank() }
                        .map { CocktailStepDto(text = it.text.trim()) },
            )
        val uploads = listOfNotNull(current.image?.upload())

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, errors = emptyMap(), error = null) }
            try {
                if (cocktailId == null) createCocktail(dto, uploads)
                else updateCocktail(cocktailId, dto, uploads)
                _state.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.cocktail_error_save, e.message),
                    )
                }
            }
        }
    }

    fun delete() {
        val id = cocktailId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteCocktail(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.cocktail_error_delete, e.message),
                    )
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = cocktailId != null, error = null) }
            try {
                if (cocktailId == null) {
                    _state.update { CocktailFormState() }
                    return@launch
                }
                val cocktail = getCocktailDetail(cocktailId)
                _state.update {
                    it.copy(
                        name = cocktail.name,
                        description = cocktail.description,
                        rating = cocktail.rating,
                        notes = cocktail.notes,
                        image = cocktail.image?.let { image -> EditableImage(existing = image) },
                        ingredients =
                            cocktail.ingredients
                                .map { ingredient ->
                                    EditableCocktailIngredient(
                                        qty = ingredient.qty.formatInputQuantity(),
                                        unit = ingredient.unit,
                                        name = ingredient.name,
                                    )
                                }
                                .ifEmpty { listOf(EditableCocktailIngredient()) },
                        steps =
                            cocktail.steps
                                .map { step -> EditableCocktailStep(step.text) }
                                .ifEmpty { listOf(EditableCocktailStep()) },
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.cocktail_error_load_one, e.message),
                    )
                }
            }
        }
    }

    private fun validate(state: CocktailFormState): Map<String, UiText> = buildMap {
        if (state.name.isBlank()) put("name", UiText(Res.string.validation_name_required))
        if (state.ingredients.none { it.name.isNotBlank() }) {
            put("ingredients", UiText(Res.string.validation_add_ingredient))
        }
        if (state.steps.none { it.text.isNotBlank() })
            put("steps", UiText(Res.string.validation_add_step))
    }
}

private fun String.toPickedImage(): PickedImage {
    val trimmed = trim()
    val fileName = trimmed.substringBefore('?').substringAfterLast('/').ifBlank { "cocktail-image" }
    return PickedImage(
        uploadKey = "cocktail-url-${Random.nextLong()}",
        fileName = fileName,
        contentType = "",
        sourceUrl = trimmed,
    )
}

private fun Double.formatInputQuantity(): String = takeIf { it > 0.0 }?.formatNumber().orEmpty()

private fun Double.formatNumber(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString().trimEnd('0').trimEnd('.')
