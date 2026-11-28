package com.mirabelle.app.images

import androidx.compose.runtime.*
import kotlin.io.encoding.Base64

@Composable
actual fun rememberMultipleImagePickerLauncher(
    maxImages: Int,
    onImagesPicked: (Long, List<PickedImage>) -> Unit,
    onError: (Long, ImageSelectionError) -> Unit,
): MultipleImagePickerLauncher {
    val picked by rememberUpdatedState(onImagesPicked)
    val failed by rememberUpdatedState(onError)
    val limit by rememberUpdatedState(maxImages)
    return remember {
        object : MultipleImagePickerLauncher {
            override fun pickFromLibrary(requestId: Long) = pick(requestId, false)

            override fun takePhoto(requestId: Long) = pick(requestId, true)

            private fun pick(requestId: Long, camera: Boolean) {
                val photos = mutableListOf<PickedImage>()
                launchMultipleImagePicker(
                    camera,
                    if (camera) 1 else limit,
                    onPhoto = { id, name, type, encoded ->
                        photos.add(PickedImage(id, name, type, Base64.decode(encoded)))
                    },
                    onComplete = { picked(requestId, photos.toList()) },
                    onError = { reason ->
                        failed(
                            requestId,
                            when (reason) {
                                "count" -> ImageSelectionError.Count
                                "size" -> ImageSelectionError.Size
                                else -> ImageSelectionError.Read
                            },
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """(capture, maxImages, onPhoto, onComplete, onError) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = 'image/*';
    input.multiple = !capture;
    if (capture) input.capture = 'environment';
    input.style.display = 'none';
    document.body.appendChild(input);
    input.oncancel = () => input.remove();
    input.onchange = async () => {
        const files = Array.from(input.files || []);
        try {
            if (!files.length) return;
            if (files.length > maxImages) { onError('count'); return; }
            if (files.some(file => file.size > 12582912) || files.reduce((sum, file) => sum + file.size, 0) > 25165824) { onError('size'); return; }
            const photos = [];
            for (const file of files) {
                const encoded = await new Promise((resolve, reject) => {
                    const reader = new FileReader();
                    reader.onload = () => resolve(String(reader.result).split(',')[1]);
                    reader.onerror = reject;
                    reader.onabort = reject;
                    reader.readAsDataURL(file);
                });
                photos.push([crypto.randomUUID(), file.name || 'image', file.type || 'image/jpeg', encoded]);
            }
            photos.forEach(photo => onPhoto(...photo));
            onComplete();
        } catch (error) { onError('read'); }
        finally { input.remove(); }
    };
    input.click();
}"""
)
private external fun launchMultipleImagePicker(
    capture: Boolean,
    maxImages: Int,
    onPhoto: (String, String, String, String) -> Unit,
    onComplete: () -> Unit,
    onError: (String) -> Unit,
)
