package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable data class IngredientDto(val id: String, val name: String)

@Serializable data class IngredientMergeRequestDto(val sourceId: String, val targetId: String)

@Serializable data class IngredientUpdateRequestDto(val name: String)

@Serializable
data class RecipeIngredientDto(
    val ingredientId: String? = null,
    val name: String,
    val qty: Double,
    val unit: String,
)
