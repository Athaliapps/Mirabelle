package com.mirabelle.app.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mirabelle.app.IosApplication
import com.mirabelle.shared.dto.VideoTranscriptSegmentDto
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.create

interface IosVideoDownload {
    fun append(data: NSData): String?

    fun finishVideo(): IosVideo?

    fun discard()
}

interface IosVideo {
    fun analyze(progress: (Float) -> Unit, completion: (IosVideoResult?, String?) -> Unit)

    fun close()
}

class IosVideoResult(val seconds: Double) {
    internal val segments = mutableListOf<VideoTranscriptSegmentDto>()

    fun add(text: String, offsetMs: Long, kind: String) {
        segments.add(VideoTranscriptSegmentDto(text, offsetMs, kind))
    }
}

private class AppleVideo(private val native: IosVideo) : LocalVideo {
    override suspend fun analyze(onProgress: (Float) -> Unit): VideoAnalysis =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { native.close() }
            native.analyze({ if (continuation.isActive) onProgress(it) }) { result, error ->
                if (result != null) {
                    continuation.resume(VideoAnalysis(result.seconds, result.segments))
                } else {
                    continuation.resumeWithException(LocalVideoError(error ?: "processing_failed"))
                }
            }
        }

    override fun close() = native.close()
}

object IosShares {
    fun receive(text: String, video: IosVideo?) {
        VideoShares.receive(text, video?.let(::AppleVideo))
    }
}

@Composable
actual fun rememberVideoPicker(onPicked: (LocalVideo) -> Unit): (() -> Unit)? {
    val callback by rememberUpdatedState(onPicked)
    return remember {
        { IosApplication.services.pickVideo { video -> video?.let { callback(AppleVideo(it)) } } }
    }
}

internal actual val supportsPublicVideoLinks: Boolean = true

internal actual suspend fun openDownloadedVideo(
    write: suspend (append: (ByteArray, Int) -> Unit) -> Unit
): LocalVideo {
    var completed: IosVideo? = null
    try {
        return withContext(Dispatchers.Default) {
            val download =
                IosApplication.services.beginVideoDownload()
                    ?: throw LocalVideoError("video_unavailable")
            try {
                write { bytes, count ->
                    ensureActive()
                    download.appendChunk(bytes, count)
                }
                ensureActive()
                val native = download.finishVideo() ?: throw LocalVideoError("video_unavailable")
                completed = native
                AppleVideo(native)
            } finally {
                download.discard()
            }
        }
    } catch (failure: Throwable) {
        // Cancellation can occur after the file closes and before the caller receives it.
        completed?.close()
        throw failure
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun IosVideoDownload.appendChunk(bytes: ByteArray, count: Int) {
    if (count !in 0..bytes.size) throw LocalVideoError("processing_failed")
    if (count == 0) return
    autoreleasepool {
        bytes.usePinned { buffer ->
            val chunk = NSData.create(bytes = buffer.addressOf(0), length = count.convert())
            append(chunk)?.let { throw LocalVideoError(it) }
        }
    }
}
