package com.mirabelle.app.auth

expect object AuthCredentialStore {
    fun loadAuthorizationHeader(): String?

    fun saveAuthorizationHeader(header: String?)
}

expect object ExternalUrlLauncher {
    fun open(url: String)
}
