package com.mirabelle.shared.repository

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.koin.core.context.GlobalContext

@SuppressLint("SetJavaScriptEnabled")
internal actual suspend fun readWatchTranscript(videoId: String): String? =
    withContext(Dispatchers.Main) {
        optionalTranscript {
            val url = watchAddress(videoId)
            val context = GlobalContext.get().get<Context>()
            val page = WebView(context.applicationContext)
            try {
                page.webViewClient = TranscriptClient()
                page.settings.apply {
                    allowFileAccess = false
                    allowContentAccess = false
                    setGeolocationEnabled(false)
                    mediaPlaybackRequiresUserGesture = true
                    blockNetworkImage = true
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    javaScriptCanOpenWindowsAutomatically = false
                    javaScriptEnabled = true
                }
                CookieManager.getInstance().setAcceptThirdPartyCookies(page, false)
                page.layout(0, 0, 1240, 880)
                page.loadUrl(url)
                readTranscriptPanel(videoId) { script ->
                    suspendCancellableCoroutine { continuation ->
                        page.evaluateJavascript(script) { result ->
                            val text =
                                result
                                    ?.takeIf { it.length <= 1_500_000 }
                                    ?.let {
                                        runCatching { Json.decodeFromString<String?>(it) }
                                            .getOrNull()
                                    }
                            if (continuation.isActive) continuation.resume(text)
                        }
                    }
                }
            } finally {
                page.stopLoading()
                page.destroy()
            }
        }
    }

private class TranscriptClient : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        val url = request.url
        val allowed =
            url.scheme == "https" &&
                url.host in setOf("www.youtube.com", "i.ytimg.com", "www.gstatic.com") &&
                url.port in setOf(-1, 443) &&
                url.userInfo == null
        if (allowed) return null
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(byteArrayOf()))
    }
}
