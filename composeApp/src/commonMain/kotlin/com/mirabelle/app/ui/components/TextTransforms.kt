package com.mirabelle.app.ui.components

fun String.capitalizeFirstLetterForDisplay(): String {
    val firstLetterIndex = indexOfFirst { it.isLetter() }
    if (firstLetterIndex < 0) return this

    return replaceRange(firstLetterIndex, firstLetterIndex + 1, this[firstLetterIndex].uppercase())
}
