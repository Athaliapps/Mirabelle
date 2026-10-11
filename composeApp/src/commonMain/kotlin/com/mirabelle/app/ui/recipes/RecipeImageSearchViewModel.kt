package com.mirabelle.app.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.RecipeImageException
import com.mirabelle.shared.usecase.*
import kotlin.random.Random
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ImageReviewRow(
    val recipe: RecipeDto,
    val query: String,
    val candidates: List<RecipeImageCandidateDto> = emptyList(),
    val selected: String? = null,
    val outcome: String? = null,
    val searched: Boolean = false,
)

data class ImageReviewState(
    val rows: List<ImageReviewRow> = emptyList(),
    val busy: Boolean = false,
    val activeId: String? = null,
    val error: String? = null,
    val available: Boolean = false,
    val remaining: Int = 0,
)

class RecipeImageSearchViewModel(
    private val recipes: GetRecipesUseCase,
    private val images: RecipeImagesUseCase,
) : ViewModel() {
    private val mutable = MutableStateFlow(ImageReviewState())
    val state = mutable.asStateFlow()
    private val seen = mutableSetOf<String>()
    private var job: Job? = null
    private var language = "en"
    private var initialized = false

    fun load(language: String, next: Boolean = false) {
        if (state.value.busy || (!next && initialized && this.language == language)) return
        this.language = language
        if (next) seen.addAll(state.value.rows.map { it.recipe.id })
        job =
            viewModelScope.launch {
                mutable.update { it.copy(busy = true, error = null) }
                try {
                    val missing =
                        recipes()
                            .filter { it.image == null && it.id !in seen }
                            .sortedBy { it.name.lowercase() }
                    val status = images.status()
                    initialized = true
                    mutable.value =
                        ImageReviewState(
                            rows =
                                missing.take(20).map {
                                    ImageReviewRow(it, recipeImageQuery(it, language))
                                },
                            available = status.enabled,
                            remaining = (missing.size - 20).coerceAtLeast(0),
                            error = status.reason,
                        )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    mutable.update { it.copy(error = "unavailable") }
                } finally {
                    mutable.update { it.copy(busy = false) }
                }
            }
    }

    private fun row(id: String, update: (ImageReviewRow) -> ImageReviewRow) {
        mutable.update {
            it.copy(rows = it.rows.map { row -> if (row.recipe.id == id) update(row) else row })
        }
    }

    fun query(id: String, text: String) {
        if (!state.value.busy) row(id) { it.copy(query = text.take(400)) }
    }

    fun select(id: String, candidate: String?) {
        if (!state.value.busy)
            row(id) {
                it.copy(selected = candidate, outcome = if (candidate == null) "skipped" else null)
            }
    }

    fun search(id: String? = null) {
        if (state.value.busy || !state.value.available) return
        job =
            viewModelScope.launch {
                mutable.update { it.copy(busy = true, error = null) }
                try {
                    val rows =
                        state.value.rows.filter {
                            if (id != null) it.recipe.id == id
                            else !it.searched && it.outcome != "skipped"
                        }
                    for ((index, item) in rows.withIndex()) {
                        if (index > 0) delay(6_100)
                        ensureActive()
                        mutable.update { it.copy(activeId = item.recipe.id) }
                        try {
                            val requestId =
                                Random.nextLong().toString(16) + Random.nextLong().toString(16)
                            val result =
                                images.search(
                                    item.recipe.id,
                                    ImageSearchRequestDto(requestId, item.query, language),
                                )
                            row(item.recipe.id) {
                                it.copy(
                                    candidates = result.candidates,
                                    selected = null,
                                    searched = true,
                                    outcome =
                                        if (result.candidates.isEmpty()) "no_results" else null,
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            val code = (e as? RecipeImageException)?.code ?: "unavailable"
                            row(item.recipe.id) { it.copy(outcome = code) }
                            if (
                                code in setOf("rate_limited", "budget_exhausted", "not_configured")
                            ) {
                                mutable.update {
                                    it.copy(error = code, available = code == "rate_limited")
                                }
                                break
                            }
                        }
                    }
                } finally {
                    mutable.update { it.copy(busy = false, activeId = null) }
                }
            }
    }

    fun apply() {
        if (state.value.busy) return
        job =
            viewModelScope.launch {
                mutable.update { it.copy(busy = true) }
                try {
                    for (item in
                        state.value.rows.filter { it.selected != null && it.outcome != "saved" }) {
                        ensureActive()
                        mutable.update { it.copy(activeId = item.recipe.id) }
                        try {
                            images.apply(item.recipe.id, requireNotNull(item.selected))
                            row(item.recipe.id) {
                                it.copy(
                                    outcome = "saved",
                                    selected = null,
                                    candidates = emptyList(),
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            row(item.recipe.id) {
                                it.copy(
                                    outcome =
                                        (e as? RecipeImageException)?.code ?: "download_failed"
                                )
                            }
                        }
                    }
                } finally {
                    mutable.update { it.copy(busy = false, activeId = null) }
                }
            }
    }

    fun close() {
        job?.cancel()
        initialized = false
        seen.clear()
        mutable.value = ImageReviewState()
    }

    fun cancel() {
        job?.cancel()
    }
}
