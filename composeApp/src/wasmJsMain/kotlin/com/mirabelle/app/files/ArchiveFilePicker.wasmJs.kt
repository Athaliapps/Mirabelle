package com.mirabelle.app.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Composable
@OptIn(ExperimentalEncodingApi::class)
actual fun rememberArchiveFilePicker(
    onPicked: (PickedArchiveFile) -> Unit,
    onError: (ArchiveFileError) -> Unit,
): ArchiveFilePickerLauncher =
    remember(onPicked) {
        object : ArchiveFilePickerLauncher {
            override fun pickArchive() {
                launchArchivePicker { fileName, base64 ->
                    onPicked(PickedArchiveFile(fileName = fileName, bytes = Base64.decode(base64)))
                }
            }
        }
    }

@OptIn(ExperimentalEncodingApi::class)
@Composable
actual fun rememberArchiveFileSaver(onError: (ArchiveFileError) -> Unit): ArchiveFileSaverLauncher =
    remember(onError) {
        object : ArchiveFileSaverLauncher {
            override fun save(fileName: String, bytes: ByteArray) {
                try {
                    downloadArchive(fileName, Base64.encode(bytes))
                } catch (_: Exception) {
                    onError(ArchiveFileError.Write)
                }
            }
        }
    }

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """(onPicked) => {
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = '.zip,application/zip';
        input.style.display = 'none';
        document.body.appendChild(input);
        input.onchange = () => {
            const file = input.files && input.files[0];
            if (!file) {
                input.remove();
                return;
            }
            const reader = new FileReader();
            reader.onload = () => {
                const result = String(reader.result || '');
                const comma = result.indexOf(',');
                const base64 = comma >= 0 ? result.substring(comma + 1) : result;
                onPicked(file.name || 'mirabelle-archive.zip', base64);
                input.remove();
            };
            reader.onerror = () => input.remove();
            reader.readAsDataURL(file);
        };
        input.click();
    }"""
)
private external fun launchArchivePicker(onPicked: (fileName: String, base64: String) -> Unit)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """(fileName, base64) => {
        const binary = atob(base64);
        const bytes = new Uint8Array(binary.length);
        for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
        const blob = new Blob([bytes], { type: 'application/zip' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = fileName || 'mirabelle-archive.zip';
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }"""
)
private external fun downloadArchive(fileName: String, base64: String)
