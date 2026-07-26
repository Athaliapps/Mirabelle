package com.mirabelle.app.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit
): ArchiveFilePickerLauncher = remember {
    object : ArchiveFilePickerLauncher {
        override fun pickArchive() {}
    }
}

actual fun downloadArchiveFile(fileName: String, bytes: ByteArray) {}
