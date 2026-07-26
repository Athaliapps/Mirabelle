package com.mirabelle.app.ui.dinners

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.DinnerCourseMutationDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.DinnerFreeItemMutationDto
import com.mirabelle.shared.dto.DinnerMutationDto
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.usecase.CreateDinnerUseCase
import com.mirabelle.shared.usecase.DeleteDinnerUseCase
import com.mirabelle.shared.usecase.GetDinnerDetailUseCase
import com.mirabelle.shared.usecase.GetDrinksUseCase
import com.mirabelle.shared.usecase.GetRecipesUseCase
import com.mirabelle.shared.usecase.GetWinesUseCase
import com.mirabelle.shared.usecase.UpdateDinnerUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.dinner_error_delete
import mirabelle.composeapp.generated.resources.dinner_error_load_one
import mirabelle.composeapp.generated.resources.dinner_error_save
import mirabelle.composeapp.generated.resources.validation_enter_servings
import mirabelle.composeapp.generated.resources.validation_name_required
import mirabelle.composeapp.generated.resources.validation_pick_at_least_one_recipe

data class DinnerFormState(
    val name: String = "",
    val servings: String = "4",
    val notes: String = "",
    val courses: List<EditableCourse> = emptyList(),
    val freeItems: List<EditableFreeItem> = emptyList(),
    val allRecipes: List<RecipeDto> = emptyList(),
    val allWines: List<WineDto> = emptyList(),
    val allDrinks: List<DrinkDto> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val validationErrors: Map<String, UiText> = emptyMap(),
    val error: UiText? = null,
)

data class EditableCourse(
    val recipeId: String,
    val wineIds: List<String> = emptyList(),
    val drinkIds: List<String> = emptyList(),
)

data class EditableFreeItem(val name: String, val kind: DinnerFreeItemKindDto)

