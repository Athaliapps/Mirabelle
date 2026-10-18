package com.mirabelle.app.images

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

internal const val MAX_IMAGE_BYTES = 12_582_912

internal class ImageTooLarge : Exception()

// Bound decoded memory while retaining enough detail for a full recipe page.
private const val MAX_CAMERA_EDGE = 4096

internal fun readCameraImage(file: File): ByteArray {
    if (file.length() > MAX_IMAGE_BYTES) throw ImageTooLarge()
    require(file.length() > 0)
    val orientation = ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
    while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > MAX_CAMERA_EDGE) {
        options.inSampleSize *= 2
    }
    val source = requireNotNull(BitmapFactory.decodeFile(file.path, options))
    try {
        // Bake the camera's EXIF display orientation into the pixels. The new JPEG has no
        // rotation tag, so previews, uploads, and recognition cannot rotate it a second time.
        val upright = orientCameraBitmap(source, orientation)
        try {
            return ByteArrayOutputStream().use { output ->
                check(upright.compress(Bitmap.CompressFormat.JPEG, 92, output))
                if (output.size() > MAX_IMAGE_BYTES) throw ImageTooLarge()
                output.toByteArray()
            }
        } finally {
            if (upright !== source) upright.recycle()
        }
    } finally {
        source.recycle()
    }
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
