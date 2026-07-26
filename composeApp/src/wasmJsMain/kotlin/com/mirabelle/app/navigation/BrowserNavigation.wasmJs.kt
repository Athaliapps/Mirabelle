package com.mirabelle.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.browser.window
import org.w3c.dom.events.Event

actual fun initialBrowserRoute(): Route? = routeFromBrowserPath(window.location.hash)

@OptIn(ExperimentalWasmJsInterop::class)
actual fun replaceBrowserRoute(route: Route) {
    val hash = "#${route.toBrowserPath()}"
    if (window.location.hash != hash) {
        window.history.replaceState(null, "", hash)
    }
}

@Composable
actual fun BrowserRouteObserver(onRoute: (Route) -> Unit) {
    DisposableEffect(onRoute) {
        val listener: (Event) -> Unit = { routeFromBrowserPath(window.location.hash)?.let(onRoute) }
        window.addEventListener("hashchange", listener)
        window.addEventListener("popstate", listener)
        onDispose {
            window.removeEventListener("hashchange", listener)
            window.removeEventListener("popstate", listener)
        }
    }
}
