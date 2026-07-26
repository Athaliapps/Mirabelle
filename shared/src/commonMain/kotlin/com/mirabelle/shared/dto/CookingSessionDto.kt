package com.mirabelle.shared.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CookingSessionDto(
    val id: String,
    val source: CookingSessionSourceDto,
    val servings: Int,
    val recipeSessions: List<CookingRecipeSessionDto>,
    val activeRecipeIndex: Int,
    val activeStepIndex: Int,
    val startedAt: String,
    val updatedAt: String,
    val completedAt: String? = null,
)

@Serializable
sealed interface CookingSessionSourceDto {
    @Serializable
    @SerialName("recipe")
    data class Recipe(val recipeId: String) : CookingSessionSourceDto

    @Serializable
    @SerialName("dinner")
    data class Dinner(val dinnerId: String) : CookingSessionSourceDto
}

@Serializable
data class CookingRecipeSessionDto(
    val recipeId: String,
    val recipeName: String,
    val coursePosition: Int? = null,
    val servings: Int,
    val checkedIngredients: Set<String> = emptySet(),
    val completedSteps: Set<Int> = emptySet(),
    val timers: List<CookingTimerDto> = emptyList(),
    val pairedWineIds: List<String> = emptyList(),
    val pairedDrinkIds: List<String> = emptyList(),
)

@Serializable
data class CookingTimerDto(
    val id: String,
    val recipeId: String,
    val stepIndex: Int,
    val label: String,
    val durationSeconds: Int,
    val remainingSeconds: Int,
    val status: CookingTimerStatusDto = CookingTimerStatusDto.Pending,
    val startedAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
enum class CookingTimerStatusDto {
    Pending,
    Running,
    Paused,
    Completed,
}

@Serializable
data class StartCookingSessionRequestDto(val source: CookingSessionSourceDto, val servings: Int)

@Serializable
data class UpdateCookingProgressRequestDto(
    val activeRecipeIndex: Int,
    val activeStepIndex: Int,
    val checkedIngredients: Map<String, Set<String>> = emptyMap(),
    val completedSteps: Map<String, Set<Int>> = emptyMap(),
    val timers: List<CookingTimerDto> = emptyList(),
    val completedAt: String? = null,
)
