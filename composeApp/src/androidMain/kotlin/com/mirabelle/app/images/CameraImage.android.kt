package com.mirabelle.app.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt

internal const val MAX_IMAGE_BYTES = 12_582_912

internal class ImageTooLarge : Exception()

// Bound decoded memory while retaining enough detail for a full recipe page.
private const val MAX_CAMERA_EDGE = 4096

internal fun readCameraImage(file: File, maxEdge: Int? = null): ByteArray {
    if (maxEdge == null && file.length() > MAX_IMAGE_BYTES) throw ImageTooLarge()
    require(file.length() > 0)
    val orientation = ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    return decodeJpegPhoto(maxEdge, orientation) { BitmapFactory.decodeFile(file.path, it) }
}

internal fun readResizedLibraryPhoto(context: Context, uri: Uri, maxEdge: Int): PickedImage {
    val resolver = context.contentResolver
    fun openPhoto() = requireNotNull(resolver.openInputStream(uri))

    val orientation =
        try {
            openPhoto().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
    val bytes =
        decodeJpegPhoto(maxEdge, orientation) { options ->
            openPhoto().use { BitmapFactory.decodeStream(it, null, options) }
        }
    return PickedImage(UUID.randomUUID().toString(), "library-image.jpg", "image/jpeg", bytes)
}

private fun decodeJpegPhoto(
    maxEdge: Int?,
    orientation: Int,
    decode: (BitmapFactory.Options) -> Bitmap?,
): ByteArray {
    require(maxEdge == null || maxEdge > 0)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    val longestEdge = maxOf(bounds.outWidth, bounds.outHeight)
    val decodeLimit = maxEdge?.times(2) ?: MAX_CAMERA_EDGE
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (longestEdge / options.inSampleSize > decodeLimit) {
        options.inSampleSize *= 2
    }
    val source = requireNotNull(decode(options))
    var resized = source
    try {
        if (maxEdge != null) resized = source.fitWithin(maxEdge)
        val upright = orientCameraBitmap(resized, orientation)
        try {
            return ByteArrayOutputStream().use { output ->
                val quality = if (maxEdge == null) 92 else 86
                check(upright.compress(Bitmap.CompressFormat.JPEG, quality, output))
                if (output.size() > MAX_IMAGE_BYTES) throw ImageTooLarge()
                output.toByteArray()
            }
        } finally {
            if (upright !== resized) upright.recycle()
        }
    } finally {
        if (resized !== source) resized.recycle()
        source.recycle()
    }
}

private fun Bitmap.fitWithin(maxEdge: Int): Bitmap {
    val edge = maxOf(width, height)
    if (edge <= maxEdge) return this
    val scale = maxEdge.toDouble() / edge
    return Bitmap.createScaledBitmap(
        this,
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
        true,
    )
}

internal fun orientCameraBitmap(source: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(90f)
            matrix.postScale(1f, -1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
        else -> return source
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}