class DinnerFormViewModel(
    private val dinnerId: String?,
    private val getDinnerDetail: GetDinnerDetailUseCase,
    private val createDinner: CreateDinnerUseCase,
    private val updateDinner: UpdateDinnerUseCase,
    private val deleteDinner: DeleteDinnerUseCase,
    private val getRecipes: GetRecipesUseCase,
    private val getWines: GetWinesUseCase,
    private val getDrinks: GetDrinksUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DinnerFormState(isLoading = dinnerId != null))
    val state: StateFlow<DinnerFormState> = _state.asStateFlow()

    init {
        load()
    }

    fun reload() {
        load()
    }

    fun markSavedHandled() {
        _state.update { it.copy(saved = false) }
    }

    fun markDeletedHandled() {
        _state.update { it.copy(deleted = false) }
    }

    fun updateName(value: String) = _state.update { it.copy(name = value) }

    fun updateServings(value: String) =
        _state.update { it.copy(servings = value.filter(Char::isDigit)) }

    fun updateNotes(value: String) = _state.update { it.copy(notes = value) }

    fun addCourse(recipeId: String) {
        _state.update { it.copy(courses = it.courses + EditableCourse(recipeId = recipeId)) }
    }

    fun addFreeItem(name: String, kind: DinnerFreeItemKindDto) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        _state.update { it.copy(freeItems = it.freeItems + EditableFreeItem(trimmed, kind)) }
    }

    fun removeFreeItem(index: Int) {
        _state.update { it.copy(freeItems = it.freeItems.filterIndexed { i, _ -> i != index }) }
    }

    fun toggleWineForCourse(index: Int, wineId: String) {
        _state.update {
            it.copy(
                courses =
                    it.courses.mapIndexed { i, course ->
                        if (i == index) {
                            course.copy(wineIds = course.wineIds.toggle(wineId))
                        } else {
                            course
                        }
                    }
            )
        }
    }

    fun removeWineFromCourse(index: Int, wineId: String) {
        _state.update {
            it.copy(
                courses =
                    it.courses.mapIndexed { i, course ->
                        if (i == index) {
                            course.copy(wineIds = course.wineIds.filterNot { id -> id == wineId })
                        } else {
                            course
                        }
                    }
            )
        }
    }

    fun toggleDrinkForCourse(index: Int, drinkId: String) {
        _state.update {
            it.copy(
                courses =
                    it.courses.mapIndexed { i, course ->
                        if (i == index) {
                            course.copy(drinkIds = course.drinkIds.toggle(drinkId))
                        } else {
                            course
                        }
                    }
            )
        }
    }

    fun removeDrinkFromCourse(index: Int, drinkId: String) {
        _state.update {
            it.copy(
                courses =
                    it.courses.mapIndexed { i, course ->
                        if (i == index) {
                            course.copy(
                                drinkIds = course.drinkIds.filterNot { id -> id == drinkId }
                            )
                        } else {
                            course
                        }
                    }
            )
        }
    }

    fun removeCourse(index: Int) {
        _state.update { it.copy(courses = it.courses.filterIndexed { i, _ -> i != index }) }
    }

    fun moveCourseUp(index: Int) {
        if (index <= 0) return
        _state.update {
            val list = it.courses.toMutableList()
            val item = list.removeAt(index)
            list.add(index - 1, item)
            it.copy(courses = list)
        }
    }

    fun moveCourseDown(index: Int) {
        _state.update {
            if (index >= it.courses.size - 1) return@update it
            val list = it.courses.toMutableList()
            val item = list.removeAt(index)
            list.add(index + 1, item)
            it.copy(courses = list)
        }
    }

    fun save() {
        val current = _state.value
        val errors = validate(current)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(validationErrors = errors) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, validationErrors = emptyMap()) }
            try {
                val dto =
                    DinnerMutationDto(
                        id = dinnerId.orEmpty(),
                        name = current.name.trim(),
                        servings = current.servings.toIntOrNull() ?: 0,
                        notes = current.notes.trim().ifBlank { null },
                        courses =
                            current.courses.map { course ->
                                DinnerCourseMutationDto(
                                    recipeId = course.recipeId,
                                    wineId = course.wineIds.firstOrNull(),
                                    wineIds = course.wineIds,
                                    drinkIds = course.drinkIds,
                                )
                            },
                        freeItems =
                            current.freeItems.map { item ->
                                DinnerFreeItemMutationDto(name = item.name, kind = item.kind)
                            },
                    )
                if (dinnerId == null) createDinner(dto) else updateDinner(dinnerId, dto)
                _state.update { it.copy(isSaving = false, saved = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.dinner_error_save, e.message),
                    )
                }
            }
        }
    }

    fun delete() {
        val id = dinnerId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                deleteDinner(id)
                _state.update { it.copy(isSaving = false, deleted = true) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.dinner_error_delete, e.message),
                    )
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val recipes = getRecipes()
                val wines = getWines()
                val drinks = getDrinks()
                if (dinnerId == null) {
                    _state.update {
                        DinnerFormState(
                            allRecipes = recipes,
                            allWines = wines,
                            allDrinks = drinks,
                            isLoading = false,
                        )
                    }
                    return@launch
                }
                val dinner = getDinnerDetail(dinnerId)
                _state.update {
                    it.copy(
                        name = dinner.name,
                        servings = dinner.servings.toString(),
                        notes = dinner.notes.orEmpty(),
                        courses =
                            dinner.courses.map { course ->
                                EditableCourse(
                                    recipeId = course.recipe.id,
                                    wineIds =
                                        (course.wines.map { wine -> wine.id } +
                                                listOfNotNull(course.wine?.id))
                                            .distinct(),
                                    drinkIds = course.drinks.map { drink -> drink.id }.distinct(),
                                )
                            },
                        freeItems =
                            dinner.freeItems.map { item ->
                                EditableFreeItem(name = item.name, kind = item.kind)
                            },
                        allRecipes = recipes,
                        allWines = wines,
                        allDrinks = drinks,
                        isLoading = false,
                    )
                }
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

    private fun validate(state: DinnerFormState): Map<String, UiText> {
        val errors = mutableMapOf<String, UiText>()
        if (state.name.isBlank()) errors["name"] = UiText(Res.string.validation_name_required)
        if ((state.servings.toIntOrNull() ?: 0) <= 0)
            errors["servings"] = UiText(Res.string.validation_enter_servings)
        if (state.courses.isEmpty() && state.freeItems.none { it.name.isNotBlank() })
            errors["courses"] = UiText(Res.string.validation_pick_at_least_one_recipe)
        return errors
    }

    private fun List<String>.toggle(value: String): List<String> =
        if (value in this) filterNot { it == value } else this + value
}
