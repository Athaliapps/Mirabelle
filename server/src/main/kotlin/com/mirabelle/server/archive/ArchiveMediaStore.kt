package com.mirabelle.server.archive

import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.ImageRefDto
import com.mirabelle.shared.dto.ImportModeDto
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

internal data class ArchiveMediaCounter(var count: Int = 0)

internal interface ArchiveImportSink {
    val imageIds: MutableMap<String, String>

    fun skip(type: String, name: String, reason: String)
}

internal class ArchiveMediaStore(
    private val imageDao: ImageDao,
    private val imageStorage: ImageStorage,
) {
    fun addMedia(
        zip: ZipOutputStream,
        image: ImageDto?,
        archivePath: String,
        mediaCounter: ArchiveMediaCounter,
    ): String? {
        val relativePath = image?.url?.substringAfterLast("/").orEmpty()
        if (relativePath.isBlank()) return null
        val file = imageStorage.fileFor(relativePath)
        if (!file.isFile) return null
        zip.putNextEntry(ZipEntry(archivePath))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
        mediaCounter.count++
        return archivePath
    }

    fun validateMediaReference(path: String, entries: Map<String, ByteArray>) {
        if (path.startsWith("http://") || path.startsWith("https://")) return
        require(path.startsWith("media/") && '/' in path.removePrefix("media/")) {
            "Invalid media path: $path"
        }
        val bytes = entries[path] ?: throw IllegalArgumentException("Missing media file: $path")
        imageStorage.validate(path.toUpload(bytes))
    }

    fun restoreMedia(
        path: String,
        entries: Map<String, ByteArray>,
        preferredId: String?,
        mode: ImportModeDto,
        sink: ArchiveImportSink,
        ownerType: String,
        ownerName: String,
    ): ImageRefDto? {
        val bytes =
            entries[path]
                ?: run {
                    sink.skip("media", path, "missing media for $ownerType $ownerName")
                    return null
                }
        preferredId?.let {
            sink.imageIds[it]?.let { mappedId ->
                return ImageRefDto(mappedId)
            }
        }
        val targetPreferredId =
            preferredId?.takeIf(::isValidRestoredMediaId)?.takeIf { id ->
                mode == ImportModeDto.Replace || !imageExists(id)
            }
        if (mode == ImportModeDto.Replace) {
            val existingId = targetPreferredId?.takeIf { imageExists(it) }
            if (existingId != null) return ImageRefDto(imageId = existingId)
        }
        val upload = path.toUpload(bytes)
        val image =
            if (!targetPreferredId.isNullOrBlank()) imageDao.insertWithId(targetPreferredId, upload)
            else imageDao.insert(upload)
        preferredId?.let { sink.imageIds[it] = image.id }
        return ImageRefDto(imageId = image.id)
    }

    fun deleteUnreferencedOldMedia(oldImagePaths: List<String>) {
        val currentImagePaths = currentImagePaths()
        oldImagePaths.filterNot(currentImagePaths::contains).forEach { path ->
            runCatching { imageStorage.delete(path) }
        }
    }

    private fun currentImagePaths(): Set<String> = transaction {
        ImagesTable.selectAll().mapTo(mutableSetOf()) { it[ImagesTable.relativePath] }
    }

    private fun imageExists(id: String): Boolean = transaction {
        ImagesTable.selectAll().where { ImagesTable.id eq id }.any()
    }

    private fun isValidRestoredMediaId(id: String): Boolean =
        runCatching { UUID.fromString(id) }.getOrNull()?.toString() == id

    private fun String.toUpload(bytes: ByteArray): UploadedImagePart =
        UploadedImagePart(
            uploadKey = this,
            fileName = substringAfterLast('/').ifBlank { "image.webp" },
            contentType = "image/webp",
            bytes = bytes,
        )
}
