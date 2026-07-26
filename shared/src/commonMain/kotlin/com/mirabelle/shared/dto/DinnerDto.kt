package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class DinnerDto(
    val id: String,
    val name: String,
    val servings: Int,
    val notes: String? = null,
    val courses: List<DinnerCourseDto>,
    val freeItems: List<DinnerFreeItemDto> = emptyList(),
)

@Serializable
data class DinnerCourseDto(
    val recipe: RecipeDto,
    val wine: WineDto? = null,
    val wines: List<WineDto> = emptyList(),
    val drinks: List<DrinkDto> = emptyList(),
    val position: Int,
)

@Serializable
data class DinnerFreeItemDto(
    val id: String,
    val name: String,
    val kind: DinnerFreeItemKindDto,
    val position: Int,
)

@Serializable
enum class DinnerFreeItemKindDto {
    Food,
    Drink,
}

@Serializable
data class DinnerMutationDto(
    val id: String = "",
    val name: String,
    val servings: Int,
    val notes: String? = null,
    val courses: List<DinnerCourseMutationDto>,
    val freeItems: List<DinnerFreeItemMutationDto> = emptyList(),
)

@Serializable
data class DinnerCourseMutationDto(
    val recipeId: String,
    val wineId: String? = null,
    val wineIds: List<String> = emptyList(),
    val drinkIds: List<String> = emptyList(),
)

@Serializable
data class DinnerFreeItemMutationDto(val name: String, val kind: DinnerFreeItemKindDto)

@Serializable data class DeleteConflictDto(val error: String, val dinnerNames: List<String>)
