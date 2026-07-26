package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.RecipeIngredientDto

class ScaleIngredientsUseCase {

    data class ScaledIngredient(val formattedQty: String, val unit: String, val name: String)

    operator fun invoke(
        ingredients: List<RecipeIngredientDto>,
        baseServings: Int,
        currentServings: Int,
    ): List<ScaledIngredient> {
        val ratio = currentServings.toDouble() / baseServings.toDouble()

        return ingredients.map { ing ->
            val scaledQty = ing.qty * ratio
            ScaledIngredient(
                formattedQty = formatQuantity(scaledQty),
                unit = ing.unit,
                name = ing.name,
            )
        }
    }

    companion object {
        fun formatQuantity(value: Double): String {
            if (value == 0.0) return "0"

            val rounded = kotlin.math.round(value * 100) / 100
            return when {
                rounded == rounded.toInt().toDouble() -> rounded.toInt().toString()
                rounded * 10 == (rounded * 10).toInt().toDouble() -> rounded.toString().dropLast(2)
                else -> rounded.toString()
            }
        }
    }
}
