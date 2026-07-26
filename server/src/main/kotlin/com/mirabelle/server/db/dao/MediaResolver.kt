package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.ImageRefDto
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll

class MediaResolver(private val imageStorage: ImageStorage) {
    // Domain invariant: media is owned by a single record. The current write flow preserves this by
    // creating fresh media before mutation; database-level ownership can be added if sharing
    // appears.
    fun resolve(ref: ImageRefDto?): String? {
        ref ?: return null
        ref.imageId
            ?.takeIf { it.isNotBlank() }
            ?.let { id ->
                if (!ImagesTable.selectAll().where { ImagesTable.id eq id }.any()) {
                    throw IllegalArgumentException("Image not found: $id")
                }
                return id
            }
        if (!ref.uploadKey.isNullOrBlank()) {
            throw IllegalArgumentException("Upload keys must be uploaded through /api/images")
        }
        return null
    }

    fun toDto(id: String): ImageDto {
        val row =
            ImagesTable.selectAll().where { ImagesTable.id eq id }.firstOrNull()
                ?: throw IllegalArgumentException("Image not found: $id")
        return ImageDto(
            id = row[ImagesTable.id],
            url = "/media/images/${row[ImagesTable.relativePath]}",
        )
    }

    fun delete(id: String?) {
        if (id == null) return
        deleteAll(setOf(id))
    }

    fun deleteAll(ids: Set<String>) {
        if (ids.isEmpty()) return
        val paths =
            ImagesTable.selectAll()
                .where { ImagesTable.id inList ids }
                .map { it[ImagesTable.relativePath] }
        ImagesTable.deleteWhere { ImagesTable.id inList ids }
        paths.forEach(imageStorage::delete)
    }

    fun deleteReplaced(oldImageIds: Set<String>, keptImageIds: Set<String>) {
        deleteAll(oldImageIds - keptImageIds)
    }
}
