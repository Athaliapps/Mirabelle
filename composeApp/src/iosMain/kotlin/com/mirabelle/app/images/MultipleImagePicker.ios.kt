package com.mirabelle.app.images

import androidx.compose.runtime.*
import com.mirabelle.app.IosApplication
import platform.Foundation.NSUUID

@Composable
actual fun rememberMultipleImagePickerLauncher(
    maxImages: Int,
    onImagesPicked: (Long, List<PickedImage>) -> Unit,
    onError: (Long, ImageSelectionError) -> Unit,
): MultipleImagePickerLauncher {
    val picked by rememberUpdatedState(onImagesPicked)
    val failed by rememberUpdatedState(onError)
    val limit by rememberUpdatedState(maxImages)
    return remember {
        object : MultipleImagePickerLauncher {
            override fun pickFromLibrary(requestId: Long) = pick(requestId, false)

            override fun takePhoto(requestId: Long) = pick(requestId, true)

            private fun pick(requestId: Long, camera: Boolean) {
                IosApplication.services.pickImages(camera, if (camera) 1 else limit) { photos, error
                    ->
                    if (error != null)
                        failed(
                            requestId,
                            when (error) {
                                "count" -> ImageSelectionError.Count
                                "size" -> ImageSelectionError.Size
                                else -> ImageSelectionError.Read
                            },
                        )
                    else if (photos != null)
                        picked(
                            requestId,
                            photos.map {
                                PickedImage(
                                    NSUUID.UUID().UUIDString,
                                    "ios-photo.jpg",
                                    "image/jpeg",
                                    it,
                                )
                            },
                        )
                }
            }
        }
    }
}
