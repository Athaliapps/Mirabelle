package com.mirabelle.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.mirabelle.app.di.allModules
import kotlinx.browser.document
import org.koin.core.context.startKoin

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    startKoin { modules(allModules) }
    val body = document.body ?: return
    ComposeViewport(body) { App() }
}
