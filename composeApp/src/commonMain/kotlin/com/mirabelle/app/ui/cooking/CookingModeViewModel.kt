package com.mirabelle.app.ui.cooking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.CookingSessionDto
import com.mirabelle.shared.dto.CookingSessionSourceDto
import com.mirabelle.shared.dto.CookingTimerDto
import com.mirabelle.shared.dto.CookingTimerStatusDto
import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DinnerFreeItemKindDto
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import com.mirabelle.shared.usecase.GetDinnerDetailUseCase
import com.mirabelle.shared.usecase.GetRecipeDetailUseCase
import com.mirabelle.shared.usecase.ScaleIngredientsUseCase
import com.mirabelle.shared.usecase.StartCookingSessionUseCase
import com.mirabelle.shared.usecase.UpdateCookingProgressUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.cooking_error_load
import mirabelle.composeapp.generated.resources.cooking_error_save

data class CookingModeUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val recipes: List<CookingRecipeUiModel> = emptyList(),
    val extras: List<CookingExtraUiModel> = emptyList(),
    val activeRecipeIndex: Int = 0,
    val activeStepIndex: Int = 0,
    val completedAt: String? = null,
    val error: UiText? = null,
)

data class CookingRecipeUiModel(
    val recipeId: String,
    val recipeName: String,
    val coursePosition: Int? = null,
    val servings: Int,
    val ingredients: List<CookingIngredientUiModel>,
    val steps: List<CookingStepUiModel>,
    val pairingLabels: List<String> = emptyList(),
)

data class CookingIngredientUiModel(
    val id: String,
    val name: String,
    val quantity: String,
    val checked: Boolean,
)

data class CookingStepUiModel(
    val index: Int,
    val text: String,
    val completed: Boolean,
    val images: List<ImageDto> = emptyList(),
    val timers: List<CookingTimerDto>,
)

data class CookingExtraUiModel(val name: String, val kind: DinnerFreeItemKindDto)

