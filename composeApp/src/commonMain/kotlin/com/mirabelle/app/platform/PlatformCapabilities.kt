package com.mirabelle.app.platform

expect val supportsPullToRefresh: Boolean

@androidx.compose.runtime.Composable
expect fun rememberAccountManagementAction(url: String?): (() -> Unit)?
