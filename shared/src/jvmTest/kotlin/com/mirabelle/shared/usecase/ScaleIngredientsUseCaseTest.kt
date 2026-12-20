package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.RecipeIngredientDto
import kotlin.test.Test
import kotlin.test.assertEquals

class ScaleIngredientsUseCaseTest {
    @Test
    fun scalesQuantitiesForMoreServingsAndKeepsLabels() {
        val ingredients =
            listOf(
                RecipeIngredientDto(name = "Flour", qty = 1.5, unit = "cups"),
                RecipeIngredientDto(name = "Egg", qty = 2.0, unit = "pcs"),
            )

        val result = ScaleIngredientsUseCase()(ingredients, baseServings = 2, currentServings = 3)

        assertEquals(listOf("2.25", "3"), result.map { it.formattedQty })
        assertEquals(listOf("Flour", "Egg"), result.map { it.name })
        assertEquals(listOf("cups", "pcs"), result.map { it.unit })
    }

    @Test
    fun scalesQuantitiesForFewerServings() {
        val ingredients = listOf(RecipeIngredientDto(name = "Milk", qty = 2.0, unit = "l"))

        val result = ScaleIngredientsUseCase()(ingredients, baseServings = 4, currentServings = 1)

        assertEquals("0.5", result.single().formattedQty)
    }

    @Test
    fun formatsSmallAmountsToTwoDecimalPlaces() {
        val ingredients = listOf(RecipeIngredientDto(name = "Salt", qty = 1.0, unit = "tsp"))

        val result = ScaleIngredientsUseCase()(ingredients, baseServings = 3, currentServings = 1)

        assertEquals("0.33", result.single().formattedQty)
    }
}
