package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.ImagesTable
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.ImageDto
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ImageDao(private val imageStorage: ImageStorage) {
    fun insert(upload: UploadedImagePart): ImageDto = transaction {
        insertStoredImage(imageStorage.store(upload))
    }

    fun insertWithId(id: String, upload: UploadedImagePart): ImageDto = transaction {
        insertStoredImage(imageStorage.store(upload, preferredId = id))
    }

    private fun insertStoredImage(image: com.mirabelle.server.images.StoredImageFile): ImageDto {
        ImagesTable.insert {
            it[id] = image.id
            it[relativePath] = image.relativePath
        }
        return ImageDto(id = image.id, url = "/media/images/${image.relativePath}")
    }
}
