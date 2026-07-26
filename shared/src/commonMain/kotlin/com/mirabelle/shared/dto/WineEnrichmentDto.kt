package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class WineEnrichmentRequestDto(
    val language: String = "en",
    val name: String = "",
    val producer: String = "",
    val region: String = "",
    val country: String = "",
    val type: String = "",
    val vintage: String = "",
    val nose: String = "",
    val palate: String = "",
    val pairings: String = "",
    val notes: String = "",
)

@Serializable
data class WineEnrichmentOrganolepticDto(
    val acidity: Int? = null,
    val tannin: Int? = null,
    val body: Int? = null,
    val fruit: Int? = null,
    val finish: Int? = null,
)

@Serializable
data class WineEnrichmentResponseDto(
    val name: String? = null,
    val producer: String? = null,
    val region: String? = null,
    val country: String? = null,
    val type: String? = null,
    val vintage: String? = null,
    val organo: WineEnrichmentOrganolepticDto? = null,
    val nose: String? = null,
    val palate: String? = null,
    val pairings: String? = null,
    val notes: String? = null,
    val confidence: Double? = null,
    val warnings: List<String> = emptyList(),
)

@Serializable
data class WinePhotoRecognitionCandidateDto(
    val id: String = "",
    val label: String? = null,
    val name: String? = null,
    val producer: String? = null,
    val region: String? = null,
    val country: String? = null,
    val type: String? = null,
    val vintage: String? = null,
    val organo: WineEnrichmentOrganolepticDto? = null,
    val nose: String? = null,
    val palate: String? = null,
    val pairings: String? = null,
    val notes: String? = null,
    val confidence: Double? = null,
    val evidence: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

@Serializable
data class WinePhotoRecognitionResponseDto(
    val candidates: List<WinePhotoRecognitionCandidateDto> = emptyList(),
    val extracted: WinePhotoRecognitionCandidateDto? = null,
    val warnings: List<String> = emptyList(),
)
