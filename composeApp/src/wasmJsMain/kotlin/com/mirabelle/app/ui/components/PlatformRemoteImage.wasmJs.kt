package com.mirabelle.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest

@Composable
actual fun PlatformRemoteImage(
    url: String,
    modifier: Modifier,
    contentDescription: String?,
    contentScale: ContentScale,
    onClick: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    clipRadius: Dp?,
    topStartLabel: String?,
    onTopEndAction: (() -> Unit)?,
    topEndActionContentDescription: String?,
    isTopEndActionLoading: Boolean,
) {
    val context = LocalPlatformContext.current
    val authHeader = url.mediaAuthorizationHeader()
    val model =
        remember(url, authHeader) {
            ImageRequest.Builder(context)
                .data(url)
                .apply {
                    authHeader?.let {
                        httpHeaders(NetworkHeaders.Builder().set("Authorization", it).build())
                    }
                }
                .build()
        }
    // Draw in the Compose canvas so dialogs, clipping and image controls share one layer.
    // WebElementView puts the image above modal dialogs and intercepts their controls.
    val imageModifier = clipRadius?.let { modifier.clip(RoundedCornerShape(it)) } ?: modifier
    Box(modifier = imageModifier) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
        )
        RemoteImageTopStartLabel(
            label = topStartLabel,
            modifier = Modifier.align(Alignment.TopStart),
        )
        RemoteImageTopEndActionChip(
            onClick = onTopEndAction,
            contentDescription = topEndActionContentDescription,
            isLoading = isTopEndActionLoading,
            modifier = Modifier.align(Alignment.TopEnd),
        )
    }
}
