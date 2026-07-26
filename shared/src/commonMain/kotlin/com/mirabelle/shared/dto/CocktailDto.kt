package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class CocktailDto(
    val id: String = "",
    val name: String,
    val description: String = "",
    val rating: Int? = null,
    val notes: String = "",
    val image: ImageDto? = null,
    val ingredients: List<CocktailIngredientDto> = emptyList(),
    val steps: List<CocktailStepDto> = emptyList(),
)

@Serializable
data class CocktailMutationDto(
    val id: String = "",
    val name: String,
    val description: String = "",
    val rating: Int? = null,
    val notes: String = "",
    val image: ImageRefDto? = null,
    val ingredients: List<CocktailIngredientDto> = emptyList(),
    val steps: List<CocktailStepDto> = emptyList(),
)

@Serializable
data class CocktailIngredientDto(val name: String, val qty: Double = 0.0, val unit: String = "")

@Serializable data class CocktailStepDto(val text: String)

@Serializable data class CocktailImportRequestDto(val url: String)

@Serializable
data class CocktailImportResultDto(val cocktail: CocktailMutationDto, val imageUrl: String? = null)

fun CocktailDto.toMutationDto(): CocktailMutationDto =
    CocktailMutationDto(
        id = id,
        name = name,
        description = description,
        rating = rating,
        notes = notes,
        image = image?.let { ImageRefDto(imageId = it.id) },
        ingredients = ingredients,
        steps = steps,
    )
