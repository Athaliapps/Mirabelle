package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.*
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.ImageDto
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ImageDao(private val imageStorage: ImageStorage) {
    fun insert(upload: UploadedImagePart): ImageDto {
        val stored = imageStorage.store(upload)
        return try {
            transaction { insertStoredImage(stored) }
        } catch (failure: Exception) {
            imageStorage.delete(stored.relativePath)
            throw failure
        }
    }

    fun insertWithId(id: String, upload: UploadedImagePart): ImageDto = transaction {
        insertStoredImage(imageStorage.store(upload, preferredId = id))
    }

    fun deleteUnattached(id: String) = transaction {
        MediaResolver(imageStorage).deleteAll(setOf(id))
    }

    fun deleteIfUnreferenced(id: String) = transaction {
        val referenced =
            RecipesTable.selectAll().where { RecipesTable.imageId eq id }.any() ||
                StepImagesTable.selectAll().where { StepImagesTable.imageId eq id }.any() ||
                WinesTable.selectAll().where { WinesTable.imageId eq id }.any() ||
                DrinksTable.selectAll().where { DrinksTable.imageId eq id }.any() ||
                CocktailsTable.selectAll().where { CocktailsTable.imageId eq id }.any()
        if (!referenced) MediaResolver(imageStorage).deleteAll(setOf(id))
    }

    private fun insertStoredImage(image: com.mirabelle.server.images.StoredImageFile): ImageDto {
        ImagesTable.insert {
            it[id] = image.id
            it[relativePath] = image.relativePath
        }
        return ImageDto(id = image.id, url = "/media/images/${image.relativePath}")
    }
}
