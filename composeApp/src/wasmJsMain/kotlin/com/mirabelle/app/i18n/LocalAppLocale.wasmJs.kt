package com.mirabelle.app.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.intl.Locale
import org.w3c.dom.events.Event

external object window {
    var __customLocale: String?
}

actual object LocalAppLocale {
    private val localAppLocale = staticCompositionLocalOf { Locale.current.toString() }

    actual val current: String
        @Composable get() = localAppLocale.current

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val language = value?.replace('_', '-')
        if (window.__customLocale != language) {
            window.__customLocale = language
            kotlinx.browser.window.dispatchEvent(Event("languagechange"))
        }
        return localAppLocale.provides(value ?: Locale.current.toString())
    }
}
