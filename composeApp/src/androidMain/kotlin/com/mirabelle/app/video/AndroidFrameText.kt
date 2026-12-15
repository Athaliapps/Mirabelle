package com.mirabelle.app.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.CancellationException

private const val FRAME_SIZE = 1280

internal fun frameOffsets(durationMs: Long): List<Long> {
    val count = ((durationMs + 999) / 1000).coerceIn(1, 12).toInt()
    return List(count) { index -> durationMs * (2 * index + 1) / (2 * count) }
}

internal fun readFrameText(
    context: Context,
    video: MediaMetadataRetriever,
    durationMs: Long,
    cancelled: () -> Boolean,
    progress: (Float) -> Unit,
    emit: (Long, String) -> Unit,
) {
    val root = File(context.cacheDir, "video-ocr")
    val data = File(root, "tessdata")
    check(data.isDirectory || data.mkdirs())
    lateinit var ocr: TessBaseAPI
    ocr = TessBaseAPI { if (cancelled()) ocr.stop() }
    try {
        for (model in listOf("eng.traineddata", "fra.traineddata")) {
            context.assets.open(model).use { input ->
                File(data, model).outputStream().use { input.copyTo(it) }
            }
        }
        check(ocr.init(root.absolutePath, "eng+fra", TessBaseAPI.OEM_LSTM_ONLY))
        ocr.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
        val offsets = frameOffsets(durationMs)
        offsets.forEachIndexed { index, offset ->
            if (cancelled()) throw CancellationException()
            video.frame(offset)?.asArgb()?.let { frame ->
                try {
                    ocr.setImage(frame)
                    val text = ocr.getUTF8Text().orEmpty()
                    if (cancelled()) throw CancellationException()
                    if (text.isNotBlank() && ocr.meanConfidence() >= 45) {
                        text.lineSequence().forEach { emit(offset, it) }
                    }
                } finally {
                    frame.recycle()
                    ocr.clear()
                }
            }
            progress((index + 1f) / offsets.size)
        }
    } finally {
        ocr.recycle()
        root.deleteRecursively()
    }
}

private fun MediaMetadataRetriever.frame(offsetMs: Long): Bitmap? {
    val timeUs = offsetMs * 1000
    val option = MediaMetadataRetriever.OPTION_CLOSEST
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        return getScaledFrameAtTime(timeUs, option, FRAME_SIZE, FRAME_SIZE)
    }
    val width =
        extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toLongOrNull()
            ?: return null
    val height =
        extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toLongOrNull()
            ?: return null
    if (width !in 1..8192L || height !in 1..8192L || width * height > 8_388_608) return null
    val frame = getFrameAtTime(timeUs, option) ?: return null
    val size = maxOf(frame.width, frame.height)
    if (size <= FRAME_SIZE) return frame
    return try {
        Bitmap.createScaledBitmap(
            frame,
            frame.width * FRAME_SIZE / size,
            frame.height * FRAME_SIZE / size,
            true,
        )
    } finally {
        frame.recycle()
    }
}

private fun Bitmap.asArgb(): Bitmap? {
    if (config == Bitmap.Config.ARGB_8888) return this
    return try {
        copy(Bitmap.Config.ARGB_8888, false)
    } finally {
        recycle()
    }
}
