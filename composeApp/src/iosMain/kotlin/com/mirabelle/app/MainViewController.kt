package com.mirabelle.app

import androidx.compose.ui.window.ComposeUIViewController
import com.mirabelle.app.di.allModules
import org.koin.core.context.startKoin

fun MainViewController() = ComposeUIViewController {
    startKoin { modules(allModules) }
    App()
}
