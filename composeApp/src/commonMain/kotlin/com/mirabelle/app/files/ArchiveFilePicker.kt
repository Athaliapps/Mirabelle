package com.mirabelle.app.files

import androidx.compose.runtime.Composable

data class PickedArchiveFile(val fileName: String, val bytes: ByteArray)

enum class ArchiveFileError {
    Read,
    Write,
    TooLarge,
    Unavailable,
}

interface ArchiveFilePickerLauncher {
    fun pickArchive()
}

interface ArchiveFileSaverLauncher {
    fun save(fileName: String, bytes: ByteArray)
}

@Composable
expect fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit,
    onError: (ArchiveFileError) -> Unit,
): ArchiveFilePickerLauncher

@Composable
expect fun rememberArchiveFileSaver(onError: (ArchiveFileError) -> Unit): ArchiveFileSaverLauncher