class CookingModeViewModel(
    private val source: CookingSessionSourceDto,
    private val requestedServings: Int,
    private val getRecipeDetail: GetRecipeDetailUseCase,
    private val getDinnerDetail: GetDinnerDetailUseCase,
    private val startCookingSession: StartCookingSessionUseCase,
    private val updateCookingProgress: UpdateCookingProgressUseCase,
    private val scaleIngredients: ScaleIngredientsUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(CookingModeUiState())
    val state: StateFlow<CookingModeUiState> = _state.asStateFlow()

    private var session: CookingSessionDto? = null
    private var recipesById: Map<String, RecipeDto> = emptyMap()
    private var dinner: DinnerDto? = null
    private var tickerJob: Job? = null

    init {
        load()
    }

    override fun onCleared() {
        tickerJob?.cancel()
        persistCurrentProgress()
        super.onCleared()
    }

    fun retry() {
        load()
    }

    fun selectRecipe(index: Int) {
        val recipes = _state.value.recipes
        if (index !in recipes.indices) return
        _state.update { it.copy(activeRecipeIndex = index, activeStepIndex = 0) }
        persistCurrentProgress()
    }

    fun previousStep() {
        val state = _state.value
        if (state.activeStepIndex > 0) {
            _state.update { it.copy(activeStepIndex = it.activeStepIndex - 1) }
            persistCurrentProgress()
        }
    }

    fun nextStep() {
        val state = _state.value
        val stepCount = state.activeRecipe()?.steps?.size ?: return
        if (state.activeStepIndex < stepCount - 1) {
            _state.update { it.copy(activeStepIndex = it.activeStepIndex + 1) }
            persistCurrentProgress()
        } else if (state.activeRecipeIndex < state.recipes.lastIndex) {
            _state.update {
                it.copy(activeRecipeIndex = it.activeRecipeIndex + 1, activeStepIndex = 0)
            }
            persistCurrentProgress()
        }
    }

    fun toggleIngredient(recipeId: String, ingredientId: String) {
        _state.update { state ->
            state.copy(
                recipes =
                    state.recipes.map { recipe ->
                        if (recipe.recipeId != recipeId) {
                            recipe
                        } else {
                            recipe.copy(
                                ingredients =
                                    recipe.ingredients.map { ingredient ->
                                        if (ingredient.id == ingredientId) {
                                            ingredient.copy(checked = !ingredient.checked)
                                        } else {
                                            ingredient
                                        }
                                    }
                            )
                        }
                    }
            )
        }
        persistCurrentProgress()
    }

    fun startTimer(timerId: String) {
        updateTimer(timerId) { timer -> timer.copy(status = CookingTimerStatusDto.Running) }
    }

    fun pauseTimer(timerId: String) {
        updateTimer(timerId) { timer -> timer.copy(status = CookingTimerStatusDto.Paused) }
    }

    fun resetTimer(timerId: String) {
        updateTimer(timerId) { timer ->
            timer.copy(
                status = CookingTimerStatusDto.Pending,
                remainingSeconds = timer.durationSeconds,
                startedAt = null,
                updatedAt = null,
            )
        }
    }

    fun completeTimer(timerId: String) {
        updateTimer(timerId) { timer ->
            timer.copy(status = CookingTimerStatusDto.Completed, remainingSeconds = 0)
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val servings =
                    when (source) {
                        is CookingSessionSourceDto.Recipe -> {
                            val recipe = getRecipeDetail(source.recipeId)
                            recipesById = mapOf(recipe.id to recipe)
                            dinner = null
                            requestedServings.coerceAtLeast(1)
                        }
                        is CookingSessionSourceDto.Dinner -> {
                            val loadedDinner = getDinnerDetail(source.dinnerId)
                            dinner = loadedDinner
                            recipesById =
                                loadedDinner.courses.associate { course ->
                                    course.recipe.id to course.recipe
                                }
                            loadedDinner.servings.coerceAtLeast(1)
                        }
                    }
                applySession(startCookingSession(source, servings))
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiText(Res.string.cooking_error_load, e.message),
                    )
                }
            }
        }
    }

    private fun updateTimer(timerId: String, transform: (CookingTimerDto) -> CookingTimerDto) {
        _state.update { state ->
            state.copy(
                recipes =
                    state.recipes.map { recipe ->
                        recipe.copy(
                            steps =
                                recipe.steps.map { step ->
                                    step.copy(
                                        timers =
                                            step.timers.map { timer ->
                                                if (timer.id == timerId) transform(timer) else timer
                                            }
                                    )
                                }
                        )
                    }
            )
        }
        maybeStartTicker()
        persistCurrentProgress()
    }

    private fun persistCurrentProgress() {
        val currentSession = session ?: return
        val currentState = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val updated =
                    updateCookingProgress(
                        currentSession.id,
                        currentState.toProgressRequest(completedAt = currentState.completedAt),
                    )
                applySession(updated)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = UiText(Res.string.cooking_error_save, e.message),
                    )
                }
            }
        }
    }

    private fun applySession(updated: CookingSessionDto) {
        session = updated
        val extras =
            dinner
                ?.freeItems
                ?.sortedBy { it.position }
                ?.map { CookingExtraUiModel(name = it.name, kind = it.kind) }
                .orEmpty()
        _state.update {
            CookingModeUiState(
                isLoading = false,
                isSaving = false,
                title = titleFor(updated),
                subtitle = subtitleFor(updated),
                recipes =
                    updated.recipeSessions.mapNotNull { recipeSession ->
                        val recipe = recipesById[recipeSession.recipeId] ?: return@mapNotNull null
                        val course =
                            dinner?.courses?.firstOrNull {
                                it.recipe.id == recipe.id &&
                                    it.position == recipeSession.coursePosition
                            }
                        val scaled =
                            scaleIngredients(
                                recipe.ingredients,
                                recipe.servings,
                                recipeSession.servings,
                            )
                        CookingRecipeUiModel(
                            recipeId = recipe.id,
                            recipeName = recipe.name,
                            coursePosition = recipeSession.coursePosition,
                            servings = recipeSession.servings,
                            ingredients =
                                scaled.mapIndexed { index, ingredient ->
                                    val id = ingredientKey(recipe.id, index)
                                    CookingIngredientUiModel(
                                        id = id,
                                        name = ingredient.name,
                                        quantity = ingredient.displayQuantity(),
                                        checked = id in recipeSession.checkedIngredients,
                                    )
                                },
                            steps =
                                recipe.steps.mapIndexed { index, step ->
                                    CookingStepUiModel(
                                        index = index,
                                        text = step.text,
                                        completed = index in recipeSession.completedSteps,
                                        images = step.images,
                                        timers =
                                            recipeSession.timers.filter { it.stepIndex == index },
                                    )
                                },
                            pairingLabels = course.pairingLabels(),
                        )
                    },
                extras = extras,
                activeRecipeIndex = updated.activeRecipeIndex,
                activeStepIndex = updated.activeStepIndex,
                completedAt = updated.completedAt,
            )
        }
        maybeStartTicker()
    }

    private fun maybeStartTicker() {
        tickerJob?.cancel()
        if (!_state.value.hasRunningTimers()) return
        tickerJob =
            viewModelScope.launch {
                while (_state.value.hasRunningTimers()) {
                    delay(1_000)
                    var completedTimer = false
                    _state.update { state ->
                        state.copy(
                            recipes =
                                state.recipes.map { recipe ->
                                    recipe.copy(
                                        steps =
                                            recipe.steps.map { step ->
                                                step.copy(
                                                    timers =
                                                        step.timers.map { timer ->
                                                            if (
                                                                timer.status !=
                                                                    CookingTimerStatusDto.Running
                                                            ) {
                                                                timer
                                                            } else {
                                                                val remaining =
                                                                    (timer.remainingSeconds - 1)
                                                                        .coerceAtLeast(0)
                                                                if (remaining == 0) {
                                                                    completedTimer = true
                                                                    timer.copy(
                                                                        remainingSeconds = 0,
                                                                        status =
                                                                            CookingTimerStatusDto
                                                                                .Completed,
                                                                    )
                                                                } else {
                                                                    timer.copy(
                                                                        remainingSeconds = remaining
                                                                    )
                                                                }
                                                            }
                                                        }
                                                )
                                            }
                                    )
                                }
                        )
                    }
                    if (completedTimer) persistCurrentProgress()
                }
            }
    }

    private fun CookingModeUiState.toProgressRequest(
        completedAt: String?
    ): UpdateCookingProgressRequestDto =
        UpdateCookingProgressRequestDto(
            activeRecipeIndex = activeRecipeIndex,
            activeStepIndex = activeStepIndex,
            checkedIngredients =
                recipes.associate { recipe ->
                    recipe.recipeId to
                        recipe.ingredients.filter { it.checked }.map { it.id }.toSet()
                },
            completedSteps =
                recipes.associate { recipe ->
                    recipe.recipeId to recipe.steps.filter { it.completed }.map { it.index }.toSet()
                },
            timers = recipes.flatMap { recipe -> recipe.steps.flatMap { it.timers } },
            completedAt = completedAt,
        )

    private fun titleFor(session: CookingSessionDto): String =
        when (session.source) {
            is CookingSessionSourceDto.Recipe ->
                session.recipeSessions.firstOrNull()?.recipeName.orEmpty()
            is CookingSessionSourceDto.Dinner -> dinner?.name.orEmpty()
        }

    private fun subtitleFor(session: CookingSessionDto): String =
        when (session.source) {
            is CookingSessionSourceDto.Recipe -> "${session.servings} servings"
            is CookingSessionSourceDto.Dinner ->
                "${session.recipeSessions.size} courses · ${session.servings} servings"
        }

    private fun CookingModeUiState.activeRecipe(): CookingRecipeUiModel? =
        recipes.getOrNull(activeRecipeIndex)

    private fun CookingModeUiState.hasRunningTimers(): Boolean =
        recipes.any { recipe ->
            recipe.steps.any { step ->
                step.timers.any { it.status == CookingTimerStatusDto.Running }
            }
        }

    private fun com.mirabelle.shared.dto.DinnerCourseDto?.pairingLabels(): List<String> {
        this ?: return emptyList()
        val wineLabels = (wines + listOfNotNull(wine)).distinctBy { it.id }.map { it.name }
        val drinkLabels = drinks.map { it.name }
        return wineLabels + drinkLabels
    }

    private fun ScaleIngredientsUseCase.ScaledIngredient.displayQuantity(): String {
        val unitText = unit.trim()
        val quantityText = formattedQty.trim()
        return when {
            quantityText == "0" -> unitText
            unitText.isBlank() -> quantityText
            else -> "$quantityText $unitText"
        }
    }

    private fun ingredientKey(recipeId: String, index: Int): String = "$recipeId-ingredient-$index"
}
