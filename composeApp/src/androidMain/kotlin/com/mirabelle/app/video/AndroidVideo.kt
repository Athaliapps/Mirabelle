package com.mirabelle.app.video

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.mirabelle.shared.dto.VideoTranscriptSegmentDto
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext

private const val MAX_BYTES = 100_000_000L
internal const val MAX_DURATION_MS = 1_200_000L
private val analysisLock = Mutex()

internal actual val supportsPublicVideoLinks: Boolean = true

internal actual suspend fun openDownloadedVideo(
    write: suspend (append: (ByteArray, Int) -> Unit) -> Unit
): LocalVideo {
    val context = GlobalContext.get().get<Context>().applicationContext
    return downloadAndroidVideo(context, { openTemporaryVideoFile(context.cacheDir) }, write)
}

internal suspend fun downloadAndroidVideo(
    context: Context,
    open: () -> RandomAccessFile,
    write: suspend (append: (ByteArray, Int) -> Unit) -> Unit,
): LocalVideo {
    var pending: RandomAccessFile? = null
    try {
        withContext(Dispatchers.IO) {
            val file = open().also { pending = it }
            val output = VideoOutput(file, MAX_BYTES)
            write { bytes, count ->
                ensureActive()
                output.append(bytes, count)
            }
            ensureActive()
            output.rewind()
        }
        currentCoroutineContext().ensureActive()
        return AndroidVideo(context, checkNotNull(pending)).also { pending = null }
    } finally {
        pending?.close()
    }
}

internal class AndroidVideo(private val context: Context, uri: Uri?) : LocalVideo {
    private val download = AtomicReference<RandomAccessFile?>()
    @Volatile private var source = uri
    @Volatile private var closed = false

    constructor(context: Context, file: RandomAccessFile) : this(context, null) {
        download.set(file)
    }

    override fun close() {
        closed = true
        source = null
        download.getAndSet(null)?.close()
    }

    override suspend fun analyze(onProgress: (Float) -> Unit): VideoAnalysis =
        withContext(Dispatchers.IO) {
            val job = currentCoroutineContext()
            val active: () -> Unit = {
                job.ensureActive()
                if (closed) throw CancellationException()
            }
            analysisLock.withLock {
                active()
                try {
                    val downloaded = download.getAndSet(null)
                    (downloaded ?: openTemporaryVideoFile(context.cacheDir)).use { file ->
                        active()
                        if (downloaded == null) copySource(file, active)
                        onProgress(.1f)
                        analyzeFile(file, active, onProgress) { closed || !job.isActive }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: LocalVideoError) {
                    throw error
                } catch (_: Exception) {
                    active()
                    throw LocalVideoError("processing_failed")
                } catch (_: LinkageError) {
                    throw LocalVideoError("processing_failed")
                }
            }
        }

    private fun copySource(file: RandomAccessFile, active: () -> Unit) {
        val uri = source ?: throw LocalVideoError("video_unavailable")
        if (
            uri.scheme != ContentResolver.SCHEME_CONTENT ||
                uri.authority.isNullOrBlank() ||
                uri.authority == "${context.packageName}.camera-images"
        )
            throw LocalVideoError("video_unavailable")
        try {
            val descriptor =
                context.contentResolver.openAssetFileDescriptor(uri, "r")
                    ?: throw LocalVideoError("video_unavailable")
            descriptor.use {
                if (it.length > MAX_BYTES) throw LocalVideoError("source_too_large")
                it.createInputStream().use { input -> copyVideo(input, file, MAX_BYTES, active) }
            }
        } catch (_: java.io.IOException) {
            throw LocalVideoError("video_unavailable")
        } catch (_: SecurityException) {
            throw LocalVideoError("video_unavailable")
        }
    }

    private fun analyzeFile(
        file: RandomAccessFile,
        active: () -> Unit,
        progress: (Float) -> Unit,
        cancelled: () -> Boolean,
    ): VideoAnalysis {
        val frames = MediaMetadataRetriever()
        try {
            frames.setDataSource(file.fd, 0, file.length())
            if (frames.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes")
                throw LocalVideoError("video_unavailable")
            val duration =
                checkedDurationMillis(
                    frames.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                )
            val transcript = VideoTranscript(duration)
            withTemporaryVideoFile(context.cacheDir) { pcm ->
                val start = decodeAudio(file, pcm, duration, active) { progress(.1f + it * .2f) }
                active()
                if (pcm.length() > 0) {
                    val whisper =
                        AndroidWhisper(cancelled, { progress(.3f + it * .5f) }) { offset, text ->
                            transcript.add(text, start + offset, "speech")
                        }
                    val success = whisper.run(context.assets, pcm)
                    active()
                    if (!success) throw LocalVideoError("processing_failed")
                }
            }
            active()
            progress(.8f)
            readFrameText(context, frames, duration, cancelled, { progress(.8f + it * .2f) }) {
                offset,
                text ->
                transcript.add(text, offset, "visual")
            }
            active()
            return transcript.result()
        } finally {
            frames.release()
        }
    }
}

internal fun openTemporaryVideoFile(directory: File): RandomAccessFile {
    val path = File.createTempFile("video-", ".tmp", directory)
    var pending: RandomAccessFile? = null
    try {
        val file = RandomAccessFile(path, "rw").also { pending = it }
        // Unlink the file so Android also releases it after process death.
        check(path.delete())
        pending = null
        return file
    } finally {
        pending?.close()
        path.delete()
    }
}

internal fun <T> withTemporaryVideoFile(directory: File, action: (RandomAccessFile) -> T): T =
    openTemporaryVideoFile(directory).use(action)

private class VideoOutput(private val file: RandomAccessFile, private val limit: Long) {
    private var total = 0L

    fun append(bytes: ByteArray, count: Int) {
        if (count !in 0..bytes.size) throw LocalVideoError("video_unavailable")
        if (total + count > limit) throw LocalVideoError("source_too_large")
        file.write(bytes, 0, count)
        total += count
    }

    fun rewind() {
        if (total == 0L) throw LocalVideoError("video_unavailable")
        file.seek(0)
    }
}

internal fun copyVideo(
    input: InputStream,
    output: RandomAccessFile,
    limit: Long,
    active: () -> Unit,
) {
    val sink = VideoOutput(output, limit)
    val buffer = ByteArray(64 * 1024)
    while (true) {
        active()
        val count = input.read(buffer)
        if (count <= 0) break
        sink.append(buffer, count)
    }
    sink.rewind()
}

internal fun checkedDurationMillis(value: String?): Long {
    val duration =
        value?.toLongOrNull()?.takeIf { it > 0 } ?: throw LocalVideoError("duration_unavailable")
    if (duration > MAX_DURATION_MS) throw LocalVideoError("video_too_long")
    return duration
}

internal class VideoTranscript(private val duration: Long) {
    private val segments = mutableListOf<VideoTranscriptSegmentDto>()
    private var characters = 0
    private val seen = mutableSetOf<String>()

    fun add(value: String, offset: Long, kind: String) {
        val text = value.trim()
        if (text.isEmpty() || offset !in 0..duration) return
        if (kind == "visual" && !seen.add(text)) return
        if (segments.size >= 2_000 || characters + text.length > 100_000)
            throw LocalVideoError("source_too_large")
        segments.add(VideoTranscriptSegmentDto(text, offset, kind))
        characters += text.length
    }

    fun result() = VideoAnalysis(duration / 1000.0, segments.sortedBy { it.offsetMs })
}
