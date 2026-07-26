package com.mirabelle.app.i18n

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

data class UiText(val resource: StringResource, val args: List<String> = emptyList()) {
    constructor(
        resource: StringResource,
        vararg args: String?,
    ) : this(resource, args.map { it.orEmpty() })
}

@Composable
fun UiText.asString(): String =
    when (args.size) {
        0 -> stringResource(resource)
        else -> stringResource(resource, *args.toTypedArray())
    }
