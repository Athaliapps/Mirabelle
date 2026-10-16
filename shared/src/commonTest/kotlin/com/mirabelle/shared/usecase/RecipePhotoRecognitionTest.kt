package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.*
import kotlin.test.*

class RecipePhotoRecognitionTest {
    private val ingredient =
        RecipePhotoIngredientDto("1/2 cup flour", "flour", 0.5, "cup", "measured")
    private val complete =
        RecipePhotoRecognitionResponseDto(
            status = "single",
            name = "Cake",
            time = 30,
            servings = 4,
            ingredients = listOf(ingredient),
            steps = listOf("Bake at 180°C."),
            complete = true,
            confidence = 0.95,
        )

    @Test
    fun completeRecipeAndExplicitUnquantifiedIngredientCanSave() {
        assertTrue(complete.sanitized().canAutoSave())
        assertTrue(
            complete
                .copy(
                    ingredients =
                        listOf(
                            ingredient,
                            RecipePhotoIngredientDto(
                                "salt to taste",
                                "salt to taste",
                                null,
                                "",
                                "unquantified",
                            ),
                        )
                )
                .sanitized()
                .canAutoSave()
        )
    }

    @Test
    fun missingOrUncertainFactsNeverAutomaticallySave() {
        val unsafe =
            listOf(
                complete.copy(time = null),
                complete.copy(servings = null),
                complete.copy(servings = 0),
                complete.copy(name = null),
                complete.copy(steps = emptyList()),
                complete.copy(steps = listOf("")),
                complete.copy(complete = false),
                complete.copy(confidence = 0.849),
                complete.copy(confidence = Double.NaN),
                complete.copy(warnings = listOf("Cropped instructions")),
                complete.copy(status = "multiple"),
                complete.copy(status = "not_recipe"),
                complete.copy(status = "unreadable"),
                complete.copy(ingredients = listOf(ingredient.copy(qty = null))),
                complete.copy(ingredients = listOf(ingredient.copy(qty = -1.0))),
                complete.copy(
                    ingredients = listOf(ingredient.copy(qty = Double.POSITIVE_INFINITY))
                ),
                complete.copy(ingredients = listOf(ingredient.copy(quantityStatus = "unknown"))),
                complete.copy(
                    ingredients = listOf(ingredient.copy(quantityStatus = "unquantified"))
                ),
            )
        unsafe.forEach { assertFalse(it.sanitized().canAutoSave(), it.toString()) }
        assertNull(complete.copy(time = null).sanitized().time)
        assertNull(
            complete
                .copy(ingredients = listOf(ingredient.copy(qty = null)))
                .sanitized()
                .ingredients
                .single()
                .qty
        )
    }

    @Test
    fun sanitizationCannotHideTruncationOrInventConfidence() {
        assertFalse(complete.copy(steps = listOf("x".repeat(8001))).sanitized().canAutoSave())
        assertFalse(complete.copy(ingredients = List(201) { ingredient }).sanitized().canAutoSave())
        assertFalse(complete.copy(confidence = 2.0).sanitized().canAutoSave())
    }

    @Test
    fun scannedFractionsRemainUsableWhenScalingServings() {
        val scaled =
            ScaleIngredientsUseCase()(listOf(RecipeIngredientDto(null, "flour", 0.5, "cup")), 4, 4)
        assertEquals("0.5", scaled.single().formattedQty)
        assertEquals(
            "1.5",
            ScaleIngredientsUseCase()(listOf(RecipeIngredientDto(null, "milk", 1.5, "l")), 2, 2)
                .single()
                .formattedQty,
        )
    }
}
