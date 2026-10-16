package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

/** Recognition facts remain nullable until the user resolves missing information. */
@Serializable
data class RecipePhotoIngredientDto(
    val rawLine: String = "",
    val name: String? = null,
    val qty: Double? = null,
    val unit: String? = null,
    val quantityStatus: String = "unknown",
) {
    fun isComplete(): Boolean =
        !name.isNullOrBlank() &&
            when (quantityStatus) {
                "measured" -> qty != null && qty.isFinite() && qty > 0 && unit != null
                "unquantified" -> qty == null && rawLine.isNotBlank()
                else -> false
            }
}

@Serializable
data class RecipePhotoRecognitionResponseDto(
    val status: String = "unreadable",
    val name: String? = null,
    val time: Int? = null,
    val servings: Int? = null,
    val ingredients: List<RecipePhotoIngredientDto> = emptyList(),
    val steps: List<String> = emptyList(),
    val complete: Boolean = false,
    val confidence: Double? = null,
    val warnings: List<String> = emptyList(),
) {
    fun sanitized(): RecipePhotoRecognitionResponseDto {
        fun String?.bounded(max: Int): String? =
            this?.trim()?.takeIf { it.isNotEmpty() && it.length <= max }
        val safeIngredients =
            ingredients.take(200).map {
                it.copy(
                    rawLine = it.rawLine.trim().take(2000),
                    name = it.name.bounded(2000),
                    qty = it.qty?.takeIf { q -> q.isFinite() && q > 0 },
                    unit = it.unit?.trim()?.takeIf { u -> u.length <= 100 },
                    quantityStatus =
                        it.quantityStatus.takeIf { s ->
                            s in setOf("measured", "unquantified", "unknown")
                        } ?: "unknown",
                )
            }
        val safeSteps = steps.take(200).map { it.trim().take(8000) }
        val safeStatus =
            status.takeIf { it in setOf("single", "multiple", "not_recipe", "unreadable") }
                ?: "unreadable"
        return copy(
            status = safeStatus,
            name = name.bounded(500),
            time = time?.takeIf { it >= 0 },
            servings = servings?.takeIf { it > 0 },
            ingredients = safeIngredients,
            steps = safeSteps,
            confidence = confidence?.takeIf { it.isFinite() && it in 0.0..1.0 },
            complete =
                complete &&
                    ingredients.size <= 200 &&
                    steps.size <= 200 &&
                    ingredients.none {
                        it.rawLine.length > 2000 ||
                            (it.quantityStatus == "unquantified" && it.qty != null)
                    } &&
                    steps.none { it.length > 8000 },
            warnings = warnings.take(30).map { it.take(2000) },
        )
    }

    fun canAutoSave(): Boolean =
        status == "single" &&
            complete &&
            (confidence ?: 0.0) >= 0.85 &&
            warnings.isEmpty() &&
            !name.isNullOrBlank() &&
            time != null &&
            time >= 0 &&
            servings != null &&
            servings > 0 &&
            ingredients.isNotEmpty() &&
            ingredients.all { it.isComplete() } &&
            steps.isNotEmpty() &&
            steps.all { it.isNotBlank() }
}
