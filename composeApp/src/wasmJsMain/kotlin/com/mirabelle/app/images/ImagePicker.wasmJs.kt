package com.mirabelle.app.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (PickedImage) -> Unit): ImagePickerLauncher =
    remember(onImagePicked) {
        object : ImagePickerLauncher {
            override fun pickFromLibrary() {
                launchImagePicker(capture = false) { fileName, contentType, base64 ->
                    onImagePicked(fileName.toPickedImage(contentType, base64))
                }
            }

            override fun takePhoto() {
                launchImagePicker(capture = true) { fileName, contentType, base64 ->
                    onImagePicked(fileName.toPickedImage(contentType, base64))
                }
            }
        }
    }

@OptIn(ExperimentalEncodingApi::class)
private fun String.toPickedImage(contentType: String, base64: String): PickedImage =
    PickedImage(
        uploadKey = "upload-${currentMillis()}-${hashCode()}",
        fileName = ifBlank { "image" },
        contentType = contentType.ifBlank { "image/jpeg" },
        bytes = Base64.decode(base64),
    )

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """(capture, onPicked) => {
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = 'image/*';
        if (capture) input.capture = 'environment';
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
                onPicked(file.name || 'image', file.type || 'image/jpeg', base64);
                input.remove();
            };
            reader.onerror = () => input.remove();
            reader.readAsDataURL(file);
        };
        input.click();
    }"""
)
private external fun launchImagePicker(
    capture: Boolean,
    onPicked: (fileName: String, contentType: String, base64: String) -> Unit,
)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("() => Date.now().toString()")
private external fun currentMillis(): String
