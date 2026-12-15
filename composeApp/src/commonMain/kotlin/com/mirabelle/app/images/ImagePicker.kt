package com.mirabelle.app.images

import androidx.compose.runtime.Composable

data class PickedImage(
    val uploadKey: String,
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray? = null,
    val sourceUrl: String? = null,
)

interface ImagePickerLauncher {
    fun pickFromLibrary()

    fun takePhoto()
}

@Composable
expect fun rememberImagePickerLauncher(
    maxEdge: Int? = null,
    onImagePicked: (PickedImage) -> Unit,
): ImagePickerLauncher
