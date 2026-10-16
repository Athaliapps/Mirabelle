package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DrinkPhotoRecognitionCandidateDto
import com.mirabelle.shared.dto.DrinkPhotoRecognitionResponseDto

enum class DrinkPhotoRecognitionDecisionType {
    AutoSave,
    ShowCandidates,
    Prefill,
}

data class DrinkPhotoRecognitionDecision(
    val type: DrinkPhotoRecognitionDecisionType,
    val candidate: DrinkPhotoRecognitionCandidateDto? = null,
    val candidates: List<DrinkPhotoRecognitionCandidateDto> = emptyList(),
    val extracted: DrinkPhotoRecognitionCandidateDto? = null,
)

fun decideDrinkPhotoRecognition(
    response: DrinkPhotoRecognitionResponseDto
): DrinkPhotoRecognitionDecision {
    val clean = response.sanitized()
    // Incomplete close matches still prevent a confident, but potentially wrong, automatic save.
    val ranked = clean.candidates.sortedByDescending { it.confidence ?: 0.0 }
    val top = ranked.firstOrNull()
    if (
        top != null &&
            top.isUsableForSave() &&
            (top.confidence ?: 0.0) >= 0.85 &&
            (top.confidence ?: 0.0) - (ranked.getOrNull(1)?.confidence ?: 0.0) >= 0.12
    ) {
        return DrinkPhotoRecognitionDecision(
            DrinkPhotoRecognitionDecisionType.AutoSave,
            candidate = top,
        )
    }
    val plausible = ranked.filter { it.isUsableForSave() && (it.confidence ?: 0.0) >= 0.55 }
    return if (plausible.isNotEmpty())
        DrinkPhotoRecognitionDecision(
            DrinkPhotoRecognitionDecisionType.ShowCandidates,
            candidates = plausible.take(3),
        )
    else
        DrinkPhotoRecognitionDecision(
            DrinkPhotoRecognitionDecisionType.Prefill,
            extracted = clean.extracted ?: top,
        )
}
