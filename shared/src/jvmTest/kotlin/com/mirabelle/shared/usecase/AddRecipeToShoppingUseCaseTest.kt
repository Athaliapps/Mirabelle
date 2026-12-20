package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RecipeIngredientDto
import com.mirabelle.shared.dto.RecipeStepDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.repository.ShoppingRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking

class AddRecipeToShoppingUseCaseTest {
    private val recipe =
        RecipeDto(
            id = "recipe-1",
            name = "Soup",
            time = 15,
            servings = 2,
            ingredients = listOf(RecipeIngredientDto(name = "Carrot", qty = 2.0, unit = "pcs")),
            steps = listOf(RecipeStepDto(text = "Cook")),
        )

    @Test
    fun addsRecipeAndKeepsExistingShoppingState() = runBlocking {
        val initial =
            ShoppingStateDto(
                selectedRecipes = listOf(SelectedRecipeDto("recipe-2", 4)),
                selectedWines = listOf(SelectedWineDto("wine-1", 2)),
                mode = ShoppingListModeDto.PerRecipe,
                checkedItems = setOf("carrot"),
            )
        val repository = FakeShoppingRepository(initial)

        AddRecipeToShoppingUseCase(repository)(recipe, 3)

        assertEquals(
            listOf(SelectedRecipeDto("recipe-2", 4), SelectedRecipeDto("recipe-1", 3)),
            repository.state.selectedRecipes,
        )
        assertEquals(initial.selectedWines, repository.state.selectedWines)
        assertEquals(initial.mode, repository.state.mode)
        assertEquals(initial.checkedItems, repository.state.checkedItems)
        assertEquals(1, repository.saveCalls)
    }

    @Test
    fun changesServingsWithoutAddingRecipeTwice() = runBlocking {
        val repository =
            FakeShoppingRepository(
                ShoppingStateDto(selectedRecipes = listOf(SelectedRecipeDto("recipe-1", 2)))
            )

        AddRecipeToShoppingUseCase(repository)(recipe, 6)

        assertEquals(listOf(SelectedRecipeDto("recipe-1", 6)), repository.state.selectedRecipes)
        assertEquals(1, repository.saveCalls)
    }

    @Test
    fun usesOneServingWhenRequestedCountIsInvalid() = runBlocking {
        val repository = FakeShoppingRepository()

        AddRecipeToShoppingUseCase(repository)(recipe, 0)

        assertEquals(listOf(SelectedRecipeDto("recipe-1", 1)), repository.state.selectedRecipes)
    }

    @Test
    fun reportsSaveFailureWithoutChangingStoredState() = runBlocking {
        val initial = ShoppingStateDto(selectedRecipes = listOf(SelectedRecipeDto("recipe-2", 4)))
        val repository = FakeShoppingRepository(initial, failSave = true)

        assertFailsWith<IllegalStateException> { AddRecipeToShoppingUseCase(repository)(recipe, 2) }

        assertEquals(initial, repository.state)
        assertEquals(1, repository.saveCalls)
    }

    private class FakeShoppingRepository(
        var state: ShoppingStateDto = ShoppingStateDto(),
        private val failSave: Boolean = false,
    ) : ShoppingRepository {
        var saveCalls = 0

        override suspend fun getState(): ShoppingStateDto = state

        override suspend fun saveState(state: ShoppingStateDto): ShoppingStateDto {
            saveCalls++
            if (failSave) throw IllegalStateException("Save failed")
            this.state = state
            return state
        }

        override suspend fun mergeSelections(
            recipes: List<SelectedRecipeDto>,
            cocktails: List<SelectedCocktailDto>,
            wines: List<SelectedWineDto>,
        ): MergedShoppingListDto = error("Merge is not part of this test")
    }
}
