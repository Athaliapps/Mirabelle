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
actual fun rememberImagePickerLauncher(
    maxEdge: Int?,
    onImagePicked: (PickedImage) -> Unit,
): ImagePickerLauncher {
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
                                if (maxEdge == null) {
                                    readLibraryPhoto(context, uri, MAX_IMAGE_BYTES.toLong())
                                } else {
                                    readResizedLibraryPhoto(context, uri, maxEdge)
                                }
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
                                        bytes = readCameraImage(file, maxEdge),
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
                    val file = createCameraImageFile(context)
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
