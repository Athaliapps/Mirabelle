package com.mirabelle.app.images

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.image_picker_error
import mirabelle.composeapp.generated.resources.image_picker_too_large
import org.jetbrains.compose.resources.stringResource

// Match the default server upload limit without loading an unbounded document into memory.
private const val MAX_IMAGE_BYTES = 12_582_912

private class ImageTooLarge : Exception()

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onImagePicked)
    val errorMessage by rememberUpdatedState(stringResource(Res.string.image_picker_error))
    val tooLargeMessage by rememberUpdatedState(stringResource(Res.string.image_picker_too_large))
    val reportError: (Exception) -> Unit = { failure ->
        if (failure is CancellationException) throw failure
        Toast.makeText(
                context,
                if (failure is ImageTooLarge) tooLargeMessage else errorMessage,
                Toast.LENGTH_LONG,
            )
            .show()
    }
    val libraryLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null)
                scope.launch {
                    try {
                        val image =
                            withContext(Dispatchers.IO) {
                                val bytes =
                                    requireNotNull(context.contentResolver.openInputStream(uri))
                                        .use { input ->
                                            ByteArrayOutputStream().use { output ->
                                                val buffer = ByteArray(8192)
                                                while (true) {
                                                    val count = input.read(buffer)
                                                    if (count < 0) break
                                                    if (
                                                        output.size().toLong() + count >
                                                            MAX_IMAGE_BYTES
                                                    )
                                                        throw ImageTooLarge()
                                                    output.write(buffer, 0, count)
                                                }
                                                output.toByteArray()
                                            }
                                        }
                                require(bytes.isNotEmpty())
                                PickedImage(
                                    uploadKey = UUID.randomUUID().toString(),
                                    fileName = "library-image.jpg",
                                    contentType =
                                        context.contentResolver.getType(uri) ?: "image/jpeg",
                                    bytes = bytes,
                                )
                            }
                        picked(image)
                    } catch (failure: Exception) {
                        reportError(failure)
                    }
                }
        }
    val cameraLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
            bitmap: Bitmap? ->
            if (bitmap != null)
                scope.launch {
                    try {
                        val image =
                            withContext(Dispatchers.Default) {
                                val bytes =
                                    ByteArrayOutputStream().use { output ->
                                        check(
                                            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
                                        )
                                        output.toByteArray()
                                    }
                                PickedImage(
                                    uploadKey = UUID.randomUUID().toString(),
                                    fileName = "camera-image.jpg",
                                    contentType = "image/jpeg",
                                    bytes = bytes,
                                )
                            }
                        picked(image)
                    } catch (failure: Exception) {
                        reportError(failure)
                    }
                }
        }

    val currentReportError by rememberUpdatedState(reportError)
    return remember(libraryLauncher, cameraLauncher) {
        object : ImagePickerLauncher {
            override fun pickFromLibrary() {
                try {
                    libraryLauncher.launch("image/*")
                } catch (failure: Exception) {
                    currentReportError(failure)
                }
            }

            override fun takePhoto() {
                try {
                    cameraLauncher.launch(null)
                } catch (failure: Exception) {
                    currentReportError(failure)
                }
            }
        }
    }
}
