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
)

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
internal class VideoImportController(
    private val repository: VideoImportRepository?,
    private val scope: CoroutineScope,
) {
    val state = MutableStateFlow(VideoImportUiState())
    var language = "en"
    private var lastRequest: VideoImportRequestDto? = null
    private val capabilitiesMutex = Mutex()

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

    private suspend fun refreshCapabilities(): VideoImportCapabilitiesDto =
        capabilitiesMutex.withLock {
            val result =
                try {
                    repository?.capabilities()
                        ?: VideoImportCapabilitiesDto(reason = "not_configured")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    state.update { it.copy(enabled = null) }
                    throw e
                }
            state.update { it.copy(enabled = result.enabled) }
            result
        }

    fun text(value: String) {
        state.update { it.copy(pastedText = value.take(100_000)) }
    }

    fun dismiss() {
        state.update { it.copy(review = false) }
    }

    fun start(url: String) {
        if (state.value.busy) return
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
                    val capabilities = refreshCapabilities()
                    if (!capabilities.enabled) {
                        state.update {
                            it.copy(busy = false, error = capabilities.reason ?: "not_configured")
                        }
                        return@withTimeout
                    }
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
