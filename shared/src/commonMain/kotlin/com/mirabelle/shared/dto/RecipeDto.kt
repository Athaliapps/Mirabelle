package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class RecipeDto(
    val id: String,
    val name: String,
    val time: Int,
    val servings: Int,
    val rating: Int? = null,
    val image: ImageDto? = null,
    val winePairingNotes: String = "",
    val sourceUrl: String? = null,
    val imageSourceUrl: String? = null,
    val imageOriginalUrl: String? = null,
    val ingredients: List<RecipeIngredientDto>,
    val steps: List<RecipeStepDto>,
)

@Serializable data class RecipeStepDto(val text: String, val images: List<ImageDto> = emptyList())

@Serializable
data class RecipeMutationDto(
    val id: String = "",
    val name: String,
    val time: Int,
    val servings: Int,
    val rating: Int? = null,
    val image: ImageRefDto? = null,
    val winePairingNotes: String = "",
    val sourceUrl: String? = null,
    val imageSourceUrl: String? = null,
    val imageOriginalUrl: String? = null,
    val ingredients: List<RecipeIngredientDto>,
    val steps: List<RecipeStepMutationDto>,
    val importedCover: RecipeImageCandidateDto? = null,
)

@Serializable
data class RecipeStepMutationDto(val text: String, val images: List<ImageRefDto> = emptyList())

@Serializable data class RecipeImportRequestDto(val url: String)

@Serializable data class RecipeWinePairingNotesDto(val notes: String = "")

@Serializable data class RecipeWinePairingRequestDto(val language: String = "en")
