package com.mirabelle.app.video

import androidx.compose.runtime.Composable

@Composable actual fun rememberVideoPicker(onPicked: (LocalVideo) -> Unit): (() -> Unit)? = null

internal actual val supportsPublicVideoLinks: Boolean = false

internal actual suspend fun openDownloadedVideo(
    write: suspend (append: (ByteArray, Int) -> Unit) -> Unit
): LocalVideo = throw LocalVideoError("video_unavailable")
