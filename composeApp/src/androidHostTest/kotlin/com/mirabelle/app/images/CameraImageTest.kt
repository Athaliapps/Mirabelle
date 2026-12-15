package com.mirabelle.app.images

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraImageTest {
    private val red = Color.RED
    private val green = Color.GREEN
    private val blue = Color.BLUE
    private val yellow = Color.YELLOW

    @Test
    fun `portrait recipe fixture remains readable after camera processing`() {
        val upright = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(upright)
        canvas.drawColor(Color.WHITE)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 28f
            }
        listOf(
                "PORTRAIT RECIPE",
                "Tomato toasts",
                "10 minutes / 2 servings",
                "",
                "Ingredients",
                "1/2 baguette",
                "2 tomatoes",
                "1 tbsp olive oil",
                "Salt to taste",
                "",
                "1. Slice the baguette.",
                "2. Add sliced tomatoes.",
                "3. Drizzle with oil and season.",
            )
            .forEachIndexed { index, line -> canvas.drawText(line, 40f, 70f + index * 54f, paint) }
        val sensor =
            Bitmap.createBitmap(
                upright,
                0,
                0,
                upright.width,
                upright.height,
                Matrix().apply { setRotate(270f) },
                false,
            )
        val file = File.createTempFile("camera-portrait-", ".jpg")
        try {
            file.outputStream().use { sensor.compress(Bitmap.CompressFormat.JPEG, 100, it) }
            ExifInterface(file.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, "6")
                saveAttributes()
            }
            val output = readCameraImage(file)
            val decoded = requireNotNull(BitmapFactory.decodeByteArray(output, 0, output.size))
            assertEquals(600, decoded.width)
            assertEquals(900, decoded.height)
            val report = File("build/reports/camera-orientation").apply { mkdirs() }
            File(report, "portrait-recipe.jpg").writeBytes(output)
            decoded.recycle()
        } finally {
            file.delete()
            upright.recycle()
            sensor.recycle()
        }
    }

    @Test
    fun `all EXIF orientations preserve the intended corner positions`() {
        val expected =
            listOf(
                listOf(red, green, blue, yellow),
                listOf(green, red, yellow, blue),
                listOf(yellow, blue, green, red),
                listOf(blue, yellow, red, green),
                listOf(red, blue, green, yellow),
                listOf(blue, red, yellow, green),
                listOf(yellow, green, blue, red),
                listOf(green, yellow, red, blue),
            )
        for (orientation in 1..8) {
            val source = quadrantBitmap()
            val result = orientCameraBitmap(source, orientation)
            assertEquals(if (orientation >= 5) 40 else 80, result.width)
            assertEquals(if (orientation >= 5) 80 else 40, result.height)
            assertEquals(expected[orientation - 1], corners(result), "EXIF $orientation")
            if (result !== source) result.recycle()
            source.recycle()
        }
    }

    @Test
    fun `camera JPEG orientation is applied once and uploaded pixels remain upright`() {
        for (orientation in listOf(1, 6, 8)) {
            val file = File.createTempFile("camera-orientation-", ".jpg")
            try {
                val source = quadrantBitmap()
                val expected = orientCameraBitmap(source, orientation)
                file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG, 100, it) }
                ExifInterface(file.path).apply {
                    setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                    saveAttributes()
                }
                val upload = readCameraImage(file)
                val decoded = requireNotNull(BitmapFactory.decodeByteArray(upload, 0, upload.size))
                assertEquals(expected.width, decoded.width)
                assertEquals(expected.height, decoded.height)
                assertColorsClose(corners(expected), corners(decoded))
                file.writeBytes(upload)
                assertTrue(
                    ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) in
                        0..1
                )
                val secondUpload = readCameraImage(file)
                val second =
                    requireNotNull(
                        BitmapFactory.decodeByteArray(secondUpload, 0, secondUpload.size)
                    )
                assertEquals(decoded.width, second.width)
                assertEquals(decoded.height, second.height)
                assertColorsClose(corners(decoded), corners(second))
                second.recycle()
                decoded.recycle()
                if (expected !== source) expected.recycle()
                source.recycle()
            } finally {
                file.delete()
            }
        }
    }

    @Test
    fun `large camera images are decoded within the memory bound`() {
        val file = File.createTempFile("camera-large-", ".jpg")
        try {
            val source = Bitmap.createBitmap(8192, 128, Bitmap.Config.ARGB_8888)
            source.eraseColor(red)
            file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            source.recycle()
            val upload = readCameraImage(file)
            val decoded = requireNotNull(BitmapFactory.decodeByteArray(upload, 0, upload.size))
            assertEquals(4096, decoded.width)
            assertEquals(64, decoded.height)
            decoded.recycle()
        } finally {
            file.delete()
        }
    }

    @Test
    fun `wine camera and library photos are resized and oriented before upload`() {
        val file = File.createTempFile("wine-large-", ".jpg")
        try {
            val source = Bitmap.createBitmap(5000, 2500, Bitmap.Config.ARGB_8888)
            source.eraseColor(red)
            file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG, 100, it) }
            source.recycle()
            ExifInterface(file.path).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, "6")
                saveAttributes()
            }
            val library =
                readResizedLibraryPhoto(
                    RuntimeEnvironment.getApplication(),
                    Uri.fromFile(file),
                    1600,
                )
            assertEquals("image/jpeg", library.contentType)
            for (bytes in listOf(readCameraImage(file, 1600), requireNotNull(library.bytes))) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                assertEquals(800, bounds.outWidth)
                assertEquals(1600, bounds.outHeight)
                assertTrue(bytes.size < file.length())
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `empty malformed and oversized captures are rejected`() {
        val file = File.createTempFile("camera-invalid-", ".jpg")
        try {
            assertFailsWith<IllegalArgumentException> { readCameraImage(file) }
            file.writeText("This is not a photo")
            assertFailsWith<IllegalArgumentException> { readCameraImage(file) }
            java.io.RandomAccessFile(file, "rw").use { it.setLength(MAX_IMAGE_BYTES.toLong() + 1) }
            assertFailsWith<ImageTooLarge> { readCameraImage(file) }
        } finally {
            file.delete()
        }
    }

    private fun quadrantBitmap(): Bitmap =
        Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888).apply {
            for (y in 0 until height) for (x in 0 until width) {
                setPixel(
                    x,
                    y,
                    if (y < height / 2) {
                        if (x < width / 2) red else green
                    } else {
                        if (x < width / 2) blue else yellow
                    },
                )
            }
        }

    private fun corners(bitmap: Bitmap): List<Int> =
        listOf(
            bitmap.getPixel(bitmap.width / 4, bitmap.height / 4),
            bitmap.getPixel(bitmap.width * 3 / 4, bitmap.height / 4),
            bitmap.getPixel(bitmap.width / 4, bitmap.height * 3 / 4),
            bitmap.getPixel(bitmap.width * 3 / 4, bitmap.height * 3 / 4),
        )

    private fun assertColorsClose(expected: List<Int>, actual: List<Int>) {
        expected.zip(actual).forEach { (a, b) ->
            assertTrue(kotlin.math.abs(Color.red(a) - Color.red(b)) < 12)
            assertTrue(kotlin.math.abs(Color.green(a) - Color.green(b)) < 12)
            assertTrue(kotlin.math.abs(Color.blue(a) - Color.blue(b)) < 12)
        }
    }
}
