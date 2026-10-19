package com.mirabelle.app.images

import androidx.compose.runtime.*
import com.mirabelle.app.IosApplication
import platform.Foundation.NSUUID

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher {
    val picked by rememberUpdatedState(onImagePicked)
    return remember {
        object : ImagePickerLauncher {
            override fun pickFromLibrary() = pick(false)

            override fun takePhoto() = pick(true)

            private fun pick(camera: Boolean) {
                IosApplication.services.pickImage(camera) { bytes, _ ->
                    if (bytes != null)
                        picked(
                            PickedImage(
                                NSUUID.UUID().UUIDString,
                                "ios-photo.jpg",
                                "image/jpeg",
                                bytes,
                            )
                        )
                }
            }
        }
    }
}
