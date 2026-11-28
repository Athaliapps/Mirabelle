package com.mirabelle.shared.dto

const val MAX_RECIPE_PHOTOS = 6
const val MAX_RECIPE_PHOTO_BYTES = 12_582_912L
const val MAX_RECIPE_PHOTOS_BYTES = 25_165_824L

enum class RecipePhotoValidationError {
    Count,
    Empty,
    ImageSize,
    TotalSize,
    Format,
}

fun recipePhotoValidationError(
    photos: List<ByteArray?>,
    maxImageBytes: Long = MAX_RECIPE_PHOTO_BYTES,
): RecipePhotoValidationError? {
    if (photos.size !in 1..MAX_RECIPE_PHOTOS) return RecipePhotoValidationError.Count
    if (photos.any { it == null || it.isEmpty() }) return RecipePhotoValidationError.Empty
    if (photos.any { it!!.size > maxImageBytes }) return RecipePhotoValidationError.ImageSize
    if (photos.sumOf { it!!.size.toLong() } > MAX_RECIPE_PHOTOS_BYTES)
        return RecipePhotoValidationError.TotalSize
    if (photos.any { recipePhotoContentType(it!!) == null })
        return RecipePhotoValidationError.Format
    return null
}

fun recipePhotoContentType(bytes: ByteArray): String? =
    when {
        bytes.size >= 8 &&
            bytes
                .copyOfRange(0, 8)
                .contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)) -> "image/png"
        bytes.size >= 3 &&
            bytes[0] == 255.toByte() &&
            bytes[1] == 216.toByte() &&
            bytes[2] == 255.toByte() -> "image/jpeg"
        bytes.size >= 12 &&
            bytes.copyOfRange(0, 4).decodeToString() == "RIFF" &&
            bytes.copyOfRange(8, 12).decodeToString() == "WEBP" -> "image/webp"
        else -> null
    }
