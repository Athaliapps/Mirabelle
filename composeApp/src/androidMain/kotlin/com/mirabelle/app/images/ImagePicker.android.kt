package com.mirabelle.app.images

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.image_picker_error
import mirabelle.composeapp.generated.resources.image_picker_too_large
import org.jetbrains.compose.resources.stringResource

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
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
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val file = cameraPath?.let(::File)
            cameraPath = null
            if (file != null && success)
                scope
                    .launch {
                        try {
                            val image =
                                withContext(Dispatchers.IO) {
                                    PickedImage(
                                        uploadKey = UUID.randomUUID().toString(),
                                        fileName = "camera-image.jpg",
                                        contentType = "image/jpeg",
                                        bytes = readCameraImage(file),
                                    )
                                }
                            picked(image)
                        } catch (failure: Exception) {
                            reportError(failure)
                        }
                    }
                    .invokeOnCompletion { file.delete() }
            else file?.delete()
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
                if (cameraPath != null) return
                try {
                    val directory = File(context.cacheDir, "camera-images").apply { mkdirs() }
                    // Interrupted captures can survive process death; keep them only briefly.
                    directory
                        .listFiles()
                        ?.filter {
                            it.name.startsWith("capture-") &&
                                it.lastModified() < System.currentTimeMillis() - 86_400_000
                        }
                        ?.forEach { it.delete() }
                    val file = File.createTempFile("capture-", ".jpg", directory)
                    cameraPath = file.path
                    val uri =
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.camera-images",
                            file,
                        )
                    cameraLauncher.launch(uri)
                } catch (failure: Exception) {
                    cameraPath?.let { File(it).delete() }
                    cameraPath = null
                    currentReportError(failure)
                }
            }
        }
    }
}
