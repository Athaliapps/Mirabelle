package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.VideoImportRepository
import kotlin.uuid.Uuid
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class VideoImportUiState(
    val enabled: Boolean? = null,
    val job: VideoImportJobDto? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val pastedText: String = "",
    val review: Boolean = false,
    val selectedRecipeIndex: Int? = null,
)

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
internal class VideoImportController(
    private val repository: VideoImportRepository?,
    private val scope: CoroutineScope,
    private val onRecipeSelected: (VideoRecipeDraftDto, String) -> Unit = { _, _ -> },
) {
    val state = MutableStateFlow(VideoImportUiState())
    var language = "en"
    private var lastRequest: VideoImportRequestDto? = null
    private val capabilitiesMutex = Mutex()
    private var importJob: Job? = null
    private var requestGeneration = 0L

    init {
        scope.launch {
            try {
                refreshCapabilities()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // An unavailable server is not evidence that this feature is disabled.
            }
        }
    }

    private suspend fun refreshCapabilities(generation: Long? = null): VideoImportCapabilitiesDto =
        capabilitiesMutex.withLock {
            val result =
                try {
                    repository?.capabilities()
                        ?: VideoImportCapabilitiesDto(reason = "not_configured")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    if (generation == null || generation == requestGeneration)
                        state.update { it.copy(enabled = null) }
                    throw e
                }
            currentCoroutineContext().ensureActive()
            if (generation == null || generation == requestGeneration)
                state.update { it.copy(enabled = result.enabled) }
            result
        }

    fun text(value: String) {
        state.update { it.copy(pastedText = value.take(100_000)) }
    }

    fun dismiss() {
        cancelPending()
        state.update { it.copy(review = false, selectedRecipeIndex = null, error = null) }
    }

    fun resetSource() {
        dismiss()
        text("")
    }

    fun cancelPending() {
        requestGeneration++
        importJob?.cancel()
        importJob = null
        if (state.value.busy)
            state.update { it.copy(busy = false, job = null, error = null, review = false) }
    }

    fun selectRecipe(index: Int) {
        val current = state.value
        if (!current.review || current.job?.stage != "ready") return
        val recipe = current.job.result?.recipes?.getOrNull(index) ?: return
        val url = current.job.source?.url ?: lastRequest?.url ?: return
        state.update { it.copy(selectedRecipeIndex = index) }
        onRecipeSelected(recipe, url)
    }

    private fun selectSingleRecipe() {
        if (state.value.job?.result?.recipes?.size == 1) selectRecipe(0)
    }

    fun start(url: String) {
        if (state.value.busy) return
        val text = state.value.pastedText.takeIf { it.isNotBlank() }
        val previous =
            lastRequest?.takeIf {
                it.url == url && it.language == language && it.pastedText == text
            }
        if (state.value.job?.stage == "ready" && previous != null) {
            state.update { it.copy(review = true) }
            selectSingleRecipe()
            return
        }
        val request =
            previous?.takeUnless { state.value.job?.stage == "failed" }
                ?: VideoImportRequestDto(Uuid.random().toString(), url, language, text)
        lastRequest = request
        val generation = ++requestGeneration
        state.update {
            it.copy(
                busy = true,
                error = null,
                job = null,
                review = false,
                selectedRecipeIndex = null,
            )
        }
        importJob =
            scope.launch {
                try {
                    withTimeout(620_000) {
                        val capabilities = refreshCapabilities(generation)
                        ensureActive()
                        if (generation != requestGeneration) return@withTimeout
                        if (!capabilities.enabled) {
                            state.update {
                                it.copy(
                                    busy = false,
                                    error = capabilities.reason ?: "not_configured",
                                )
                            }
                            return@withTimeout
                        }
                        val activeRepository = requireNotNull(repository)
                        var job = activeRepository.create(request)
                        while (true) {
                            ensureActive()
                            if (generation != requestGeneration) return@withTimeout
                            state.update { it.copy(job = job) }
                            if (job.stage in setOf("ready", "failed")) break
                            delay(2500)
                            job = activeRepository.get(job.id)
                        }
                        if (generation != requestGeneration) return@withTimeout
                        importJob = null
                        state.update {
                            it.copy(busy = false, error = job.error, review = job.stage == "ready")
                        }
                        if (generation == requestGeneration) selectSingleRecipe()
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    ensureActive()
                    if (generation != requestGeneration) return@launch
                    state.update { it.copy(busy = false, error = "deadline_exceeded") }
                } catch (e: Exception) {
                    ensureActive()
                    if (generation != requestGeneration) return@launch
                    state.update {
                        it.copy(
                            busy = false,
                            error =
                                (e as? com.mirabelle.shared.repository.VideoImportException)?.code
                                    ?: "connection_failed",
                        )
                    }
                }
            }
    }
}
