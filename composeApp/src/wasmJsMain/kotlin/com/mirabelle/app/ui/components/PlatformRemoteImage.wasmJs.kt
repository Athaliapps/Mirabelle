package com.mirabelle.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.WebElementView
import kotlinx.browser.document
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLImageElement
import org.w3c.dom.events.Event

private var remoteImageLoadToken = 0

@OptIn(ExperimentalComposeUiApi::class)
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
    WebElementView(
        factory = {
            (document.createElement("div") as HTMLElement).apply {
                style.width = "100%"
                style.height = "100%"
                style.position = "relative"
                style.backgroundColor = "#F5EFE6"
                style.setProperty("pointer-events", "none")

                appendChild(
                    (document.createElement("img") as HTMLImageElement).apply {
                        style.width = "100%"
                        style.height = "100%"
                        style.display = "block"
                        style.setProperty("pointer-events", "none")
                    }
                )
                appendChild(
                    (document.createElement("button") as HTMLButtonElement).apply {
                        innerHTML =
                            """
                            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
                              <path d="M3 6h18" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>
                              <path d="M8 6V4h8v2" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>
                              <path d="M6.5 6l1 14h9l1-14" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>
                              <path d="M10 10v6M14 10v6" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>
                            </svg>
                            """
                                .trimIndent()
                        setAttribute("aria-label", "Delete image")
                        style.position = "absolute"
                        style.top = "5px"
                        style.right = "5px"
                        style.width = "36px"
                        style.height = "36px"
                        style.display = "flex"
                        style.alignItems = "center"
                        style.justifyContent = "center"
                        style.borderRadius = "999px"
                        style.border = "2px solid white"
                        style.backgroundColor = "#7A1818"
                        style.color = "white"
                        style.padding = "0"
                        style.cursor = "pointer"
                        style.boxShadow = "0 2px 8px rgba(0,0,0,.25)"
                        style.setProperty("pointer-events", "auto")
                    }
                )
                appendChild(
                    (document.createElement("div") as HTMLElement).apply {
                        style.position = "absolute"
                        style.top = "16px"
                        style.left = "16px"
                        style.height = "36px"
                        style.display = "none"
                        style.alignItems = "center"
                        style.justifyContent = "center"
                        style.borderRadius = "999px"
                        style.border = "1px solid #E8D9C6"
                        style.backgroundColor = "rgba(253, 251, 248, .94)"
                        style.color = "#2A2420"
                        style.padding = "0 12px"
                        style.fontSize = "14px"
                        style.fontWeight = "700"
                        style.lineHeight = "18px"
                        style.boxSizing = "border-box"
                        style.setProperty("pointer-events", "none")
                    }
                )
                appendChild(
                    (document.createElement("button") as HTMLButtonElement).apply {
                        style.position = "absolute"
                        style.top = "16px"
                        style.right = "16px"
                        style.width = "42px"
                        style.height = "42px"
                        style.display = "none"
                        style.alignItems = "center"
                        style.justifyContent = "center"
                        style.borderRadius = "999px"
                        style.border = "1px solid rgba(255,255,255,.72)"
                        style.backgroundColor = "#C1613A"
                        style.color = "white"
                        style.padding = "0"
                        style.cursor = "pointer"
                        style.boxShadow = "0 2px 8px rgba(0,0,0,.12)"
                        style.setProperty("pointer-events", "auto")
                    }
                )
            }
        },
        modifier = modifier,
        onReset = { root -> resetRemoteImageElement(root) },
        onRelease = { root -> releaseRemoteImageElement(root) },
        update = { root ->
            root.style.display = "block"
            root.style.visibility = "visible"
            (root.parentElement as? HTMLElement)?.let { wrapper ->
                wrapper.style.display = "block"
                wrapper.style.visibility = "visible"
                wrapper.style.setProperty("pointer-events", "none")
            }
            val image = root.children.item(0) as HTMLImageElement
            val removeButton = root.children.item(1) as HTMLButtonElement
            val topStart = root.children.item(2) as HTMLElement
            val topEndButton = root.children.item(3) as HTMLButtonElement
            val radius = clipRadius?.value?.let { "${it}px" } ?: "0"
            root.style.borderRadius = radius
            root.style.setProperty("overflow", if (clipRadius == null) "visible" else "hidden")
            root.style.setProperty("pointer-events", "none")
            if (url.contains("/media/images/")) {
                loadAuthenticatedImage(
                    root,
                    url,
                    url.mediaAuthorizationHeader().orEmpty(),
                    "${++remoteImageLoadToken}",
                )
            } else {
                root.revokeObjectUrl()
                image.src = url
            }
            image.alt = contentDescription.orEmpty()
            image.style.objectFit = if (contentScale == ContentScale.Crop) "cover" else "contain"
            image.style.setProperty("pointer-events", "none")
            image.style.cursor = if (onClick == null) "default" else "pointer"
            image.onclick = null
            removeButton.style.display = if (onRemove == null) "none" else "flex"
            removeButton.onclick =
                if (onRemove == null) null
                else {
                    { event: Event ->
                        event.stopPropagation()
                        onRemove()
                        null
                    }
                }
            topStart.textContent = topStartLabel.orEmpty()
            topStart.style.display = if (topStartLabel == null) "none" else "flex"

            topEndButton.innerHTML =
                if (isTopEndActionLoading) {
                    """
                    <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">
                      <circle cx="12" cy="12" r="8" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-dasharray="32 18"/>
                    </svg>
                    """
                        .trimIndent()
                } else {
                    """
                    <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
                      <circle cx="9" cy="20" r="1.5" fill="currentColor"/>
                      <circle cx="17" cy="20" r="1.5" fill="currentColor"/>
                      <path d="M3 4h2l2.2 10.5a2 2 0 0 0 2 1.5h7.7a2 2 0 0 0 1.9-1.4L21 8H7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
                    </svg>
                    """
                        .trimIndent()
                }
            topEndButton.setAttribute(
                "aria-label",
                topEndActionContentDescription ?: "Add to shopping list",
            )
            topEndButton.style.display = if (onTopEndAction == null) "none" else "flex"
            topEndButton.style.cursor =
                if (isTopEndActionLoading || onTopEndAction == null) "default" else "pointer"
            topEndButton.style.opacity = if (isTopEndActionLoading) ".82" else "1"
            topEndButton.onclick =
                if (onTopEndAction == null || isTopEndActionLoading) null
                else {
                    { event: Event ->
                        event.stopPropagation()
                        onTopEndAction()
                        null
                    }
                }
        },
    )
}

