package com.mirabelle.app.ui.recipes

import com.mirabelle.app.video.*
import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.VideoDownload
import com.mirabelle.shared.repository.VideoImportException
import com.mirabelle.shared.repository.VideoImportRepository
import com.mirabelle.shared.repository.withoutIsolatedMeasurements
import com.mirabelle.shared.usecase.FetchPublicVideoUseCase
import kotlin.uuid.Uuid
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class VideoImportUiState(
    val enabled: Boolean? = null,
    val job: VideoImportJobDto? = null,
    val busy: Boolean = false,
    val fetching: Boolean = false,
    val localProgress: Float? = null,
    val hasVideoEvidence: Boolean = false,
    val showText: Boolean = false,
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
    private val fetchPublicVideo: FetchPublicVideoUseCase? = null,
    private val openVideo: suspend (VideoDownload) -> LocalVideo = ::openDownloadedVideo,
) {
    val state = MutableStateFlow(VideoImportUiState())
    var language = "en"
    private var analysis: VideoAnalysis? = null
    private var resolvedLink: Pair<String, String>? = null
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
        state.update { it.copy(pastedText = value, showText = true, error = null) }
    }

    fun toggleText() {
        state.update { it.copy(showText = !it.showText, pastedText = "", error = null) }
    }

    fun removeVideo() {
        analysis = null
        state.update { it.copy(hasVideoEvidence = false, error = null) }
    }

    fun dismiss() {
        cancelPending()
        state.update { it.copy(review = false, selectedRecipeIndex = null, error = null) }
    }

    fun resetSource() {
        cancelPending()
        resolvedLink = null
        analysis = null
        lastRequest = null
        state.update { VideoImportUiState(enabled = it.enabled) }
    }

    fun cancelPending() {
        requestGeneration++
        importJob?.cancel()
        importJob = null
        if (state.value.busy)
            state.update {
                it.copy(
                    busy = false,
                    fetching = false,
                    job = null,
                    error = null,
                    review = false,
                    localProgress = null,
                )
            }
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

    fun start(url: String, video: LocalVideo? = null, sharedLink: Boolean = false) {
        if (state.value.busy) {
            video?.close()
            return
        }
        if (video != null) {
            removeVideo()
            lastRequest = null
        }
        var text = state.value.pastedText.trim().ifEmpty { null }
        var source = resolvedLink?.takeIf { it.first == url }?.second ?: url
        val resolve =
            video == null &&
                analysis == null &&
                (text == null || sharedLink) &&
                fetchPublicVideo != null &&
                VideoImportRepository.isVideoUrl(url)
        if (!resolve && text == null && video == null && analysis == null) {
            state.update { it.copy(showText = true, error = "source_required") }
            return
        }
        if ((text?.length ?: 0) > 100_000) {
            video?.close()
            state.update { it.copy(error = "source_too_large") }
            return
        }
        val previous =
            lastRequest?.takeIf {
                it.url == source &&
                    it.language == language &&
                    it.pastedText == text &&
                    it.segments == analysis?.segments.orEmpty()
            }
        if (state.value.job?.stage == "ready" && previous != null) {
            state.update { it.copy(review = true) }
            selectSingleRecipe()
            return
        }
        val retry = previous?.takeUnless { state.value.job?.stage == "failed" }
        val generation = ++requestGeneration
        state.update {
            it.copy(
                busy = true,
                fetching = resolve,
                error = null,
                job = null,
                review = false,
                selectedRecipeIndex = null,
            )
        }
        importJob =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var movie = video
                try {
                    try {
                        val capabilities = refreshCapabilities(generation)
                        ensureActive()
                        if (!capabilities.enabled)
                            throw VideoImportException(capabilities.reason ?: "not_configured")
                        if (!capabilities.acceptsDeviceEvidence)
                            throw VideoImportException("update_required")
                        if (resolve) {
                            val evidence =
                                requireNotNull(fetchPublicVideo)(url, language) { write ->
                                    movie = openVideo(write)
                                }
                            ensureActive()
                            source = evidence.url
                            resolvedLink = url to source
                            text =
                                listOfNotNull(evidence.description.trim().ifEmpty { null }, text)
                                    .distinct()
                                    .joinToString("\n")
                                    .ifBlank { null }
                            if (evidence.segments.isNotEmpty()) {
                                analysis =
                                    VideoAnalysis(
                                        requireNotNull(evidence.seconds),
                                        evidence.segments,
                                    )
                            }
                            state.update {
                                it.copy(fetching = false, hasVideoEvidence = analysis != null)
                            }
                        }
                        movie?.let { readVideo(it, text) }
                        ensureActive()
                        if (text == null && analysis == null)
                            throw VideoImportException("video_unavailable")
                        if (resolve)
                            state.update {
                                it.copy(pastedText = text.orEmpty(), showText = text != null)
                            }
                    } finally {
                        movie?.close()
                    }
                    ensureActive()
                    val request =
                        retry
                            ?: VideoImportRequestDto(
                                requestId = Uuid.random().toString(),
                                url = source,
                                language = language,
                                pastedText = text,
                                segments = analysis?.segments.orEmpty(),
                                durationSeconds = analysis?.durationSeconds,
                            )
                    if (request.segments.sumOf { it.text.length } + text.orEmpty().length > 100_000)
                        throw LocalVideoError("source_too_large")
                    lastRequest = request
                    withTimeout(620_000) { submit(request, generation) }
                } catch (e: Exception) {
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    ensureActive()
                    if (generation == requestGeneration) {
                        val code =
                            when (e) {
                                is LocalVideoError -> e.code
                                is VideoImportException -> e.code
                                is TimeoutCancellationException -> "deadline_exceeded"
                                else -> "connection_failed"
                            }
                        state.update {
                            it.copy(
                                busy = false,
                                fetching = false,
                                error = code,
                                localProgress = null,
                            )
                        }
                    }
                }
            }
    }

    private suspend fun readVideo(video: LocalVideo, text: String?) {
        val context = currentCoroutineContext()
        state.update { it.copy(localProgress = 0f) }
        val result =
            video.analyze { progress ->
                state.update {
                    if (context.isActive && it.localProgress != null)
                        it.copy(localProgress = progress.coerceIn(0f, 1f))
                    else it
                }
            }
        currentCoroutineContext().ensureActive()
        if (!result.durationSeconds.isFinite() || result.durationSeconds <= 0)
            throw LocalVideoError("duration_unavailable")
        if (result.durationSeconds > 1200) throw LocalVideoError("video_too_long")
        val segments = result.segments.withoutIsolatedMeasurements()
        if (segments.isEmpty() && text == null) throw LocalVideoError("insufficient_content")
        analysis = result.copy(segments = segments).takeIf { segments.isNotEmpty() }
        state.update { it.copy(localProgress = null, hasVideoEvidence = analysis != null) }
    }

    private suspend fun submit(request: VideoImportRequestDto, generation: Long) {
        val activeRepository = requireNotNull(repository)
        var job = activeRepository.create(request)
        while (true) {
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) return
            state.update { it.copy(job = job) }
            if (job.stage in setOf("ready", "failed")) break
            delay(2500)
            job = activeRepository.get(job.id)
        }
        importJob = null
        state.update { it.copy(busy = false, error = job.error, review = job.stage == "ready") }
        selectSingleRecipe()
    }
}
