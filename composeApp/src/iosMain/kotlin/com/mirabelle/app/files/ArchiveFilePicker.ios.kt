package com.mirabelle.app.files

import androidx.compose.runtime.*
import com.mirabelle.app.IosApplication

@Composable
actual fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit,
    onError: (ArchiveFileError) -> Unit,
): ArchiveFilePickerLauncher {
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onError)
    return remember {
        object : ArchiveFilePickerLauncher {
            override fun pickArchive() {
                IosApplication.services.importArchive { name, bytes, error ->
                    if (bytes != null)
                        picked(PickedArchiveFile(name ?: "mirabelle-archive.zip", bytes))
                    else if (error != null)
                        failed(
                            if (error == "too_large") ArchiveFileError.TooLarge
                            else ArchiveFileError.Read
                        )
                }
            }
        }
    }
}

@Composable
actual fun rememberArchiveFileSaver(onError: (ArchiveFileError) -> Unit): ArchiveFileSaverLauncher {
    val failed by rememberUpdatedState(onError)
    return remember {
        object : ArchiveFileSaverLauncher {
            override fun save(fileName: String, bytes: ByteArray) {
                IosApplication.services.exportArchive(fileName, bytes) { error ->
                    if (error != null) failed(ArchiveFileError.Write)
                }
            }
        }
    }
}
