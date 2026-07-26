package com.mirabelle.app.auth

import kotlinx.browser.localStorage
import kotlinx.browser.window

actual object AuthCredentialStore {
    private const val AUTH_HEADER_KEY = "mirabelle-authorization-header"

    actual fun loadAuthorizationHeader(): String? = localStorage.getItem(AUTH_HEADER_KEY)

    actual fun saveAuthorizationHeader(header: String?) {
        if (header.isNullOrBlank()) {
            localStorage.removeItem(AUTH_HEADER_KEY)
        } else {
            localStorage.setItem(AUTH_HEADER_KEY, header)
        }
    }
}

actual object ExternalUrlLauncher {
    actual fun open(url: String) {
        window.open(url, "_blank") ?: run { window.location.href = url }
    }
}
