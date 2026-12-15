package com.mirabelle.app.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat

internal data class AndroidVideoShare(
    val text: String,
    val uri: Uri? = null,
    val hasVideo: Boolean = false,
)

internal fun readVideoShare(intent: Intent): AndroidVideoShare? {
    if (
        intent.action != Intent.ACTION_SEND ||
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
    )
        return null
    val mime = intent.type.orEmpty()
    val clip = intent.clipData
    val hasVideo = mime.startsWith("video/") || clip?.description?.hasMimeType("video/*") == true
    if (!hasVideo && !mime.startsWith("text/")) return null

    val extra = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    val parts = linkedSetOf<String>()
    if (extra.isNotEmpty()) parts.add(extra)
    var stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
    if (clip != null) {
        for (index in 0 until clip.itemCount) {
            val item = clip.getItemAt(index)
            val text = item.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() && !extra.contains(text)) parts.add(text)
            val uri = item.uri ?: continue
            if (uri.scheme == "content" && stream == null) stream = uri
            if (uri.scheme == "https" && parts.none { it.contains(uri.toString()) }) {
                parts.add(uri.toString())
            }
        }
    }
    val text = parts.joinToString("\n")
    if (!hasVideo) return text.takeIf { it.isNotBlank() }?.let { AndroidVideoShare(it) }
    return AndroidVideoShare(text, stream, true)
}

fun receiveAndroidVideoShare(context: Context, intent: Intent) {
    val share =
        try {
            readVideoShare(intent)
        } catch (_: android.os.BadParcelableException) {
            null
        } ?: return
    val video = if (share.hasVideo) AndroidVideo(context.applicationContext, share.uri) else null
    VideoShares.receive(share.text, video)
}

@Composable
actual fun rememberVideoPicker(onPicked: (LocalVideo) -> Unit): (() -> Unit)? {
    val context = LocalContext.current.applicationContext
    val picked by rememberUpdatedState(onPicked)
    val launcher =
        rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            if (uri != null) picked(AndroidVideo(context, uri))
        }
    return remember(launcher, context) {
        {
            try {
                launcher.launch(PickVisualMediaRequest(PickVisualMedia.VideoOnly))
            } catch (_: RuntimeException) {
                picked(AndroidVideo(context, null))
            }
        }
    }
}
