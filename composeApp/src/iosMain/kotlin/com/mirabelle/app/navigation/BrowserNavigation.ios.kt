package com.mirabelle.app.navigation

import androidx.compose.runtime.Composable

actual fun initialBrowserRoute(): Route? = null

actual fun replaceBrowserRoute(route: Route) = Unit

@Composable actual fun BrowserRouteObserver(onRoute: (Route) -> Unit) = Unit
