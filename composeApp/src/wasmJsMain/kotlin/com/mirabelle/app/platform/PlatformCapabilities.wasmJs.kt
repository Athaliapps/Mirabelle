package com.mirabelle.app.platform

actual val supportsPullToRefresh: Boolean = false

@androidx.compose.runtime.Composable
actual fun rememberAccountManagementAction(url: String?): (() -> Unit)? =
    if (url == null) null else ({ kotlinx.browser.window.location.assign(url) })
