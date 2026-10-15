package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

val drinkCategoryCodes =
    listOf(
        "whiskey",
        "rum",
        "gin",
        "tequila",
        "brandy",
        "liqueur",
        "cocktail",
        "beer",
        "cider",
        "non_alcoholic",
        "other",
    )

@Serializable
data class DrinkEnrichmentRequestDto(
    val name: String = "",
    val producer: String = "",
    val category: String = "",
    val origin: String = "",
    val abv: String = "",
    val pairings: String = "",
    val notes: String = "",
    val language: String = "en",
) {
    fun isValid(): Boolean =
        (name.isNotBlank() || producer.isNotBlank()) &&
            listOf(name, producer, category, origin, abv, pairings, notes).sumOf { it.length } <=
                12_000 &&
            language.length <= 16
}

/** Suggestions only. Personal rating and image are deliberately excluded. */
@Serializable
data class DrinkEnrichmentResponseDto(
    val name: String? = null,
    val producer: String? = null,
    val category: String? = null,
    val origin: String? = null,
    val abv: Double? = null,
    val pairings: String? = null,
    val notes: String? = null,
    val confidence: Double? = null,
    val warnings: List<String> = emptyList(),
) {
    fun sanitized(): DrinkEnrichmentResponseDto =
        copy(
            name = name.clean(240),
            producer = producer.clean(240),
            category = category?.trim()?.lowercase()?.takeIf { it in drinkCategoryCodes },
            origin = origin.clean(240),
            abv = abv?.takeIf { it.isFinite() && it in 0.0..100.0 },
            pairings = pairings.clean(4000),
            notes = notes.clean(4000),
            confidence = confidence?.takeIf { it.isFinite() && it in 0.0..1.0 },
            warnings = warnings.mapNotNull { it.clean(500) }.distinct().take(8),
        )

    fun hasSuggestions(): Boolean =
        listOf(name, producer, category, origin, pairings, notes).any { it != null } || abv != null
}

private fun String?.clean(limit: Int): String? =
    this?.trim()?.takeIf { it.isNotBlank() }?.take(limit)
