package com.mirabelle.app.ui.forms

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.random.Random

@Composable
fun rememberFormViewModelKey(prefix: String, entityId: String?): String {
    val newFormKey = remember(prefix) { "$prefix-new-${Random.nextLong()}" }
    return entityId?.let { "$prefix-$it" } ?: newFormKey
}
