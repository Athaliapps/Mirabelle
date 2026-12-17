package com.mirabelle.shared.repository

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import org.koin.core.context.GlobalContext

// Android applies the cookie policy to all WebViews in the app.
private val transcriptMutex = Mutex()

internal actual suspend fun readWatchTranscript(videoId: String): String? =
    withContext(Dispatchers.Main) {
        optionalTranscript {
            val url = watchAddress(videoId)
            val context = GlobalContext.get().get<Context>()
            transcriptMutex.withLock {
                val cookies = CookieManager.getInstance()
                val previous = cookies.acceptCookie()
                try {
                    cookies.setAcceptCookie(false)
                    if (cookies.acceptCookie()) return@withLock null
                    readGuestPage(context.applicationContext, cookies, videoId, url)
                } finally {
                    cookies.setAcceptCookie(previous)
                }
            }
        }
    }

@SuppressLint("SetJavaScriptEnabled")
private suspend fun readGuestPage(
    context: Context,
    cookies: CookieManager,
    videoId: String,
    url: String,
): String? {
    val page = WebView(context)
    try {
        page.webViewClient = TranscriptClient(url)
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
        cookies.setAcceptThirdPartyCookies(page, false)
        page.layout(0, 0, 1240, 880)
        page.loadUrl(url)
        return readTranscriptPanel(videoId) { script -> page.evaluateTranscript(script) }
    } finally {
        try {
            page.stopLoading()
        } finally {
            page.destroy()
        }
    }
}

private suspend fun WebView.evaluateTranscript(script: String): String? =
    suspendCancellableCoroutine { continuation ->
        evaluateJavascript(script) { result ->
            val text =
                result
                    ?.takeIf { it.length <= 1_500_000 }
                    ?.let { runCatching { Json.decodeFromString<String?>(it) }.getOrNull() }
            if (continuation.isActive) continuation.resume(text)
        }
    }

private class TranscriptClient(private val watchUrl: String) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        val url = request.url
        val allowed =
            (!request.isForMainFrame || url.toString() == watchUrl) &&
                url.scheme == "https" &&
                url.host in setOf("www.youtube.com", "i.ytimg.com", "www.gstatic.com") &&
                url.port in setOf(-1, 443) &&
                url.userInfo == null
        if (allowed) return null
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(byteArrayOf()))
    }
}
