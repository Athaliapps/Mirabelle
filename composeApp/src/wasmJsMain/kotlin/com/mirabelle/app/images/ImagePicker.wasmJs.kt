package com.mirabelle.app.images

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Composable
actual fun rememberImagePickerLauncher(
    maxEdge: Int?,
    onImagePicked: (PickedImage) -> Unit,
): ImagePickerLauncher =
    remember(maxEdge, onImagePicked) {
        object : ImagePickerLauncher {
            override fun pickFromLibrary() {
                launchImagePicker(capture = false, maxEdge = maxEdge ?: 0) {
                    fileName,
                    contentType,
                    base64 ->
                    onImagePicked(fileName.toPickedImage(contentType, base64))
                }
            }

            override fun takePhoto() {
                launchImagePicker(capture = true, maxEdge = maxEdge ?: 0) {
                    fileName,
                    contentType,
                    base64 ->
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
    """(capture, maxEdge, onPicked) => {
        const input = document.createElement('input');
        input.type = 'file';
        input.accept = 'image/*';
        if (capture) input.capture = 'environment';
        input.style.display = 'none';
        document.body.appendChild(input);
        input.oncancel = () => input.remove();
        input.onchange = async () => {
            const file = input.files[0];
            try {
                if (!file) return;
                const photo = maxEdge ? await resizePhoto(file) : file;
                const result = await new Promise((resolve, reject) => {
                    const reader = new FileReader();
                    reader.onload = () => resolve(String(reader.result));
                    reader.onerror = reject;
                    reader.onabort = reject;
                    reader.readAsDataURL(photo);
                });
                const base64 = result.substring(result.indexOf(',') + 1);
                const name = maxEdge ? (file.name.replace(/\.[^.]+$/, '') || 'image') + '.jpg' : file.name;
                onPicked(name || 'image', photo.type || 'image/jpeg', base64);
            } catch (_) {
                return;
            } finally {
                input.remove();
            }
        };

        async function resizePhoto(file) {
            const url = URL.createObjectURL(file);
            try {
                const image = new Image();
                image.src = url;
                await image.decode();
                const scale = Math.min(1, maxEdge / Math.max(image.naturalWidth, image.naturalHeight));
                const canvas = document.createElement('canvas');
                canvas.width = Math.max(1, Math.round(image.naturalWidth * scale));
                canvas.height = Math.max(1, Math.round(image.naturalHeight * scale));
                const context = canvas.getContext('2d', { alpha: false });
                context.fillStyle = 'white';
                context.fillRect(0, 0, canvas.width, canvas.height);
                context.drawImage(image, 0, 0, canvas.width, canvas.height);
                return await new Promise((resolve, reject) => {
                    canvas.toBlob(blob => blob?.type === 'image/jpeg' ? resolve(blob) : reject(), 'image/jpeg', 0.86);
                });
            } finally {
                URL.revokeObjectURL(url);
            }
        }
        input.click();
    }"""
)
private external fun launchImagePicker(
    capture: Boolean,
    maxEdge: Int,
    onPicked: (fileName: String, contentType: String, base64: String) -> Unit,
)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("() => Date.now().toString()")
private external fun currentMillis(): String
