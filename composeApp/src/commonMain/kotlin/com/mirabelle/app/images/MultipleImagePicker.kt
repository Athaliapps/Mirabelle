package com.mirabelle.app.images

import androidx.compose.runtime.Composable

enum class ImageSelectionError {
    Read,
    Count,
    Size,
}

interface MultipleImagePickerLauncher {
    fun pickFromLibrary(requestId: Long)

    fun takePhoto(requestId: Long)
}

@Composable
expect fun rememberMultipleImagePickerLauncher(
    maxImages: Int,
    onImagesPicked: (Long, List<PickedImage>) -> Unit,
    onError: (Long, ImageSelectionError) -> Unit,
): MultipleImagePickerLauncher
