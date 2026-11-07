package com.mirabelle.app.images

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.mirabelle.shared.dto.MAX_RECIPE_PHOTOS_BYTES
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

@Composable
actual fun rememberMultipleImagePickerLauncher(
    maxImages: Int,
    onImagesPicked: (Long, List<PickedImage>) -> Unit,
    onError: (Long, ImageSelectionError) -> Unit,
): MultipleImagePickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onImagesPicked)
    val failed by rememberUpdatedState(onError)
    val limit by rememberUpdatedState(maxImages)
    var libraryRequest by rememberSaveable { mutableStateOf<Long?>(null) }
    var cameraRequest by
        rememberSaveable(stateSaver = cameraRequestSaver) {
            mutableStateOf<Pair<Long, File>?>(null)
        }
    val library =
        rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            val requestId = libraryRequest
            libraryRequest = null
            if (requestId != null && uris.isNotEmpty()) {
                if (uris.size > limit) failed(requestId, ImageSelectionError.Count)
                else
                    scope.launch {
                        try {
                            val photos =
                                withContext(Dispatchers.IO) {
                                    var total = 0L
                                    uris.map { uri ->
                                        readLibraryPhoto(
                                                context,
                                                uri,
                                                minOf(
                                                    MAX_IMAGE_BYTES.toLong(),
                                                    MAX_RECIPE_PHOTOS_BYTES - total,
                                                ),
                                            )
                                            .also { total += requireNotNull(it.bytes).size }
                                    }
                                }
                            picked(requestId, photos)
                        } catch (failure: Exception) {
                            if (failure is CancellationException) throw failure
                            failed(
                                requestId,
                                if (failure is ImageTooLarge) ImageSelectionError.Size
                                else ImageSelectionError.Read,
                            )
                        }
                    }
            }
        }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val request = cameraRequest
            cameraRequest = null
            if (request != null) {
                if (!success) request.second.delete()
                else
                    scope
                        .launch {
                            try {
                                val photo =
                                    withContext(Dispatchers.IO) {
                                        PickedImage(
                                            UUID.randomUUID().toString(),
                                            "camera-image.jpg",
                                            "image/jpeg",
                                            readCameraImage(request.second),
                                        )
                                    }
                                picked(request.first, listOf(photo))
                            } catch (failure: Exception) {
                                if (failure is CancellationException) throw failure
                                failed(
                                    request.first,
                                    if (failure is ImageTooLarge) ImageSelectionError.Size
                                    else ImageSelectionError.Read,
                                )
                            } finally {
                                request.second.delete()
                            }
                        }
                        .invokeOnCompletion { request.second.delete() }
            }
        }
    return remember(library, camera) {
        object : MultipleImagePickerLauncher {
            override fun pickFromLibrary(requestId: Long) {
                if (libraryRequest != null || cameraRequest != null) return
                libraryRequest = requestId
                try {
                    library.launch("image/*")
                } catch (failure: Exception) {
                    libraryRequest = null
                    failed(requestId, ImageSelectionError.Read)
                }
            }

            override fun takePhoto(requestId: Long) {
                if (libraryRequest != null || cameraRequest != null) return
                try {
                    val file = createCameraImageFile(context)
                    cameraRequest = requestId to file
                    camera.launch(
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.camera-images",
                            file,
                        )
                    )
                } catch (failure: Exception) {
                    cameraRequest?.second?.delete()
                    cameraRequest = null
                    failed(requestId, ImageSelectionError.Read)
                }
            }
        }
    }
}

internal fun readLibraryPhoto(context: Context, uri: Uri, maxBytes: Long): PickedImage {
    val bytes =
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            ByteArrayOutputStream().use { output ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size().toLong() + count > maxBytes) throw ImageTooLarge()
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
    require(bytes.isNotEmpty())
    return PickedImage(
        UUID.randomUUID().toString(),
        "library-image",
        context.contentResolver.getType(uri) ?: "image/jpeg",
        bytes,
    )
}

private val cameraRequestSaver =
    listSaver<Pair<Long, File>?, Any>(
        save = { request -> request?.let { listOf(it.first, it.second.path) } ?: emptyList() },
        restore = { values ->
            if (values.isEmpty()) null else (values[0] as Long) to File(values[1] as String)
        },
    )

internal fun createCameraImageFile(context: Context): File {
    val directory = File(context.cacheDir, "camera-images").apply { mkdirs() }
    directory
        .listFiles()
        ?.filter {
            it.name.startsWith("capture-") &&
                it.lastModified() < System.currentTimeMillis() - 86_400_000
        }
        ?.forEach { it.delete() }
    return File.createTempFile("capture-", ".jpg", directory)
}
