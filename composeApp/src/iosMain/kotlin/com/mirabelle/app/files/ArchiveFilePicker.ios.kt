package com.mirabelle.app.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit,
    onError: (ArchiveFileError) -> Unit,
): ArchiveFilePickerLauncher =
    remember(onError) {
        object : ArchiveFilePickerLauncher {
            override fun pickArchive() {
                onError(ArchiveFileError.Unavailable)
            }
        }
    }

@Composable
actual fun rememberArchiveFileSaver(onError: (ArchiveFileError) -> Unit): ArchiveFileSaverLauncher =
    remember(onError) {
        object : ArchiveFileSaverLauncher {
            override fun save(fileName: String, bytes: ByteArray) {
                onError(ArchiveFileError.Unavailable)
            }
        }
    }
