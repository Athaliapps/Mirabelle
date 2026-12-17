package com.mirabelle.app.video

import androidx.compose.runtime.Composable
import com.mirabelle.shared.dto.VideoTranscriptSegmentDto
import com.mirabelle.shared.repository.VideoImportRepository
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal expect val supportsPublicVideoLinks: Boolean

internal expect suspend fun openDownloadedVideo(
    write: suspend (append: (ByteArray, Int) -> Unit) -> Unit
): LocalVideo

interface LocalVideo {
    suspend fun analyze(onProgress: (Float) -> Unit): VideoAnalysis

    fun close()
}

data class VideoAnalysis(val durationSeconds: Double, val segments: List<VideoTranscriptSegmentDto>)

class LocalVideoError(val code: String) : Exception(code)

@Composable expect fun rememberVideoPicker(onPicked: (LocalVideo) -> Unit): (() -> Unit)?

internal data class SharedRecipe(
    val id: String,
    val url: String,
    val text: String,
    val video: LocalVideo?,
) {
    val readLink: Boolean
        get() = video == null && url.isNotBlank() && !VideoImportRepository.hasRecipeText(text)
}

// Platform share callbacks and the editor run on the main thread.
object VideoShares {
    private val waiting = ArrayDeque<SharedRecipe>()
    private val next = MutableStateFlow<SharedRecipe?>(null)
    internal val pending = next.asStateFlow()
    private val link = Regex("""https://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    @OptIn(kotlin.uuid.ExperimentalUuidApi::class)
    fun receive(text: String, video: LocalVideo? = null) {
        val content = text.trim()
        if (content.isEmpty() && video == null) return
        val source =
            link
                .findAll(content)
                .map { it.value.trimEnd('.', ',', ')', ']', '!', ';') }
                .firstOrNull { VideoImportRepository.isVideoUrl(it) }
        val caption = if (source == null) content else link.replace(content, "").trim()
        val share = SharedRecipe(Uuid.random().toString(), source.orEmpty(), caption, video)
        waiting.addLast(share)
        next.value = waiting.first()
    }

    internal fun take(id: String): SharedRecipe? {
        if (next.value?.id != id) return null
        val item = waiting.removeFirst()
        next.value = waiting.firstOrNull()
        return item
    }

    internal fun clear() {
        while (waiting.isNotEmpty()) waiting.removeFirst().video?.close()
        next.value = null
    }
}
