package com.mirabelle.app.files

import androidx.compose.runtime.Composable

data class PickedArchiveFile(val fileName: String, val bytes: ByteArray)

interface ArchiveFilePickerLauncher {
    fun pickArchive()
}

@Composable
expect fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit
): ArchiveFilePickerLauncher

expect fun downloadArchiveFile(fileName: String, bytes: ByteArray)
