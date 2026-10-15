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
    val savingCandidate: String? = null,
    val searching: Boolean = false,
    val editing: Boolean = false,
    val savedCandidate: String? = null,
    val focusChange: Boolean = false,
    val outcome: String? = null,
    val searched: Boolean = false,
) {
    val finished: Boolean
        get() =
            (recipe.image != null && !editing) ||
                outcome in setOf("image_already_present", "recipe_deleted", "cover_refresh_failed")
}

data class ImageReviewState(
    val rows: List<ImageReviewRow> = emptyList(),
    val loading: Boolean = false,
    val searching: Boolean = false,
    val error: String? = null,
    val available: Boolean = false,
    val remaining: Int = 0,
) {
    val saving: Boolean
        get() = rows.any { it.savingCandidate != null }
}

class RecipeImageSearchViewModel
internal constructor(
    private val getRecipes: suspend () -> List<RecipeDto>,
    private val images: RecipeImagesUseCase,
    private val scope: CoroutineScope?,
) : ViewModel() {
    constructor(
        recipes: GetRecipesUseCase,
        images: RecipeImagesUseCase,
    ) : this({ recipes() }, images, null)

    private val workScope
        get() = scope ?: viewModelScope

    private val mutable = MutableStateFlow(ImageReviewState())
    val state = mutable.asStateFlow()
    private val seen = mutableSetOf<String>()
    private var searchJob: Job? = null
    private val saveJobs = mutableListOf<Job>()
    private var generation = 0
    private var searchGeneration = 0
    private var language = "en"
    private var initialized = false

    fun load(language: String, next: Boolean = false) {
        if (
            state.value.loading ||
                state.value.searching ||
                state.value.saving ||
                (!next && initialized && this.language == language)
        )
            return
        this.language = language
        val previousIds = if (next) state.value.rows.map { it.recipe.id }.toSet() else emptySet()
        val session = generation
        mutable.update { it.copy(loading = true, error = null) }
        searchJob =
            workScope.launch {
                try {
                    val missing =
                        getRecipes()
                            .filter { it.image == null && it.id !in seen && it.id !in previousIds }
                            .sortedBy { it.name.lowercase() }
                    val status = images.status()
                    if (generation != session) return@launch
                    seen.addAll(previousIds)
                    initialized = true
                    mutable.value =
                        ImageReviewState(
                            rows =
                                missing.take(20).map { ImageReviewRow(it, recipeImageQuery(it)) },
                            available = status.enabled,
                            remaining = (missing.size - 20).coerceAtLeast(0),
                            error = status.reason,
                        )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation == session) mutable.update { it.copy(error = "unavailable") }
                } finally {
                    if (generation == session) mutable.update { it.copy(loading = false) }
                }
            }
    }

    private fun row(id: String, update: (ImageReviewRow) -> ImageReviewRow) {
        mutable.update {
            it.copy(rows = it.rows.map { row -> if (row.recipe.id == id) update(row) else row })
        }
    }

    fun query(id: String, text: String) {
        if (!state.value.loading)
            row(id) {
                if (it.searching || it.savingCandidate != null || it.finished) it
                else it.copy(query = text.take(400))
            }
    }

    fun changePhoto(id: String, editing: Boolean) {
        if (state.value.loading) return
        row(id) {
            if (
                it.recipe.image == null ||
                    it.searching ||
                    it.savingCandidate != null ||
                    it.outcome in setOf("recipe_deleted", "cover_refresh_failed")
            )
                it
            else it.copy(editing = editing, focusChange = !editing)
        }
    }

    fun focusHandled(id: String) {
        row(id) { it.copy(focusChange = false) }
    }

    fun search(id: String? = null) {
        if (state.value.loading || state.value.searching || !state.value.available) return
        val ids =
            state.value.rows
                .filter {
                    !it.finished &&
                        it.savingCandidate == null &&
                        it.query.isNotBlank() &&
                        (if (id != null) it.recipe.id == id else !it.searched)
                }
                .map { it.recipe.id }
        if (ids.isEmpty()) return
        val session = generation
        val request = ++searchGeneration
        mutable.update { it.copy(searching = true, error = null) }
        searchJob =
            workScope.launch {
                try {
                    for ((index, recipeId) in ids.withIndex()) {
                        if (index > 0) delay(6_100)
                        ensureActive()
                        val item = state.value.rows.find { it.recipe.id == recipeId } ?: continue
                        if (item.finished || item.savingCandidate != null || item.query.isBlank())
                            continue
                        row(recipeId) { it.copy(searching = true, outcome = null) }
                        try {
                            val result =
                                images.search(
                                    recipeId,
                                    ImageSearchRequestDto(
                                        Random.nextLong().toString(16) +
                                            Random.nextLong().toString(16),
                                        item.query,
                                        language,
                                    ),
                                )
                            ensureActive()
                            if (generation != session || searchGeneration != request) return@launch
                            row(recipeId) {
                                it.copy(
                                    candidates = result.candidates,
                                    searched = true,
                                    searching = false,
                                    outcome =
                                        if (result.candidates.isEmpty()) "no_results" else null,
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (generation != session || searchGeneration != request) return@launch
                            val code = (e as? RecipeImageException)?.code ?: "unavailable"
                            row(recipeId) { it.copy(outcome = code, searching = false) }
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
                    if (generation == session && searchGeneration == request)
                        mutable.update {
                            it.copy(
                                searching = false,
                                rows = it.rows.map { row -> row.copy(searching = false) },
                            )
                        }
                }
            }
    }

    fun save(id: String, candidate: String) {
        val item = state.value.rows.find { it.recipe.id == id } ?: return
        if (
            state.value.loading ||
                item.finished ||
                item.searching ||
                item.savingCandidate != null ||
                item.outcome == "candidate_expired" ||
                item.savedCandidate == candidate ||
                item.candidates.none { it.id == candidate }
        )
            return
        val session = generation
        // Lock synchronously before launching: rapid clicks must produce only one request.
        row(id) { it.copy(savingCandidate = candidate, outcome = null) }
        saveJobs.removeAll { it.isCompleted }
        saveJobs +=
            workScope.launch {
                try {
                    val recipe = images.apply(id, candidate, item.recipe.image?.id)
                    if (generation == session)
                        row(id) {
                            it.copy(
                                recipe = recipe,
                                outcome = "saved",
                                savingCandidate = null,
                                savedCandidate = candidate,
                                editing = false,
                                focusChange = true,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation != session) return@launch
                    val code = (e as? RecipeImageException)?.code ?: "download_failed"
                    if (code == "cover_changed") {
                        // Keep the row locked until fresh server truth is available. Never retry a
                        // conflict automatically.
                        try {
                            val current = getRecipes().find { it.id == id }
                            if (generation == session)
                                row(id) {
                                    it.copy(
                                        recipe = current ?: it.recipe,
                                        savingCandidate = null,
                                        savedCandidate = null,
                                        editing = current?.image == null,
                                        outcome =
                                            if (current == null) "recipe_deleted"
                                            else "cover_changed",
                                    )
                                }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            if (generation == session)
                                row(id) {
                                    it.copy(
                                        savingCandidate = null,
                                        editing = false,
                                        outcome = "cover_refresh_failed",
                                    )
                                }
                        }
                    } else row(id) { it.copy(outcome = code, savingCandidate = null) }
                }
            }
    }

    fun close() {
        generation++
        cancel()
        saveJobs.forEach { it.cancel() }
        saveJobs.clear()
        initialized = false
        seen.clear()
        mutable.value = ImageReviewState()
    }

    fun cancel() {
        searchGeneration++
        searchJob?.cancel()
        mutable.update {
            it.copy(searching = false, rows = it.rows.map { row -> row.copy(searching = false) })
        }
    }
}
