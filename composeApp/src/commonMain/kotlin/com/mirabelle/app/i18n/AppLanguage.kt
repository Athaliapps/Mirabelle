package com.mirabelle.app.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.settings_language_english
import mirabelle.composeapp.generated.resources.settings_language_french
import mirabelle.composeapp.generated.resources.settings_language_spanish
import org.jetbrains.compose.resources.StringResource

enum class AppLanguage(val code: String, val label: StringResource) {
    English("en", Res.string.settings_language_english),
    French("fr", Res.string.settings_language_french),
    Spanish("es", Res.string.settings_language_spanish);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: English
    }
}

object LanguageState {
    var current by mutableStateOf(AppLanguage.English)
        private set

    fun select(language: AppLanguage) {
        current = language
    }

    fun selectCode(code: String?) {
        current = AppLanguage.fromCode(code)
    }

    fun reset() {
        current = AppLanguage.English
    }
}

expect object LocalAppLocale {
    val current: String
        @Composable get

    @Composable infix fun provides(value: String?): ProvidedValue<*>
}

@Composable
fun AppEnvironment(content: @Composable () -> Unit) {
    val languageCode = LanguageState.current.code
    CompositionLocalProvider(LocalAppLocale provides languageCode) {
        key(languageCode) { content() }
    }
}
