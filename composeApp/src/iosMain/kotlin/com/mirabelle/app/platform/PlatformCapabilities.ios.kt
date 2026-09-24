package com.mirabelle.app.platform

actual val supportsPullToRefresh: Boolean = true

@androidx.compose.runtime.Composable
actual fun rememberAccountManagementAction(url: String?): (() -> Unit)? {
    val handler = androidx.compose.ui.platform.LocalUriHandler.current
    return if (url == null) null else ({ handler.openUri(url) })
}
