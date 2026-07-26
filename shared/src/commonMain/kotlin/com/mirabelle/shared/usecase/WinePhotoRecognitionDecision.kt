package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.WinePhotoRecognitionCandidateDto
import com.mirabelle.shared.dto.WinePhotoRecognitionResponseDto

private const val HIGH_CONFIDENCE_THRESHOLD = 0.85
private const val CLOSE_MATCH_MARGIN = 0.12
private const val PLAUSIBLE_CONFIDENCE_THRESHOLD = 0.55

enum class WinePhotoRecognitionDecisionType {
    AutoSave,
    ShowCandidates,
    Prefill,
}

data class WinePhotoRecognitionDecision(
    val type: WinePhotoRecognitionDecisionType,
    val candidate: WinePhotoRecognitionCandidateDto? = null,
    val candidates: List<WinePhotoRecognitionCandidateDto> = emptyList(),
    val extracted: WinePhotoRecognitionCandidateDto? = null,
)

fun decideWinePhotoRecognition(
    response: WinePhotoRecognitionResponseDto
): WinePhotoRecognitionDecision {
    val usableCandidates =
        response.candidates
            .filter { it.isUsableForSave() }
            .sortedByDescending { it.confidence ?: 0.0 }

    val top = usableCandidates.firstOrNull()
    if (top != null) {
        val second = usableCandidates.drop(1).firstOrNull()
        val topConfidence = top.confidence ?: 0.0
        val secondConfidence = second?.confidence ?: 0.0
        if (
            topConfidence >= HIGH_CONFIDENCE_THRESHOLD &&
                topConfidence - secondConfidence >= CLOSE_MATCH_MARGIN
        ) {
            return WinePhotoRecognitionDecision(
                type = WinePhotoRecognitionDecisionType.AutoSave,
                candidate = top,
            )
        }
    }

    val plausible =
        usableCandidates.filter { (it.confidence ?: 0.0) >= PLAUSIBLE_CONFIDENCE_THRESHOLD }
    if (plausible.isNotEmpty()) {
        return WinePhotoRecognitionDecision(
            type = WinePhotoRecognitionDecisionType.ShowCandidates,
            candidates = plausible.take(3),
        )
    }

    return WinePhotoRecognitionDecision(
        type = WinePhotoRecognitionDecisionType.Prefill,
        extracted = response.extracted ?: response.candidates.firstOrNull(),
    )
}

fun WinePhotoRecognitionCandidateDto.isUsableForSave(): Boolean =
    name.isFilled() && producer.isFilled() && country.isFilled() && type.isSupportedWineType()

fun String?.isSupportedWineType(): Boolean =
    this?.trim()?.lowercase() in setOf("red", "white", "rose", "sparkling")

private fun String?.isFilled(): Boolean = !this.isNullOrBlank()
