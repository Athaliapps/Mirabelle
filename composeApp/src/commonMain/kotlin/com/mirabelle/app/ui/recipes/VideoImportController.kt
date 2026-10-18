package com.mirabelle.app.ui.recipes

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.VideoImportRepository
import kotlin.uuid.Uuid
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class VideoImportUiState(
    val enabled: Boolean? = null,
    val job: VideoImportJobDto? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val pastedText: String = "",
    val review: Boolean = false,
)

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
internal class VideoImportController(
    private val repository: VideoImportRepository?,
    private val scope: CoroutineScope,
) {
    val state = MutableStateFlow(VideoImportUiState())
    var language = "en"
    private var lastRequest: VideoImportRequestDto? = null

    init {
        scope.launch {
            state.update {
                it.copy(
                    enabled =
                        runCatching { repository?.capabilities()?.enabled == true }
                            .getOrDefault(false)
                )
            }
        }
    }

    fun text(value: String) {
        state.update { it.copy(pastedText = value.take(100_000)) }
    }

    fun dismiss() {
        state.update { it.copy(review = false) }
    }

    fun start(url: String) {
        if (state.value.busy) return
        if (state.value.enabled != true) {
            state.update { it.copy(error = "not_configured") }
            return
        }
        val text = state.value.pastedText.takeIf { it.isNotBlank() }
        if (
            state.value.job?.stage == "ready" &&
                lastRequest?.url == url &&
                lastRequest?.pastedText == text
        ) {
            state.update { it.copy(review = true) }
            return
        }
        val request =
            lastRequest?.takeIf {
                it.url == url &&
                    it.pastedText == text &&
                    state.value.job?.stage !in setOf("ready", "failed")
            } ?: VideoImportRequestDto(Uuid.random().toString(), url, language, text)
        lastRequest = request
        state.update { it.copy(busy = true, error = null, job = null) }
        scope.launch {
            try {
                withTimeout(620_000) {
                    val activeRepository = requireNotNull(repository)
                    var job = activeRepository.create(request)
                    while (true) {
                        state.update { it.copy(job = job) }
                        if (job.stage in setOf("ready", "failed")) break
                        delay(2500)
                        job = activeRepository.get(job.id)
                    }
                    state.update {
                        it.copy(busy = false, error = job.error, review = job.stage == "ready")
                    }
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                state.update { it.copy(busy = false, error = "deadline_exceeded") }
            } catch (e: Exception) {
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
