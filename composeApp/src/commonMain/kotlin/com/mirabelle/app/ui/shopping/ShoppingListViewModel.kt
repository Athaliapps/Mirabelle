package com.mirabelle.app.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.ExtraItemDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.usecase.GetCocktailsUseCase
import com.mirabelle.shared.usecase.GetRecipesUseCase
import com.mirabelle.shared.usecase.GetShoppingStateUseCase
import com.mirabelle.shared.usecase.GetWinesUseCase
import com.mirabelle.shared.usecase.MergeShoppingListUseCase
import com.mirabelle.shared.usecase.SaveShoppingStateUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.shopping_error_load
import mirabelle.composeapp.generated.resources.shopping_error_merge
import mirabelle.composeapp.generated.resources.shopping_error_save

class ShoppingListViewModel(
    private val getRecipes: GetRecipesUseCase,
    private val getCocktails: GetCocktailsUseCase,
    private val getWines: GetWinesUseCase,
    private val mergeShoppingList: MergeShoppingListUseCase,
    private val getShoppingState: GetShoppingStateUseCase,
    private val saveShoppingState: SaveShoppingStateUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(ShoppingListUiState())
    val state: StateFlow<ShoppingListUiState> = _state.asStateFlow()
    private var saveWorkerRunning = false
    private var saveRequested = false

    init {
        loadInitialData()
    }

    fun onRecipeToggled(recipeId: String) {
        val current = _state.value
        val isSelected = current.selectedRecipes.any { it.recipeId == recipeId }
        val updated =
            if (isSelected) {
                current.selectedRecipes.filterNot { it.recipeId == recipeId }
            } else {
                val recipe = current.allRecipes.firstOrNull { it.id == recipeId }
                val servings = recipe?.servings?.takeIf { it > 0 } ?: 1
                current.selectedRecipes +
                    SelectedRecipeDto(recipeId = recipeId, servings = servings)
            }
        _state.update { it.copy(selectedRecipes = updated, error = null) }
        mergeAndSave()
    }

    fun onWineToggled(wineId: String) {
        val current = _state.value
        val isSelected = current.selectedWines.any { it.wineId == wineId }
        val updated =
            if (isSelected) {
                current.selectedWines.filterNot { it.wineId == wineId }
            } else {
                current.selectedWines + SelectedWineDto(wineId = wineId, bottles = 1)
            }
        _state.update { it.copy(selectedWines = updated, error = null) }
        mergeAndSave()
    }

    fun onCocktailToggled(cocktailId: String) {
        val current = _state.value
        val isSelected = current.selectedCocktails.any { it.cocktailId == cocktailId }
        val updated =
            if (isSelected) {
                current.selectedCocktails.filterNot { it.cocktailId == cocktailId }
            } else {
                current.selectedCocktails + SelectedCocktailDto(cocktailId = cocktailId)
            }
        _state.update { it.copy(selectedCocktails = updated, error = null) }
        mergeAndSave()
    }

    fun onWineBottlesChanged(wineId: String, bottles: Int) {
        val safeBottles = bottles.coerceAtLeast(1)
        val updated =
            _state.value.selectedWines.map { selection ->
                if (selection.wineId == wineId) selection.copy(bottles = safeBottles) else selection
            }
        _state.update { it.copy(selectedWines = updated, error = null) }
        mergeAndSave()
    }

    fun onRecipeServingsChanged(recipeId: String, servings: Int) {
        val safeServings = servings.coerceAtLeast(1)
        val updated =
            _state.value.selectedRecipes.map { selection ->
                if (selection.recipeId == recipeId) selection.copy(servings = safeServings)
                else selection
            }
        _state.update { it.copy(selectedRecipes = updated, error = null) }
        mergeAndSave()
    }

    fun onModeChanged(mode: ShoppingListModeDto) {
        _state.update { it.copy(mode = mode) }
        saveStateToServer()
    }

    fun onItemChecked(itemKey: String) {
        val current = _state.value.checkedItems
        val updated = if (itemKey in current) current - itemKey else current + itemKey
        _state.update { it.copy(checkedItems = updated) }
        saveStateToServer()
    }

    fun onClearBought() {
        val current = _state.value
        val removedItems =
            current.removedItems + current.checkedItems.flatMap { removalKeysForShoppingKey(it) }
        _state.update {
            it.copy(
                checkedItems = emptySet(),
                removedItems = removedItems,
                extraItems = it.extraItems.filterNot { extra -> extra.checked },
            )
        }
        saveStateToServer()
    }

    fun onClearShoppingList() {
        _state.update {
            it.copy(
                selectedRecipes = emptyList(),
                selectedCocktails = emptyList(),
                selectedWines = emptyList(),
                checkedItems = emptySet(),
                removedItems = emptySet(),
                extraItems = emptyList(),
                mergedList = null,
                isEditingRecipes = false,
                isEditingCocktails = false,
                isEditingWines = false,
                error = null,
            )
        }
        saveStateToServer()
    }

    fun onAddExtra(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return

        _state.update { it.copy(extraItems = it.extraItems + ExtraItemDto(name = trimmed)) }
        saveStateToServer()
    }

    fun onExtraItemChecked(index: Int) {
        val extras = _state.value.extraItems.toMutableList()
        if (index !in extras.indices) return

        val item = extras[index]
        extras[index] = item.copy(checked = !item.checked)
        _state.update { it.copy(extraItems = extras) }
        saveStateToServer()
    }

    fun onToggleEditMode() {
        _state.update { it.copy(isEditingRecipes = !it.isEditingRecipes) }
    }

    fun onToggleCocktailEditMode() {
        _state.update { it.copy(isEditingCocktails = !it.isEditingCocktails) }
    }

    fun onToggleWineEditMode() {
        _state.update { it.copy(isEditingWines = !it.isEditingWines) }
    }

    fun retry() {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val allRecipes = getRecipes()
                val allCocktails = getCocktails()
                val allWines = getWines()
                val savedState = getShoppingState()
                val selectedRecipes = savedState.selectedRecipes
                val selectedCocktails = savedState.selectedCocktails
                val selectedWines = savedState.selectedWines
                val merged =
                    if (
                        selectedRecipes.isEmpty() &&
                            selectedCocktails.isEmpty() &&
                            selectedWines.isEmpty()
                    ) {
                        null
                    } else {
                        mergeShoppingList(selectedRecipes, selectedCocktails, selectedWines)
                    }

                _state.update {
                    it.copy(
                        allRecipes = allRecipes,
                        allCocktails = allCocktails,
                        allWines = allWines,
                        selectedRecipes = selectedRecipes,
                        selectedCocktails = selectedCocktails,
                        selectedWines = selectedWines,
                        mode = savedState.mode,
                        checkedItems = savedState.checkedItems,
                        removedItems = savedState.removedItems,
                        extraItems = savedState.extraItems,
                        mergedList = merged,
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.shopping_error_load, e.message),
                    )
                }
            }
        }
    }

    private fun mergeAndSave() {
        viewModelScope.launch {
            try {
                val current = _state.value
                val merged =
                    if (
                        current.selectedRecipes.isEmpty() &&
                            current.selectedCocktails.isEmpty() &&
                            current.selectedWines.isEmpty()
                    ) {
                        null
                    } else {
                        mergeShoppingList(
                            current.selectedRecipes,
                            current.selectedCocktails,
                            current.selectedWines,
                        )
                    }
                _state.update { it.copy(mergedList = merged, error = null) }
                saveStateToServer()
            } catch (e: Exception) {
                _state.update {
                    it.copy(error = UiText(Res.string.shopping_error_merge, e.message))
                }
            }
        }
    }

    private fun saveStateToServer() {
        saveRequested = true
        if (saveWorkerRunning) return
        saveWorkerRunning = true
        viewModelScope.launch {
            try {
                while (saveRequested) {
                    saveRequested = false
                    try {
                        saveShoppingState(_state.value.toShoppingStateDto())
                    } catch (e: Exception) {
                        _state.update {
                            it.copy(error = UiText(Res.string.shopping_error_save, e.message))
                        }
                    }
                }
            } finally {
                saveWorkerRunning = false
                if (saveRequested) saveStateToServer()
            }
        }
    }

    private fun ShoppingListUiState.toShoppingStateDto(): ShoppingStateDto =
        ShoppingStateDto(
            selectedRecipes = selectedRecipes,
            selectedCocktails = selectedCocktails,
            selectedWines = selectedWines,
            mode = mode,
            checkedItems = checkedItems,
            removedItems = removedItems,
            extraItems = extraItems,
        )
}

fun shoppingItemKey(name: String, unit: String, scope: String): String =
    "ingredient|$scope|${name.trim().lowercase()}|${unit.trim()}"

fun shoppingWineKey(wineId: String): String = "wine|$wineId"

fun shoppingIngredientRemovalKey(name: String, unit: String): String =
    "ingredient|removed|${name.trim().lowercase()}|${unit.trim()}"

fun isShoppingItemRemoved(
    name: String,
    unit: String,
    scope: String,
    removedItems: Set<String>,
): Boolean =
    shoppingItemKey(name, unit, scope) in removedItems ||
        shoppingIngredientRemovalKey(name, unit) in removedItems

private fun removalKeysForShoppingKey(key: String): Set<String> {
    val parts = key.split("|")
    return when {
        parts.size >= 4 && parts[0] == "ingredient" ->
            setOf(key, shoppingIngredientRemovalKey(name = parts[2], unit = parts[3]))
        parts.size >= 2 && parts[0] == "wine" -> setOf(key)
        else -> setOf(key)
    }
}