private fun resetRemoteImageElement(root: HTMLElement) {
    val image = root.children.item(0) as? HTMLImageElement
    val removeButton = root.children.item(1) as? HTMLButtonElement
    val topStart = root.children.item(2) as? HTMLElement
    val topEndButton = root.children.item(3) as? HTMLButtonElement

    image?.let {
        root.revokeObjectUrl()
        it.src = ""
        it.alt = ""
        it.onclick = null
    }
    removeButton?.let {
        it.onclick = null
        it.style.display = "none"
    }
    topStart?.let {
        it.textContent = ""
        it.style.display = "none"
    }
    topEndButton?.let {
        it.onclick = null
        it.style.display = "none"
    }

    root.style.visibility = "hidden"
    root.style.setProperty("pointer-events", "none")
    (root.parentElement as? HTMLElement)?.let { wrapper ->
        wrapper.style.visibility = "hidden"
        wrapper.style.setProperty("pointer-events", "none")
    }
}

private fun releaseRemoteImageElement(root: HTMLElement) {
    resetRemoteImageElement(root)
    root.style.display = "none"
    (root.parentElement as? HTMLElement)?.let { wrapper ->
        wrapper.style.display = "none"
        wrapper.innerHTML = ""
    }
}

private fun HTMLElement.revokeObjectUrl() {
    val objectUrl = getAttribute("data-object-url")
    if (!objectUrl.isNullOrBlank()) {
        revokeObjectUrl(objectUrl)
        removeAttribute("data-object-url")
    }
}

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun(
    """(root, url, authorization, token) => {
        root.dataset.loadToken = token;
        const image = root.children.item(0);
        const previous = root.dataset.objectUrl;
        if (previous) {
            URL.revokeObjectURL(previous);
            delete root.dataset.objectUrl;
        }
        const headers = authorization ? { "Authorization": authorization } : undefined;
        fetch(url, { credentials: "include", headers })
            .then((response) => {
                if (!response.ok) throw new Error("Image request failed");
                return response.blob();
            })
            .then((blob) => {
                if (root.dataset.loadToken !== token) return;
                const objectUrl = URL.createObjectURL(blob);
                root.dataset.objectUrl = objectUrl;
                image.src = objectUrl;
            })
            .catch(() => {
                if (root.dataset.loadToken === token) image.removeAttribute("src");
            });
    }"""
)
private external fun loadAuthenticatedImage(
    root: HTMLElement,
    url: String,
    authorization: String,
    token: String,
)

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("""(objectUrl) => URL.revokeObjectURL(objectUrl)""")
private external fun revokeObjectUrl(objectUrl: String)
