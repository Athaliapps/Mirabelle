package com.mirabelle.app.files

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_ARCHIVE_BYTES = 104_857_600

private class ArchiveTooLarge : Exception()

@Composable
actual fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit,
    onError: (ArchiveFileError) -> Unit,
): ArchiveFilePickerLauncher {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onError)
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    try {
                        val file =
                            withContext(Dispatchers.IO) {
                                var name = "mirabelle-archive.zip"
                                resolver
                                    .query(
                                        uri,
                                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                                        null,
                                        null,
                                        null,
                                    )
                                    ?.use { cursor ->
                                        if (cursor.moveToFirst()) {
                                            val nameIndex =
                                                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                            if (nameIndex >= 0)
                                                name = cursor.getString(nameIndex) ?: name
                                            val sizeIndex =
                                                cursor.getColumnIndex(OpenableColumns.SIZE)
                                            if (
                                                sizeIndex >= 0 &&
                                                    !cursor.isNull(sizeIndex) &&
                                                    cursor.getLong(sizeIndex) > MAX_ARCHIVE_BYTES
                                            )
                                                throw ArchiveTooLarge()
                                        }
                                    }
                                val bytes =
                                    requireNotNull(resolver.openInputStream(uri)).use { input ->
                                        ByteArrayOutputStream().use { output ->
                                            val buffer = ByteArray(8192)
                                            while (true) {
                                                val count = input.read(buffer)
                                                if (count < 0) break
                                                if (
                                                    output.size().toLong() + count >
                                                        MAX_ARCHIVE_BYTES
                                                )
                                                    throw ArchiveTooLarge()
                                                output.write(buffer, 0, count)
                                            }
                                            output.toByteArray()
                                        }
                                    }
                                PickedArchiveFile(name, bytes)
                            }
                        picked(file)
                    } catch (failure: Exception) {
                        if (failure is CancellationException) throw failure
                        failed(
                            if (failure is ArchiveTooLarge) ArchiveFileError.TooLarge
                            else ArchiveFileError.Read
                        )
                    }
                }
        }
    return remember(launcher) {
        object : ArchiveFilePickerLauncher {
            override fun pickArchive() {
                try {
                    launcher.launch(
                        arrayOf(
                            "application/zip",
                            "application/x-zip-compressed",
                            "application/octet-stream",
                        )
                    )
                } catch (_: Exception) {
                    failed(ArchiveFileError.Read)
                }
            }
        }
    }
}

@Composable
actual fun rememberArchiveFileSaver(onError: (ArchiveFileError) -> Unit): ArchiveFileSaverLauncher {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    val failed by rememberUpdatedState(onError)
    // Only the path enters saved state; archive bytes must never enter Android's state bundle.
    // This temporary file belongs to an explicit export and is removed after saving/cancellation.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/zip")
        ) { uri ->
            val path = pendingPath
            pendingPath = null
            scope.launch {
                try {
                    if (uri != null) {
                        withContext(Dispatchers.IO) {
                            val source = File(requireNotNull(path))
                            requireNotNull(resolver.openOutputStream(uri, "w")).use { output ->
                                source.inputStream().use { input -> input.copyTo(output) }
                            }
                        }
                    }
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    failed(ArchiveFileError.Write)
                } finally {
                    path?.let { File(it).delete() }
                }
            }
        }
    return remember(launcher) {
        object : ArchiveFileSaverLauncher {
            override fun save(fileName: String, bytes: ByteArray) {
                scope.launch {
                    var temporary: File? = null
                    try {
                        val file =
                            withContext(Dispatchers.IO) {
                                val directory =
                                    File(context.cacheDir, "archive-transfers").apply { mkdirs() }
                                directory
                                    .listFiles()
                                    ?.filter {
                                        it.lastModified() < System.currentTimeMillis() - 86_400_000
                                    }
                                    ?.forEach { it.delete() }
                                File.createTempFile("export-", ".zip", directory).also {
                                    temporary = it
                                    it.writeBytes(bytes)
                                }
                            }
                        pendingPath = file.absolutePath
                        launcher.launch(fileName)
                    } catch (failure: Exception) {
                        temporary?.delete()
                        pendingPath = null
                        if (failure is CancellationException) throw failure
                        failed(ArchiveFileError.Write)
                    }
                }
            }
        }
    }
}
