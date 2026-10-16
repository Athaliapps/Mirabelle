package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class DrinkPhotoRecognitionCandidateDto(
    val id: String = "",
    val label: String? = null,
    val name: String? = null,
    val producer: String? = null,
    val category: String? = null,
    val origin: String? = null,
    val abv: Double? = null,
    val pairings: String? = null,
    val notes: String? = null,
    val confidence: Double? = null,
    val evidence: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
) {
    fun sanitized(): DrinkPhotoRecognitionCandidateDto {
        val facts =
            DrinkEnrichmentResponseDto(
                    name,
                    producer,
                    category,
                    origin,
                    abv,
                    pairings,
                    notes,
                    confidence,
                    warnings,
                )
                .sanitized()
        return copy(
            id = id.take(80),
            label = label?.trim()?.take(240),
            name = facts.name,
            producer = facts.producer,
            category = facts.category,
            origin = facts.origin,
            abv = facts.abv,
            pairings = facts.pairings,
            notes = facts.notes,
            confidence = facts.confidence,
            warnings = facts.warnings,
            evidence =
                evidence.map { it.trim().take(500) }.filter { it.isNotEmpty() }.distinct().take(8),
        )
    }

    fun isUsableForSave(): Boolean =
        !name.isNullOrBlank() &&
            category in drinkCategoryCodes &&
            abv != null &&
            abv.isFinite() &&
            abv in 0.0..100.0
}

@Serializable
data class DrinkPhotoRecognitionResponseDto(
    val candidates: List<DrinkPhotoRecognitionCandidateDto> = emptyList(),
    val extracted: DrinkPhotoRecognitionCandidateDto? = null,
    val warnings: List<String> = emptyList(),
) {
    fun sanitized(): DrinkPhotoRecognitionResponseDto =
        copy(
            candidates =
                candidates.take(3).mapIndexed { index, candidate ->
                    candidate.sanitized().copy(id = "candidate-${index + 1}")
                },
            extracted = extracted?.sanitized(),
            warnings =
                warnings.map { it.trim().take(500) }.filter { it.isNotEmpty() }.distinct().take(8),
        )
}
