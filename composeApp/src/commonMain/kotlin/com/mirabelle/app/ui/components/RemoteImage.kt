package com.mirabelle.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import com.mirabelle.app.images.PickedImage
import com.mirabelle.app.theme.Accent
import com.mirabelle.app.theme.BorderRule
import com.mirabelle.app.theme.CardBackground
import com.mirabelle.app.theme.CreamBackground
import com.mirabelle.shared.di.ApiBaseUrl
import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.repository.ClientAuthStore
import com.mirabelle.shared.repository.imagePreviewUrl
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.action_retry
import mirabelle.composeapp.generated.resources.image_load_failed
import mirabelle.composeapp.generated.resources.image_placeholder
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
fun RemoteImage(
    image: ImageDto?,
    modifier: Modifier = Modifier.fillMaxWidth().height(160.dp),
    contentDescription: String? = null,
    placeholderSize: Dp = 28.dp,
    contentScale: ContentScale = ContentScale.Fit,
    onClick: (() -> Unit)? = null,
    clipRadius: Dp? = null,
    topStartLabel: String? = null,
    onTopEndAction: (() -> Unit)? = null,
    topEndActionContentDescription: String? = null,
    isTopEndActionLoading: Boolean = false,
) {
    val background = modifier.background(CreamBackground)
    val clickable = if (onClick == null) background else background.clickable(onClick = onClick)
    val frame = clipRadius?.let { clickable.clip(RoundedCornerShape(it)) } ?: clickable
    Box(frame, contentAlignment = Alignment.Center) {
        if (image == null) {
            Text(stringResource(Res.string.image_placeholder), fontSize = placeholderSize.value.sp)
        } else {
            RemoteImageContent(
                url = image.url.toAbsoluteImageUrl(koinInject<ApiBaseUrl>().value),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
            )
        }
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

@Composable
private fun RemoteImageTopStartLabel(label: String?, modifier: Modifier = Modifier) {
    label ?: return
    Surface(
        modifier = modifier.padding(16.dp).height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = CardBackground.copy(alpha = 0.94f),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderRule),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = com.mirabelle.app.theme.InkPrimary,
            )
        }
    }
}

@Composable
private fun RemoteImageTopEndActionChip(
    onClick: (() -> Unit)?,
    contentDescription: String?,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    onClick ?: return
    Surface(
        modifier =
            modifier
                .padding(16.dp)
                .size(42.dp)
                .clip(CircleShape)
                .clickable(enabled = !isLoading, onClick = onClick),
        shape = CircleShape,
        color = Accent,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.72f)),
        shadowElevation = 1.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    Icons.Outlined.ShoppingCart,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun PickedImagePreview(
    image: PickedImage,
    modifier: Modifier = Modifier.fillMaxWidth().height(160.dp),
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val sourceUrl = image.sourceUrl
    if (image.bytes == null && sourceUrl?.startsWith("http") == true) {
        val baseUrl = koinInject<ApiBaseUrl>().value
        RemoteImageContent(
            url = imagePreviewUrl(baseUrl, sourceUrl),
            contentDescription = contentDescription,
            modifier = modifier.background(CreamBackground),
            contentScale = contentScale,
        )
    } else {
        AsyncImage(
            model = image.bytes ?: sourceUrl,
            contentDescription = contentDescription,
            modifier = modifier.background(CreamBackground),
            contentScale = contentScale,
        )
    }
}

fun String.toAbsoluteImageUrl(baseUrl: String): String =
    if (startsWith("http://") || startsWith("https://")) {
        this
    } else {
        baseUrl.trimEnd('/') + "/" + trimStart('/')
    }

@Composable
private fun RemoteImageContent(
    url: String,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
) {
    val sizeResolver = rememberConstraintsSizeResolver()
    val context = LocalPlatformContext.current
    val authHeader = url.mediaAuthorizationHeader()
    val request =
        remember(context, url, authHeader, sizeResolver) {
            ImageRequest.Builder(context)
                .data(url)
                .size(sizeResolver)
                .apply {
                    authHeader?.let {
                        httpHeaders(NetworkHeaders.Builder().set("Authorization", it).build())
                    }
                }
                .build()
        }
    val painter = rememberAsyncImagePainter(request, contentScale = contentScale)
    val state by painter.state.collectAsState()
    Box(modifier.then(sizeResolver), contentAlignment = Alignment.Center) {
        Image(painter, contentDescription, Modifier.fillMaxSize(), contentScale = contentScale)
        when (state) {
            is AsyncImagePainter.State.Empty,
            is AsyncImagePainter.State.Loading -> CircularProgressIndicator(Modifier.size(24.dp))
            is AsyncImagePainter.State.Error ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.image_load_failed))
                    TextButton(onClick = painter::restart) {
                        Text(stringResource(Res.string.action_retry))
                    }
                }
            is AsyncImagePainter.State.Success -> Unit
        }
    }
}

@Composable
private fun String.mediaAuthorizationHeader(): String? {
    val baseUrl = koinInject<ApiBaseUrl>().value.trimEnd('/')
    val protectedImage =
        startsWith("$baseUrl/media/images/") ||
            startsWith("$baseUrl/api/recipe-images/candidates/") ||
            startsWith("$baseUrl/api/images/preview?")
    return if (protectedImage) ClientAuthStore.authorizationHeaderFor(this) else null
}
