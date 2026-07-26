package com.mirabelle.app.ui.wine

import androidx.compose.runtime.Composable
import mirabelle.composeapp.generated.resources.Res
import mirabelle.composeapp.generated.resources.wine_type_red
import mirabelle.composeapp.generated.resources.wine_type_rose
import mirabelle.composeapp.generated.resources.wine_type_sparkling
import mirabelle.composeapp.generated.resources.wine_type_white
import org.jetbrains.compose.resources.stringResource

val wineTypeCodes = listOf("red", "white", "rose", "sparkling")

@Composable
fun wineTypeLabel(type: String): String =
    when (type) {
        "white" -> stringResource(Res.string.wine_type_white)
        "rose" -> stringResource(Res.string.wine_type_rose)
        "sparkling" -> stringResource(Res.string.wine_type_sparkling)
        else -> stringResource(Res.string.wine_type_red)
    }

fun joinWineParts(vararg parts: String): String =
    parts.map { it.trim() }.filter { it.isNotBlank() }.joinToString(" · ")

fun wineLocationText(producer: String, region: String, country: String): String {
    val location =
        listOf(region.trim(), country.trim()).filter { it.isNotBlank() }.joinToString(", ")
    return joinWineParts(producer, location)
}
