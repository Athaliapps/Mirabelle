package com.mirabelle.server.images

import com.sksamuel.scrimage.ImmutableImage
import com.sksamuel.scrimage.webp.WebpWriter
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.math.min

data class UploadedImagePart(
    val uploadKey: String,
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray,
)

data class StoredImageFile(val id: String, val relativePath: String)

class ImageStorage(
    private val root: File =
        System.getenv("MIRABELLE_IMAGE_ROOT")?.let(::File) ?: File("data/images"),
    private val maxEdge: Int = System.getenv("MIRABELLE_IMAGE_MAX_EDGE")?.toIntOrNull() ?: 1600,
    private val webpQuality: Int =
        System.getenv("MIRABELLE_IMAGE_WEBP_QUALITY")?.toIntOrNull() ?: 82,
    private val maxBytes: Long =
        System.getenv("MIRABELLE_MAX_IMAGE_BYTES")?.toLongOrNull() ?: 12_582_912L,
) {
    private val imageRoot: File = root.canonicalFile
    val rootDirectory: File
        get() = imageRoot

    init {
        require(maxEdge > 0) { "Maximum image edge must be positive" }
        imageRoot.mkdirs()
    }

    fun fileFor(relativePath: String): File {
        val normalized = relativePath.trim()
        require(normalized.isNotBlank()) { "Image path is empty" }
        require('/' !in normalized && '\\' !in normalized) { "Image path is invalid" }
        val file = imageRoot.resolve(normalized).canonicalFile
        require(file.path.startsWith(imageRoot.path + File.separator)) {
            "Image path escapes storage root"
        }
        return file
    }

    fun store(upload: UploadedImagePart, preferredId: String? = null): StoredImageFile {
        validate(upload)
        val original =
            if (upload.bytes.isWebp()) {
                ImmutableImage.loader().fromBytes(upload.bytes)
            } else {
                readSampledImage(upload.bytes)
            }
        val image = original.bound(maxEdge, maxEdge)
        val id = preferredId?.takeIf(::isValidStoredImageId) ?: UUID.randomUUID().toString()
        val relativePath = "$id.webp"
        val destination = fileFor(relativePath)
        destination.parentFile?.mkdirs()

        image.output(WebpWriter.DEFAULT.withQ(webpQuality), destination)
        return StoredImageFile(id = id, relativePath = relativePath)
    }

    private fun readSampledImage(bytes: ByteArray): ImmutableImage {
        val input = ImageIO.createImageInputStream(ByteArrayInputStream(bytes))
        input.use {
            val readers = ImageIO.getImageReaders(input)
            require(readers.hasNext()) { "Unsupported image type" }
            val reader = readers.next()
            try {
                reader.setInput(input, true, true)
                val longestEdge = maxOf(reader.getWidth(0), reader.getHeight(0))
                val sample = (longestEdge / maxEdge).coerceAtLeast(1)
                val options = reader.defaultReadParam
                options.setSourceSubsampling(sample, sample, 0, 0)
                return ImmutableImage.fromAwt(reader.read(0, options))
            } finally {
                reader.dispose()
            }
        }
    }

    fun delete(relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        fileFor(relativePath).takeIf { it.isFile }?.delete()
    }

    fun ensureWritable() {
        require(imageRoot.exists() || imageRoot.mkdirs()) {
            "Could not create image root: ${imageRoot.path}"
        }
        require(imageRoot.isDirectory) { "Image root is not a directory: ${imageRoot.path}" }
        val probe = File.createTempFile(".mirabelle-image-write-", ".tmp", imageRoot)
        require(probe.delete()) { "Could not delete image write probe: ${probe.path}" }
    }

    fun validate(upload: UploadedImagePart) {
        if (upload.bytes.isEmpty()) throw IllegalArgumentException("Image file is empty")
        if (upload.bytes.size > maxBytes) throw IllegalArgumentException("Image file is too large")
        if (!upload.bytes.hasSupportedSignature()) {
            throw IllegalArgumentException("Unsupported image type")
        }
    }

    private fun ByteArray.hasSupportedSignature(): Boolean {
        if (size < 12) return false
        val png = this[0] == 0x89.toByte() && this[1] == 0x50.toByte() && this[2] == 0x4e.toByte()
        val jpg = this[0] == 0xff.toByte() && this[1] == 0xd8.toByte()
        val webp = isWebp()
        return png || jpg || webp
    }

    private fun ByteArray.isWebp(): Boolean =
        size >= 12 &&
            copyOfRange(0, min(size, 4)).decodeToString() == "RIFF" &&
            copyOfRange(8, min(size, 12)).decodeToString() == "WEBP"

    private companion object {
        fun isValidStoredImageId(id: String): Boolean =
            runCatching { UUID.fromString(id) }.getOrNull()?.toString() == id
    }
}
