@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.mirabelle.shared.repository

import kotlin.coroutines.resume
import kotlinx.coroutines.*
import platform.CoreGraphics.CGRectMake
import platform.Foundation.*
import platform.WebKit.*
import platform.darwin.NSObject

internal actual suspend fun readWatchTranscript(videoId: String): String? =
    withContext(Dispatchers.Main) {
        optionalTranscript {
            val url = NSURL.URLWithString(watchAddress(videoId)) ?: return@optionalTranscript null
            val config =
                WKWebViewConfiguration().apply {
                    websiteDataStore = WKWebsiteDataStore.nonPersistentDataStore()
                    defaultWebpagePreferences.preferredContentMode =
                        WKContentMode.WKContentModeDesktop
                    mediaTypesRequiringUserActionForPlayback = WKAudiovisualMediaTypeAll
                }
            val page =
                WKWebView(frame = CGRectMake(0.0, 0.0, 1240.0, 880.0), configuration = config)
            val navigation = WatchPageNavigation(url)
            page.navigationDelegate = navigation
            try {
                page.loadRequest(NSURLRequest.requestWithURL(url))
                readTranscriptPanel(videoId) { script ->
                    suspendCancellableCoroutine { continuation ->
                        page.evaluateJavaScript(script) { result, _ ->
                            if (continuation.isActive) continuation.resume(result as? String)
                        }
                    }
                }
            } finally {
                page.stopLoading()
                page.navigationDelegate = null
                navigation.close()
            }
        }
    }

private class WatchPageNavigation(private val url: NSURL) :
    NSObject(), WKNavigationDelegateProtocol {
    private var active = true

    fun close() {
        active = false
    }

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val allowed =
            active &&
                decidePolicyForNavigationAction.request.URL?.absoluteString == url.absoluteString
        decisionHandler(
            if (allowed) WKNavigationActionPolicy.WKNavigationActionPolicyAllow
            else WKNavigationActionPolicy.WKNavigationActionPolicyCancel
        )
    }
}
