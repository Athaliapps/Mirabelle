package com.mirabelle.app.images

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.util.UUID

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val libraryLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri ?: return@rememberLauncherForActivityResult
            val bytes =
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@rememberLauncherForActivityResult
            onImagePicked(
                PickedImage(
                    uploadKey = UUID.randomUUID().toString(),
                    fileName = "library-image.jpg",
                    contentType = context.contentResolver.getType(uri) ?: "image/jpeg",
                    bytes = bytes,
                )
            )
        }
    val cameraLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
            bitmap: Bitmap? ->
            bitmap ?: return@rememberLauncherForActivityResult
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            onImagePicked(
                PickedImage(
                    uploadKey = UUID.randomUUID().toString(),
                    fileName = "camera-image.jpg",
                    contentType = "image/jpeg",
                    bytes = output.toByteArray(),
                )
            )
        }

    return remember(libraryLauncher, cameraLauncher) {
        object : ImagePickerLauncher {
            override fun pickFromLibrary() {
                libraryLauncher.launch("image/*")
            }

            override fun takePhoto() {
                cameraLauncher.launch(null)
            }
        }
    }
}
